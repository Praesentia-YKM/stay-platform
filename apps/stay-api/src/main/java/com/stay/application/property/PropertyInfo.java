package com.stay.application.property;

import com.stay.domain.property.Amenity;
import com.stay.domain.property.Property;
import com.stay.domain.rate.DailyRoomRate;
import com.stay.domain.roomtype.RoomType;
import com.stay.domain.shared.Money;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public class PropertyInfo {

    public record Summary(
        Long propertyId,
        String name,
        String type,
        String region,
        String address,
        Set<Amenity> amenities,
        double rating,
        long wishCount
    ) {
        public static Summary from(Property property) {
            return new Summary(
                property.getId(),
                property.getName(),
                property.getType().name(),
                property.getLocation().region(),
                property.getLocation().address(),
                property.getAmenities(),
                property.getRating(),
                property.getWishCount()
            );
        }
    }

    public record Detail(Summary property, List<RoomTypeOffer> roomTypes) {
        public static Detail of(Property property, List<RoomTypeOffer> roomTypes) {
            return new Detail(Summary.from(property), roomTypes);
        }
    }

    /** 객실타입별 판매 제안 — 가용성(재고·요금·인원)과 기간 총액. 예약 불가 시 totalPrice는 null. */
    public record RoomTypeOffer(
        Long roomTypeId,
        String name,
        int standardCapacity,
        int maxCapacity,
        boolean available,
        Long totalPrice,
        List<DailyRate> dailyRates
    ) {
        public static RoomTypeOffer of(RoomType roomType, boolean available,
                                       Money totalPrice, List<DailyRoomRate> rates) {
            return new RoomTypeOffer(
                roomType.getId(),
                roomType.getName(),
                roomType.getStandardCapacity(),
                roomType.getMaxCapacity(),
                available,
                totalPrice == null ? null : totalPrice.amount(),
                rates.stream()
                    .map(rate -> new DailyRate(rate.getStayDate(), rate.getPrice().amount()))
                    .toList()
            );
        }
    }

    public record DailyRate(LocalDate stayDate, long price) {}
}
