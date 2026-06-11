package com.stay.application.reservation;

import com.stay.domain.inventory.InventoryService;
import com.stay.domain.rate.DailyRoomRate;
import com.stay.domain.rate.RateService;
import com.stay.domain.rate.StayPriceCalculator;
import com.stay.domain.reservation.Reservation;
import com.stay.domain.reservation.ReservationService;
import com.stay.domain.roomtype.RoomType;
import com.stay.domain.roomtype.RoomTypeService;
import com.stay.domain.shared.DateRange;
import com.stay.domain.shared.Money;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import com.stay.support.fixture.EntityIdSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationFacadeTest {

    private static final Long MEMBER_ID = 1L;
    private static final Long ROOM_TYPE_ID = 10L;
    private static final LocalDate CHECK_IN = LocalDate.now().plusDays(7);
    private static final LocalDate CHECK_OUT = CHECK_IN.plusDays(2);
    private static final DateRange PERIOD = new DateRange(CHECK_IN, CHECK_OUT);

    @Mock RoomTypeService roomTypeService;
    @Mock RateService rateService;
    @Mock InventoryService inventoryService;
    @Mock ReservationService reservationService;

    private ReservationFacade facade;

    @BeforeEach
    void setUp() {
        // 요금 합산 규칙은 실제 도메인 서비스로 검증한다 (무상태 — mock 불필요)
        facade = new ReservationFacade(roomTypeService, rateService,
            new StayPriceCalculator(), inventoryService, reservationService);
    }

    /** 기준 2인 / 최대 4인 */
    private RoomType roomTypeWithId() {
        return EntityIdSupport.withId(
            new RoomType(1L, "스탠다드", 2, 4, new Money(100_000)), ROOM_TYPE_ID);
    }

    private List<DailyRoomRate> twoNightRates() {
        return List.of(
            new DailyRoomRate(ROOM_TYPE_ID, CHECK_IN, new Money(100_000)),
            new DailyRoomRate(ROOM_TYPE_ID, CHECK_IN.plusDays(1), new Money(150_000)));
    }

    private ReservationCommand.Reserve reserveCommand(int numGuests) {
        return new ReservationCommand.Reserve(MEMBER_ID, ROOM_TYPE_ID, CHECK_IN, CHECK_OUT, numGuests);
    }

    @DisplayName("정상 예약: 인원 검증 → 요금 합산 → 재고 차감 → PENDING 생성 순으로 협력한다.")
    @Test
    void reserveOrchestratesDomainCollaboration() {
        when(roomTypeService.getRoomType(ROOM_TYPE_ID)).thenReturn(roomTypeWithId());
        when(rateService.getRatesForStay(ROOM_TYPE_ID, PERIOD)).thenReturn(twoNightRates());
        Reservation created = Reservation.create(MEMBER_ID, ROOM_TYPE_ID, PERIOD, 2,
            new Money(250_000), LocalDate.now());
        when(reservationService.createPending(eq(MEMBER_ID), eq(ROOM_TYPE_ID), eq(PERIOD),
            eq(2), eq(new Money(250_000)), any())).thenReturn(created);

        ReservationInfo info = facade.reserve(reserveCommand(2));

        assertThat(info.totalPrice()).isEqualTo(250_000L);
        assertThat(info.status()).isEqualTo("PENDING");
        verify(inventoryService).deductForStay(ROOM_TYPE_ID, PERIOD);
        verify(reservationService).createPending(eq(MEMBER_ID), eq(ROOM_TYPE_ID), eq(PERIOD),
            eq(2), eq(new Money(250_000)), any());
    }

    @DisplayName("인원 초과 시 재고를 건드리기 전에 실패한다 (AC-3.2).")
    @Test
    void reserveFailsBeforeDeduction_whenOccupancyExceeded() {
        when(roomTypeService.getRoomType(ROOM_TYPE_ID)).thenReturn(roomTypeWithId());

        CoreException e = assertThrows(CoreException.class, () -> facade.reserve(reserveCommand(5)));

        assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        verify(inventoryService, never()).deductForStay(anyLong(), any());
        verify(reservationService, never()).createPending(anyLong(), anyLong(), any(), anyInt(), any(), any());
    }

    @DisplayName("요금 누락 시 재고 차감 전에 실패한다 (BR-6).")
    @Test
    void reserveFailsBeforeDeduction_whenRateMissing() {
        when(roomTypeService.getRoomType(ROOM_TYPE_ID)).thenReturn(roomTypeWithId());
        when(rateService.getRatesForStay(ROOM_TYPE_ID, PERIOD)).thenReturn(List.of(
            new DailyRoomRate(ROOM_TYPE_ID, CHECK_IN, new Money(100_000)))); // 둘째 날 요금 없음

        CoreException e = assertThrows(CoreException.class, () -> facade.reserve(reserveCommand(2)));

        assertThat(e.getErrorType()).isEqualTo(ErrorType.NOT_FOUND);
        verify(inventoryService, never()).deductForStay(anyLong(), any());
    }

    @DisplayName("취소: 상태 전이 후 점유했던 기간의 재고를 복원한다 (AC-5.2 보상).")
    @Test
    void cancelRestoresInventory() {
        Reservation reservation = Reservation.create(MEMBER_ID, ROOM_TYPE_ID, PERIOD, 2,
            new Money(250_000), LocalDate.now());
        reservation.cancel();
        when(reservationService.cancel(MEMBER_ID, 5L)).thenReturn(reservation);

        ReservationInfo info = facade.cancel(MEMBER_ID, 5L);

        assertThat(info.status()).isEqualTo("CANCELLED");
        verify(inventoryService).restoreForStay(ROOM_TYPE_ID, PERIOD);
    }
}
