package com.stay.domain.property;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PropertySortTypeTest {

    @DisplayName("정렬 파라미터 문자열을 정렬 조건으로 변환한다 (대소문자 무관).")
    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
        "recommended, RECOMMENDED",
        "price_asc, PRICE_ASC",
        "rating_desc, RATING_DESC",
        "wishes_desc, WISHES_DESC",
        "PRICE_ASC, PRICE_ASC"
    })
    void parsesSortParameter(String value, PropertySortType expected) {
        assertThat(PropertySortType.from(value)).isEqualTo(expected);
    }

    @DisplayName("미지정(null/공백)은 RECOMMENDED 기본값이다 (AC-7.5).")
    @Test
    void defaultsToRecommended() {
        assertThat(PropertySortType.from(null)).isEqualTo(PropertySortType.RECOMMENDED);
        assertThat(PropertySortType.from("  ")).isEqualTo(PropertySortType.RECOMMENDED);
    }

    @DisplayName("알 수 없는 정렬 값은 BAD_REQUEST (AC-7.5).")
    @Test
    void throwsBadRequest_whenUnknownSort() {
        CoreException e = assertThrows(CoreException.class, () -> PropertySortType.from("popularity"));
        assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
    }
}
