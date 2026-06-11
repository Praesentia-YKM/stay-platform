package com.stay.application.property;

import com.stay.domain.inventory.InventoryService;
import com.stay.domain.property.Property;
import com.stay.domain.property.PropertyService;
import com.stay.domain.property.PropertySortType;
import com.stay.domain.rate.DailyRoomRate;
import com.stay.domain.rate.RateService;
import com.stay.domain.rate.StayPriceCalculator;
import com.stay.domain.roomtype.RoomType;
import com.stay.domain.roomtype.RoomTypeService;
import com.stay.domain.shared.DateRange;
import com.stay.domain.shared.Money;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 숙소 탐색 유스케이스 — Property + RoomType + DailyRoomInventory + DailyRoomRate 조합 (orchestration 전담).
 */
@RequiredArgsConstructor
@Component
public class PropertyFacade {

    private final PropertyService propertyService;
    private final RoomTypeService roomTypeService;
    private final InventoryService inventoryService;
    private final RateService rateService;
    private final StayPriceCalculator stayPriceCalculator;

    @Transactional(readOnly = true)
    public List<PropertyInfo.Summary> search(String region, PropertySortType sortType) {
        return propertyService.search(region, sortType).stream()
            .map(PropertyInfo.Summary::from)
            .toList();
    }

    /** 숙소 상세 — 기간·인원 기준으로 객실타입별 예약 가능 여부와 총액을 함께 내려준다 (AC-1.1~1.3). */
    @Transactional(readOnly = true)
    public PropertyInfo.Detail getPropertyDetail(Long propertyId, DateRange period, int numGuests) {
        Property property = propertyService.getProperty(propertyId);
        List<RoomType> roomTypes = roomTypeService.getRoomTypes(propertyId);
        List<PropertyInfo.RoomTypeOffer> offers = roomTypes.stream()
            .map(roomType -> toOffer(roomType, period, numGuests))
            .toList();
        return PropertyInfo.Detail.of(property, offers);
    }

    private PropertyInfo.RoomTypeOffer toOffer(RoomType roomType, DateRange period, int numGuests) {
        List<DailyRoomRate> rates = rateService.getRatesForStay(roomType.getId(), period);
        boolean ratesCovered = stayPriceCalculator.covers(period, rates);
        boolean inventoryAvailable = inventoryService.isAvailable(roomType.getId(), period);
        boolean capacityFit = roomType.canAccommodate(numGuests);

        boolean available = ratesCovered && inventoryAvailable && capacityFit;
        Money totalPrice = ratesCovered ? stayPriceCalculator.calculateTotal(period, rates) : null;
        return PropertyInfo.RoomTypeOffer.of(roomType, available, totalPrice, rates);
    }
}
