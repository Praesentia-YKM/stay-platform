package com.stay.domain.property;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PropertyTest {

    private Property newProperty() {
        return new Property("스테이호텔 강남", PropertyType.HOTEL,
            new Location("서울", "서울시 강남구 테헤란로 1"), "비즈니스 호텔",
            Set.of(Amenity.WIFI, Amenity.PARKING));
    }

    @DisplayName("숙소를 생성할 때,")
    @Nested
    class Create {
        @DisplayName("유효한 값이면 OPEN 상태, 평점 0, 찜 수 0으로 생성된다.")
        @Test
        void createsWithDefaults() {
            Property property = newProperty();

            assertAll(
                () -> assertThat(property.isOpen()).isTrue(),
                () -> assertThat(property.getRating()).isEqualTo(0.0),
                () -> assertThat(property.getWishCount()).isZero(),
                () -> assertThat(property.getAmenities()).containsExactlyInAnyOrder(Amenity.WIFI, Amenity.PARKING)
            );
        }

        @DisplayName("숙소명이 비어있으면 BAD_REQUEST.")
        @Test
        void throwsBadRequest_whenNameBlank() {
            CoreException e = assertThrows(CoreException.class,
                () -> new Property("  ", PropertyType.HOTEL,
                    new Location("서울", "주소"), null, Set.of()));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }

        @DisplayName("유형/위치가 null이면 BAD_REQUEST.")
        @Test
        void throwsBadRequest_whenTypeOrLocationNull() {
            assertThrows(CoreException.class,
                () -> new Property("호텔", null, new Location("서울", "주소"), null, Set.of()));
            assertThrows(CoreException.class,
                () -> new Property("호텔", PropertyType.HOTEL, null, null, Set.of()));
        }

        @DisplayName("Location의 지역/주소가 비어있으면 BAD_REQUEST.")
        @Test
        void throwsBadRequest_whenLocationBlank() {
            assertThrows(CoreException.class, () -> new Location(" ", "주소"));
            assertThrows(CoreException.class, () -> new Location("서울", " "));
        }
    }

    @DisplayName("찜 수는,")
    @Nested
    class WishCount {
        @DisplayName("증가/감소가 정상 반영된다.")
        @Test
        void increaseAndDecrease() {
            Property property = newProperty();

            property.increaseWishCount();
            property.increaseWishCount();
            property.decreaseWishCount();

            assertThat(property.getWishCount()).isEqualTo(1);
        }

        @DisplayName("0에서 감소하면 CONFLICT — 음수 금지 (BR-7).")
        @Test
        void throwsConflict_whenDecreaseBelowZero() {
            Property property = newProperty();

            CoreException e = assertThrows(CoreException.class, property::decreaseWishCount);
            assertThat(e.getErrorType()).isEqualTo(ErrorType.CONFLICT);
            assertThat(property.getWishCount()).isZero();
        }
    }

    @DisplayName("평점 갱신은 0.0~5.0 범위만 허용한다.")
    @ParameterizedTest(name = "rating = {0}")
    @ValueSource(doubles = {-0.1, 5.1})
    void throwsBadRequest_whenRatingOutOfRange(double rating) {
        Property property = newProperty();

        CoreException e = assertThrows(CoreException.class, () -> property.updateRating(rating));
        assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
    }

    @DisplayName("경계값 0.0과 5.0은 유효한 평점이다.")
    @Test
    void acceptsBoundaryRatings() {
        Property property = newProperty();

        property.updateRating(5.0);
        assertThat(property.getRating()).isEqualTo(5.0);

        property.updateRating(0.0);
        assertThat(property.getRating()).isEqualTo(0.0);
    }
}
