package com.stay.domain.inventory;

import com.stay.domain.shared.DateRange;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InventoryServiceTest {

    private static final Long ROOM_TYPE_ID = 10L;
    private static final LocalDate CHECK_IN = LocalDate.of(2026, 7, 1);
    /** 2박: 7/1, 7/2 점유 */
    private static final DateRange PERIOD = new DateRange(CHECK_IN, CHECK_IN.plusDays(2));

    private FakeDailyRoomInventoryRepository repository;
    private InventoryService inventoryService;

    @BeforeEach
    void setUp() {
        repository = new FakeDailyRoomInventoryRepository();
        inventoryService = new InventoryService(repository, new PessimisticInventoryWriter(repository));
    }

    private DailyRoomInventory saveInventory(LocalDate stayDate, int totalCount) {
        return repository.save(new DailyRoomInventory(ROOM_TYPE_ID, stayDate, totalCount));
    }

    @DisplayName("기간 차감(deductForStay)은,")
    @Nested
    class DeductForStay {
        @DisplayName("모든 숙박일의 재고를 각각 1씩 차감한다 (AC-3.3).")
        @Test
        void deductsEveryStayDate() {
            DailyRoomInventory day1 = saveInventory(CHECK_IN, 2);
            DailyRoomInventory day2 = saveInventory(CHECK_IN.plusDays(1), 2);

            inventoryService.deductForStay(ROOM_TYPE_ID, PERIOD);

            assertThat(day1.getAvailableCount()).isEqualTo(1);
            assertThat(day2.getAvailableCount()).isEqualTo(1);
        }

        @DisplayName("재고 행이 박 수만큼 없으면(판매 미개시) NOT_FOUND — 전체 실패.")
        @Test
        void throwsNotFound_whenCoverageMissing() {
            DailyRoomInventory day1 = saveInventory(CHECK_IN, 2);
            // 7/2 행 없음

            CoreException e = assertThrows(CoreException.class,
                () -> inventoryService.deductForStay(ROOM_TYPE_ID, PERIOD));

            assertThat(e.getErrorType()).isEqualTo(ErrorType.NOT_FOUND);
            assertThat(day1.getAvailableCount()).isEqualTo(2);
        }

        @DisplayName("하루라도 매진이면 CONFLICT — 다른 날짜도 차감되지 않는다 (BR-3 원자성).")
        @Test
        void throwsConflict_andNoPartialDeduction_whenAnyDateSoldOut() {
            DailyRoomInventory day1 = saveInventory(CHECK_IN, 2);
            DailyRoomInventory day2 = saveInventory(CHECK_IN.plusDays(1), 1);
            day2.deduct(); // 7/2 매진

            CoreException e = assertThrows(CoreException.class,
                () -> inventoryService.deductForStay(ROOM_TYPE_ID, PERIOD));

            assertThat(e.getErrorType()).isEqualTo(ErrorType.CONFLICT);
            assertThat(day1.getAvailableCount()).isEqualTo(2); // 선검증 덕에 무차감
            assertThat(day2.getAvailableCount()).isZero();
        }
    }

    @DisplayName("기간 복원(restoreForStay)은 차감했던 모든 숙박일을 되돌린다 (AC-5.2).")
    @Test
    void restoresEveryStayDate() {
        DailyRoomInventory day1 = saveInventory(CHECK_IN, 2);
        DailyRoomInventory day2 = saveInventory(CHECK_IN.plusDays(1), 2);
        inventoryService.deductForStay(ROOM_TYPE_ID, PERIOD);

        inventoryService.restoreForStay(ROOM_TYPE_ID, PERIOD);

        assertThat(day1.getAvailableCount()).isEqualTo(2);
        assertThat(day2.getAvailableCount()).isEqualTo(2);
    }

    @DisplayName("가용성 조회(isAvailable)는,")
    @Nested
    class IsAvailable {
        @DisplayName("모든 숙박일에 잔여가 있으면 true (AC-1.1).")
        @Test
        void trueWhenAllDatesAvailable() {
            saveInventory(CHECK_IN, 1);
            saveInventory(CHECK_IN.plusDays(1), 1);

            assertThat(inventoryService.isAvailable(ROOM_TYPE_ID, PERIOD)).isTrue();
        }

        @DisplayName("하루라도 매진이면 false (AC-1.3).")
        @Test
        void falseWhenAnyDateSoldOut() {
            saveInventory(CHECK_IN, 1);
            DailyRoomInventory day2 = saveInventory(CHECK_IN.plusDays(1), 1);
            day2.deduct();

            assertThat(inventoryService.isAvailable(ROOM_TYPE_ID, PERIOD)).isFalse();
        }

        @DisplayName("재고 행이 없는 날짜가 있으면 false.")
        @Test
        void falseWhenCoverageMissing() {
            saveInventory(CHECK_IN, 1);

            assertThat(inventoryService.isAvailable(ROOM_TYPE_ID, PERIOD)).isFalse();
        }
    }
}
