package com.stay.domain.inventory;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DailyRoomInventoryTest {

    private static final LocalDate STAY_DATE = LocalDate.of(2026, 7, 1);

    private DailyRoomInventory inventoryOf(int totalCount) {
        return new DailyRoomInventory(1L, STAY_DATE, totalCount);
    }

    @DisplayName("생성 시 잔여 재고는 총 재고와 같다. 총 재고는 1 이상이어야 한다.")
    @Test
    void createsWithFullAvailability() {
        DailyRoomInventory inventory = inventoryOf(3);

        assertThat(inventory.getAvailableCount()).isEqualTo(3);
        assertThat(inventory.isAvailable()).isTrue();

        CoreException e = assertThrows(CoreException.class, () -> inventoryOf(0));
        assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
    }

    @DisplayName("재고 차감은,")
    @Nested
    class Deduct {
        @DisplayName("잔여가 있으면 1씩 줄어들고, 마지막 1개까지 차감 가능하다.")
        @Test
        void deductsUntilZero() {
            DailyRoomInventory inventory = inventoryOf(2);

            inventory.deduct();
            inventory.deduct();

            assertThat(inventory.getAvailableCount()).isZero();
            assertThat(inventory.isAvailable()).isFalse();
        }

        @DisplayName("잔여 0에서 차감하면 CONFLICT — 음수 방지 (BR-2).")
        @Test
        void throwsConflict_whenSoldOut() {
            DailyRoomInventory inventory = inventoryOf(1);
            inventory.deduct();

            CoreException e = assertThrows(CoreException.class, inventory::deduct);
            assertThat(e.getErrorType()).isEqualTo(ErrorType.CONFLICT);
            assertThat(inventory.getAvailableCount()).isZero();
        }
    }

    @DisplayName("재고 복원은,")
    @Nested
    class Restore {
        @DisplayName("차감된 만큼 되돌린다.")
        @Test
        void restoresDeducted() {
            DailyRoomInventory inventory = inventoryOf(2);
            inventory.deduct();

            inventory.restore();

            assertThat(inventory.getAvailableCount()).isEqualTo(2);
        }

        @DisplayName("총 재고를 초과해 복원하면 CONFLICT.")
        @Test
        void throwsConflict_whenRestoreExceedsTotal() {
            DailyRoomInventory inventory = inventoryOf(2);

            CoreException e = assertThrows(CoreException.class, inventory::restore);
            assertThat(e.getErrorType()).isEqualTo(ErrorType.CONFLICT);
            assertThat(inventory.getAvailableCount()).isEqualTo(2);
        }
    }
}
