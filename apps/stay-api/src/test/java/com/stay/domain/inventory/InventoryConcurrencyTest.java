package com.stay.domain.inventory;

import com.stay.domain.shared.DateRange;
import com.stay.support.ConcurrencyTestSupport;
import com.stay.utils.DatabaseCleanUp;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 재고 차감의 동시성 거동을 실제 DB 트랜잭션·행 락으로 검증한다.
 * 각 워커는 TransactionTemplate으로 독립 트랜잭션 경계를 갖는다 — new InventoryWriter 조립이라
 * Spring @Transactional 프록시가 없으므로 트랜잭션 경계를 테스트가 직접 만든다.
 */
@SpringBootTest
class InventoryConcurrencyTest {

    private static final Long ROOM_TYPE_ID = 100L;
    private static final LocalDate STAY_DATE = LocalDate.of(2026, 7, 1);
    private static final DateRange ONE_NIGHT = new DateRange(STAY_DATE, STAY_DATE.plusDays(1));

    @Autowired DailyRoomInventoryRepository inventoryRepository;
    @Autowired PessimisticInventoryWriter pessimisticWriter;
    @Autowired AtomicInventoryWriter atomicWriter;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired DatabaseCleanUp cleanUp;
    @PersistenceContext EntityManager entityManager;

    @AfterEach
    void tearDown() { cleanUp.truncateAllTables(); }

    private void givenInventory(int totalCount) {
        inventoryRepository.save(new DailyRoomInventory(ROOM_TYPE_ID, STAY_DATE, totalCount));
    }

    private int currentAvailable() {
        return available(STAY_DATE);
    }

    private int available(LocalDate stayDate) {
        DateRange oneNight = new DateRange(stayDate, stayDate.plusDays(1));
        return inventoryRepository.findForStay(ROOM_TYPE_ID, oneNight).get(0).getAvailableCount();
    }

    /** writer.deductForStay를 트랜잭션 경계로 감싸 N스레드 동시 실행. */
    private ConcurrencyTestSupport.Result deductConcurrently(InventoryWriter writer, int threadCount)
        throws InterruptedException {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        return ConcurrencyTestSupport.runConcurrently(threadCount,
            () -> tx.executeWithoutResult(status -> writer.deductForStay(ROOM_TYPE_ID, ONE_NIGHT)));
    }

    @DisplayName("무제어(NoLock) 차감은 잔여 1개에 동시 요청 시 oversell이 재현된다 (AC-2).")
    @Test
    void noLockOversells() throws InterruptedException {
        int threadCount = 2;
        givenInventory(1);
        // 두 워커가 같은 잔여(1)를 읽은 뒤 함께 차감하도록 조회~차감 사이를 barrier로 벌린다.
        CyclicBarrier barrier = new CyclicBarrier(threadCount);
        NoLockInventoryWriter writer = new NoLockInventoryWriter(
            inventoryRepository, entityManager, () -> awaitBarrier(barrier));
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        ConcurrencyTestSupport.Result result = ConcurrencyTestSupport.runConcurrently(threadCount,
            () -> tx.executeWithoutResult(s -> writer.deductForStay(ROOM_TYPE_ID, ONE_NIGHT)));

        // 무제어이므로 1건만 성공해야 한다는 보장이 깨진다 — 1건 초과 성공 또는 음수 재고.
        assertThat(result.success() > 1 || currentAvailable() < 0)
            .as("oversell 재현: 성공 %d건, 잔여 %d", result.success(), currentAvailable())
            .isTrue();
    }

    private void awaitBarrier(CyclicBarrier barrier) {
        try {
            barrier.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (BrokenBarrierException e) {
            throw new IllegalStateException(e);
        }
    }

    @DisplayName("비관적 락 차감은 잔여 1개에 N스레드 동시 요청 시 정확히 1건만 성공하고 나머지는 CONFLICT (AC-1).")
    @Test
    void pessimisticAllowsOnlyOne() throws InterruptedException {
        givenInventory(1);

        ConcurrencyTestSupport.Result result = deductConcurrently(pessimisticWriter, 10);

        assertThat(result.success()).isEqualTo(1);
        assertThat(result.conflict()).isEqualTo(9);
        assertThat(currentAvailable()).isZero();
    }

    @DisplayName("원자적 조건부 UPDATE 차감은 잔여 1개에 N스레드 동시 요청 시 정확히 1건만 성공한다 (AC-1).")
    @Test
    void atomicAllowsOnlyOne() throws InterruptedException {
        givenInventory(1);

        ConcurrencyTestSupport.Result result = deductConcurrently(atomicWriter, 10);

        assertThat(result.success()).isEqualTo(1);
        assertThat(result.conflict()).isEqualTo(9);
        assertThat(currentAvailable()).isZero();
    }

    @DisplayName("2박 차감 중 한 날짜가 부족하면 전체 롤백되어 다른 날짜 재고도 원복된다 (AC-4).")
    @Test
    void atomicRollsBackAllDatesWhenOneSoldOut() throws InterruptedException {
        givenInventory(1); // 7/1 = 1
        inventoryRepository.save(new DailyRoomInventory(ROOM_TYPE_ID, STAY_DATE.plusDays(1), 1)); // 7/2 = 1
        DateRange twoNights = new DateRange(STAY_DATE, STAY_DATE.plusDays(2));
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        // 두 스레드가 2박 차감을 동시 시도 — 한 스레드는 어느 날짜에선가 0행을 만나 전체 롤백된다.
        ConcurrencyTestSupport.Result result = ConcurrencyTestSupport.runConcurrently(2,
            () -> tx.executeWithoutResult(s -> atomicWriter.deductForStay(ROOM_TYPE_ID, twoNights)));

        assertThat(result.success()).isEqualTo(1);
        assertThat(result.conflict()).isEqualTo(1);
        // 실패 스레드의 부분 차감이 롤백되어 두 날짜 모두 정확히 1건씩만 차감된다.
        assertThat(available(STAY_DATE)).isZero();
        assertThat(available(STAY_DATE.plusDays(1))).isZero();
    }

    @DisplayName("서로 다른 날짜를 동시에 차감해도 행이 달라 서로 블로킹하지 않고 둘 다 성공한다 (AC-5).")
    @Test
    void differentDatesAreNonBlocking() throws InterruptedException {
        givenInventory(1); // 7/1
        inventoryRepository.save(new DailyRoomInventory(ROOM_TYPE_ID, STAY_DATE.plusDays(1), 1)); // 7/2
        DateRange july1 = ONE_NIGHT;
        DateRange july2 = new DateRange(STAY_DATE.plusDays(1), STAY_DATE.plusDays(2));
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        // 두 날짜 차감을 공통 출발 게이트로 동시 진입 — 워커 0=7/1, 워커 1=7/2.
        // 행 단위 락이라 서로 다른 행은 블로킹하지 않으므로 짧은 타임아웃 안에 둘 다 끝나야 한다.
        ConcurrencyTestSupport.TimedResult result = ConcurrencyTestSupport.runConcurrentlyWithin(2, 5_000,
            index -> tx.executeWithoutResult(s ->
                pessimisticWriter.deductForStay(ROOM_TYPE_ID, index == 0 ? july1 : july2)));

        // 둘 다 차감 성공, 충돌 0, 타임아웃 내 완료(데드락/블로킹 없음).
        assertThat(result.success()).isEqualTo(2);
        assertThat(result.conflict()).isZero();
        assertThat(result.completedWithin()).as("두 날짜 차감이 5초 안에 완료(비블로킹)").isTrue();
        assertThat(available(STAY_DATE)).isZero();
        assertThat(available(STAY_DATE.plusDays(1))).isZero();
    }

    @DisplayName("차감과 복원이 동시에 일어나도 잔여 재고는 항상 0과 total 사이를 유지한다 (AC-3).")
    @Test
    void deductAndRestockKeepWithinBounds() throws InterruptedException {
        int total = 3;
        givenInventory(total);
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        // 짝수 워커는 차감, 홀수 워커는 복원 — 락으로 직렬화되며 도메인 가드가 음수/초과를 거부한다.
        ConcurrencyTestSupport.runConcurrently(10, index -> tx.executeWithoutResult(s -> {
            if (index % 2 == 0) {
                pessimisticWriter.deductForStay(ROOM_TYPE_ID, ONE_NIGHT);
            } else {
                pessimisticWriter.restockForStay(ROOM_TYPE_ID, ONE_NIGHT);
            }
        }));

        assertThat(currentAvailable()).isBetween(0, total);
    }
}
