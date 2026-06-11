package com.stay.domain.roomtype;

import com.stay.domain.shared.Money;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RoomTypeTest {

    /** 기준 2인 / 최대 4인 객실타입 */
    private RoomType standardRoom() {
        return new RoomType(1L, "스탠다드 더블", 2, 4, new Money(100_000));
    }

    @DisplayName("객실타입을 생성할 때,")
    @Nested
    class Create {
        @DisplayName("기준 인원이 1 미만이면 BAD_REQUEST.")
        @Test
        void throwsBadRequest_whenStandardCapacityBelowOne() {
            CoreException e = assertThrows(CoreException.class,
                () -> new RoomType(1L, "스탠다드", 0, 2, new Money(100_000)));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }

        @DisplayName("최대 인원이 기준 인원보다 작으면 BAD_REQUEST.")
        @Test
        void throwsBadRequest_whenMaxBelowStandard() {
            CoreException e = assertThrows(CoreException.class,
                () -> new RoomType(1L, "스탠다드", 3, 2, new Money(100_000)));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }

        @DisplayName("숙소 ID/이름/기준 요금이 없으면 BAD_REQUEST.")
        @Test
        void throwsBadRequest_whenRequiredFieldsMissing() {
            assertThrows(CoreException.class, () -> new RoomType(null, "스탠다드", 2, 4, new Money(100_000)));
            assertThrows(CoreException.class, () -> new RoomType(1L, " ", 2, 4, new Money(100_000)));
            assertThrows(CoreException.class, () -> new RoomType(1L, "스탠다드", 2, 4, null));
        }
    }

    @DisplayName("인원 검증(validateOccupancy)은,")
    @Nested
    class ValidateOccupancy {
        @DisplayName("1명 ~ 최대 인원까지 허용한다 (경계 포함).")
        @ParameterizedTest(name = "{0}명 허용")
        @ValueSource(ints = {1, 2, 4})
        void allowsWithinCapacity(int numGuests) {
            assertDoesNotThrow(() -> standardRoom().validateOccupancy(numGuests));
        }

        @DisplayName("최대 인원 초과 시 BAD_REQUEST — 예약 실패 보장 (AC-3.2).")
        @Test
        void throwsBadRequest_whenExceedsMaxCapacity() {
            CoreException e = assertThrows(CoreException.class,
                () -> standardRoom().validateOccupancy(5));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }

        @DisplayName("1명 미만은 BAD_REQUEST.")
        @ParameterizedTest(name = "{0}명 거부")
        @ValueSource(ints = {0, -1})
        void throwsBadRequest_whenBelowOne(int numGuests) {
            CoreException e = assertThrows(CoreException.class,
                () -> standardRoom().validateOccupancy(numGuests));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }
    }

    @DisplayName("canAccommodate는 예외 없이 수용 가능 여부만 반환한다.")
    @Test
    void canAccommodateReturnsBoolean() {
        RoomType roomType = standardRoom();

        assertThat(roomType.canAccommodate(4)).isTrue();
        assertThat(roomType.canAccommodate(5)).isFalse();
        assertThat(roomType.canAccommodate(0)).isFalse();
    }
}
