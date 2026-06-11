package com.stay.interfaces.api.property;

import com.stay.interfaces.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Property V1 API", description = "숙소 탐색")
public interface PropertyV1ApiSpec {

    @Operation(summary = "숙소 검색", description = "지역 필터 + 정렬(recommended/price_asc/rating_desc/wishes_desc)")
    ApiResponse<List<PropertyV1Dto.PropertySummaryResponse>> search(String region, String sort);

    @Operation(summary = "숙소 상세", description = "기간·인원 기준 객실타입별 예약 가능 여부와 일자별 요금/총액")
    ApiResponse<PropertyV1Dto.PropertyDetailResponse> getDetail(
        Long propertyId, LocalDate checkIn, LocalDate checkOut, int guests);
}
