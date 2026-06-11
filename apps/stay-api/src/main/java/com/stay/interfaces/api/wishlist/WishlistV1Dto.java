package com.stay.interfaces.api.wishlist;

import com.stay.application.wishlist.WishlistInfo;

import java.time.ZonedDateTime;

public class WishlistV1Dto {

    public record AddRequest(Long propertyId) {}

    public record WishlistResponse(
        Long propertyId,
        String name,
        String region,
        double rating,
        long wishCount,
        ZonedDateTime wishedAt
    ) {
        public static WishlistResponse from(WishlistInfo info) {
            return new WishlistResponse(info.propertyId(), info.name(), info.region(),
                info.rating(), info.wishCount(), info.wishedAt());
        }
    }
}
