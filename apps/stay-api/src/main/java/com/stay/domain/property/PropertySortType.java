package com.stay.domain.property;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;

/**
 * 숙소 검색 정렬 조건.
 */
public enum PropertySortType {
    RECOMMENDED,
    PRICE_ASC,
    RATING_DESC,
    WISHES_DESC;

    /** API 파라미터 문자열 → 정렬 조건. 미지정은 RECOMMENDED, 알 수 없는 값은 400. */
    public static PropertySortType from(String value) {
        if (value == null || value.isBlank()) {
            return RECOMMENDED;
        }
        return switch (value.toLowerCase()) {
            case "recommended" -> RECOMMENDED;
            case "price_asc" -> PRICE_ASC;
            case "rating_desc" -> RATING_DESC;
            case "wishes_desc" -> WISHES_DESC;
            default -> throw new CoreException(ErrorType.BAD_REQUEST, "지원하지 않는 정렬 조건입니다: " + value);
        };
    }
}
