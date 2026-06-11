package com.stay.application.wishlist;

import com.stay.domain.property.Property;
import com.stay.domain.wishlist.Wishlist;

import java.time.ZonedDateTime;

public record WishlistInfo(
    Long propertyId,
    String name,
    String region,
    double rating,
    long wishCount,
    ZonedDateTime wishedAt
) {
    public static WishlistInfo of(Wishlist wishlist, Property property) {
        return new WishlistInfo(
            property.getId(),
            property.getName(),
            property.getLocation().region(),
            property.getRating(),
            property.getWishCount(),
            wishlist.getCreatedAt()
        );
    }
}
