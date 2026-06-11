package com.stay.interfaces.api.property;

import com.stay.application.property.PropertyFacade;
import com.stay.application.property.PropertyInfo;
import com.stay.domain.property.PropertySortType;
import com.stay.domain.shared.DateRange;
import com.stay.interfaces.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/v1/properties")
public class PropertyV1Controller implements PropertyV1ApiSpec {

    private final PropertyFacade propertyFacade;

    @GetMapping
    @Override
    public ApiResponse<List<PropertyV1Dto.PropertySummaryResponse>> search(
        @RequestParam(required = false) String region,
        @RequestParam(required = false) String sort
    ) {
        List<PropertyInfo.Summary> result = propertyFacade.search(region, PropertySortType.from(sort));
        return ApiResponse.success(result.stream()
            .map(PropertyV1Dto.PropertySummaryResponse::from)
            .toList());
    }

    @GetMapping("/{propertyId}")
    @Override
    public ApiResponse<PropertyV1Dto.PropertyDetailResponse> getDetail(
        @PathVariable Long propertyId,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut,
        @RequestParam(defaultValue = "2") int guests
    ) {
        PropertyInfo.Detail detail =
            propertyFacade.getPropertyDetail(propertyId, new DateRange(checkIn, checkOut), guests);
        return ApiResponse.success(PropertyV1Dto.PropertyDetailResponse.from(detail));
    }
}
