package com.stay.interfaces.api.property;

import com.stay.application.property.PropertyInfo;
import com.stay.domain.property.Amenity;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public class PropertyV1Dto {

    public record PropertySummaryResponse(
        Long propertyId,
        String name,
        String type,
        String region,
        String address,
        Set<Amenity> amenities,
        double rating,
        long wishCount
    ) {
        public static PropertySummaryResponse from(PropertyInfo.Summary info) {
            return new PropertySummaryResponse(info.propertyId(), info.name(), info.type(),
                info.region(), info.address(), info.amenities(), info.rating(), info.wishCount());
        }
    }

    public record PropertyDetailResponse(
        PropertySummaryResponse property,
        List<RoomTypeOfferResponse> roomTypes
    ) {
        public static PropertyDetailResponse from(PropertyInfo.Detail info) {
            return new PropertyDetailResponse(
                PropertySummaryResponse.from(info.property()),
                info.roomTypes().stream().map(RoomTypeOfferResponse::from).toList()
            );
        }
    }

    public record RoomTypeOfferResponse(
        Long roomTypeId,
        String name,
        int standardCapacity,
        int maxCapacity,
        boolean available,
        Long totalPrice,
        List<DailyRateResponse> dailyRates
    ) {
        public static RoomTypeOfferResponse from(PropertyInfo.RoomTypeOffer offer) {
            return new RoomTypeOfferResponse(offer.roomTypeId(), offer.name(),
                offer.standardCapacity(), offer.maxCapacity(), offer.available(), offer.totalPrice(),
                offer.dailyRates().stream().map(DailyRateResponse::from).toList());
        }
    }

    public record DailyRateResponse(LocalDate stayDate, long price) {
        public static DailyRateResponse from(PropertyInfo.DailyRate rate) {
            return new DailyRateResponse(rate.stayDate(), rate.price());
        }
    }
}
