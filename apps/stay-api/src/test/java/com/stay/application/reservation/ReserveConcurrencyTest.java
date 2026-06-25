package com.stay.application.reservation;

import com.stay.domain.inventory.DailyRoomInventory;
import com.stay.domain.inventory.DailyRoomInventoryRepository;
import com.stay.domain.inventory.InventoryService;
import com.stay.domain.inventory.OptimisticInventoryWriter;
import com.stay.domain.rate.DailyRoomRate;
import com.stay.domain.rate.DailyRoomRateRepository;
import com.stay.domain.rate.RateService;
import com.stay.domain.rate.StayPriceCalculator;
import com.stay.domain.reservation.Reservation;
import com.stay.domain.reservation.ReservationRepository;
import com.stay.domain.reservation.ReservationService;
import com.stay.domain.roomtype.RoomType;
import com.stay.domain.roomtype.RoomTypeRepository;
import com.stay.domain.roomtype.RoomTypeService;
import com.stay.domain.shared.DateRange;
import com.stay.domain.shared.Money;
import com.stay.support.ConcurrencyTestSupport;
import com.stay.utils.DatabaseCleanUp;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * reserve() 경로의 동시성을 검증한다. 낙관적 락 전략을 활성화한 InventoryService로 Facade를 조립하고,
 * ReserveRetryExecutor로 트랜잭션 밖 재시도를 건다. Facade.reserve는 TransactionTemplate으로 감싸
 * 차감+예약이 한 트랜잭션이 되도록 한다 — 낙관 충돌 시 둘 다 롤백된다 (D3', AC-4).
 */
@SpringBootTest
class ReserveConcurrencyTest {

    private static final Long PROPERTY_ID = 1L;
    private static final LocalDate CHECK_IN = LocalDate.now().plusDays(10);

    @Autowired RoomTypeRepository roomTypeRepository;
    @Autowired DailyRoomRateRepository rateRepository;
    @Autowired DailyRoomInventoryRepository inventoryRepository;
    @Autowired ReservationRepository reservationRepository;
    @Autowired RoomTypeService roomTypeService;
    @Autowired RateService rateService;
    @Autowired ReservationService reservationService;
    @Autowired OptimisticInventoryWriter optimisticWriter;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired DatabaseCleanUp cleanUp;

    private ReserveRetryExecutor executor;
    private Long roomTypeId;

    @BeforeEach
    void setUp() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        InventoryService inventoryService = new InventoryService(inventoryRepository, optimisticWriter);
        // Facade.reserve를 트랜잭션 경계로 감싼다 (new 조립이라 @Transactional 프록시가 없으므로).
        ReservationFacade facade = new ReservationFacade(
            roomTypeService, rateService, new StayPriceCalculator(), inventoryService, reservationService) {
            @Override
            public ReservationInfo reserve(ReservationCommand.Reserve command) {
                return tx.execute(status -> super.reserve(command));
            }
        };
        executor = new ReserveRetryExecutor(facade);
    }

    @AfterEach
    void tearDown() { cleanUp.truncateAllTables(); }

    private void givenSellableRoom(int totalInventory, int nights) {
        RoomType roomType = roomTypeRepository.save(
            new RoomType(PROPERTY_ID, "스탠다드", 2, 4, new Money(100_000)));
        roomTypeId = roomType.getId();
        for (int i = 0; i < nights; i++) {
            LocalDate date = CHECK_IN.plusDays(i);
            rateRepository.save(new DailyRoomRate(roomTypeId, date, new Money(100_000)));
            inventoryRepository.save(new DailyRoomInventory(roomTypeId, date, totalInventory));
        }
    }

    private ReservationCommand.Reserve command(long memberId, int nights) {
        return new ReservationCommand.Reserve(
            memberId, roomTypeId, CHECK_IN, CHECK_IN.plusDays(nights), 2);
    }

    private int available(LocalDate stayDate) {
        DateRange oneNight = new DateRange(stayDate, stayDate.plusDays(1));
        return inventoryRepository.findForStay(roomTypeId, oneNight).get(0).getAvailableCount();
    }

    @DisplayName("잔여 1개에 N명이 동시 예약하면 정확히 1건만 성공하고 예약도 1건만 생성된다 (AC-1, 낙관 정합).")
    @Test
    void onlyOneReservationSucceeds() throws InterruptedException {
        int threadCount = 8;
        givenSellableRoom(1, 1);

        // 워커마다 고유 memberId(1..N)로 예약 — 낙관 충돌 시 차감과 예약이 함께 롤백되어야 정합.
        ConcurrencyTestSupport.Result result = ConcurrencyTestSupport.runConcurrently(threadCount,
            index -> executor.reserveWithRetry(command(index + 1L, 1)));

        assertThat(result.success()).isEqualTo(1);
        assertThat(available(CHECK_IN)).isZero();
        // 차감 성공 수 = 생성된 예약 수 = 1 (보상 없이도 정합).
        assertThat(countReservations(threadCount)).isEqualTo(1);
    }

    @DisplayName("2박 중 한 날짜만 잔여가 있으면 전체 롤백되어 예약이 생성되지 않고 다른 날짜 재고도 원복된다 (AC-4).")
    @Test
    void twoNightReservationRollsBackEntirely() throws InterruptedException {
        givenSellableRoom(1, 2);
        // 둘째 날을 매진시켜 2박 예약이 1박째 차감 후 실패하도록 만든다.
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(s -> optimisticWriter.deductForStay(roomTypeId,
            new DateRange(CHECK_IN.plusDays(1), CHECK_IN.plusDays(2))));

        ConcurrencyTestSupport.Result result = ConcurrencyTestSupport.runConcurrently(1,
            () -> executor.reserveWithRetry(command(1L, 2)));

        assertThat(result.conflict()).isEqualTo(1);
        assertThat(available(CHECK_IN)).isEqualTo(1); // 1박째 차감이 롤백되어 원복
        assertThat(countReservations(1)).isZero();
    }

    private int countReservations(int memberCount) {
        int total = 0;
        for (long memberId = 1; memberId <= memberCount; memberId++) {
            total += reservationRepository.findAllByMemberId(memberId).size();
        }
        return total;
    }
}
