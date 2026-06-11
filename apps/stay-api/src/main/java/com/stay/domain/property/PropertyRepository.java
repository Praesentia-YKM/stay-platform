package com.stay.domain.property;

import java.util.Optional;
import java.util.List;

public interface PropertyRepository {
    Property save(Property property);

    Optional<Property> findById(Long id);

    /** OPEN 상태 숙소를 지역 필터(옵션) + 정렬 조건으로 검색한다. */
    List<Property> search(String region, PropertySortType sortType);
}
