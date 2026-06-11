package com.stay.application.wishlist;

import com.stay.domain.property.Amenity;
import com.stay.domain.property.Location;
import com.stay.domain.property.Property;
import com.stay.domain.property.PropertyService;
import com.stay.domain.property.PropertyType;
import com.stay.domain.wishlist.WishlistService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WishlistFacadeTest {

    private static final Long MEMBER_ID = 1L;
    private static final Long PROPERTY_ID = 100L;

    @Mock WishlistService wishlistService;
    @Mock PropertyService propertyService;
    @InjectMocks WishlistFacade facade;

    private Property property() {
        return new Property("스테이호텔", PropertyType.HOTEL,
            new Location("서울", "주소"), null, Set.of(Amenity.WIFI));
    }

    @DisplayName("새로 찜하면 숙소 찜 수를 증가시킨다 (BR-7).")
    @Test
    void addIncreasesWishCount_whenNewlyAdded() {
        when(propertyService.getProperty(PROPERTY_ID)).thenReturn(property());
        when(wishlistService.add(MEMBER_ID, PROPERTY_ID)).thenReturn(true);

        facade.add(MEMBER_ID, PROPERTY_ID);

        verify(propertyService).increaseWishCount(PROPERTY_ID);
    }

    @DisplayName("이미 찜한 숙소(멱등 no-op)는 찜 수를 증가시키지 않는다 — 카운터 정합 보장.")
    @Test
    void addDoesNotIncrease_whenAlreadyWished() {
        when(propertyService.getProperty(PROPERTY_ID)).thenReturn(property());
        when(wishlistService.add(MEMBER_ID, PROPERTY_ID)).thenReturn(false);

        facade.add(MEMBER_ID, PROPERTY_ID);

        verify(propertyService, never()).increaseWishCount(PROPERTY_ID);
    }

    @DisplayName("실제로 해제됐을 때만 찜 수를 감소시킨다.")
    @Test
    void removeDecreasesWishCount_onlyWhenRemoved() {
        when(wishlistService.remove(MEMBER_ID, PROPERTY_ID)).thenReturn(true);
        facade.remove(MEMBER_ID, PROPERTY_ID);
        verify(propertyService).decreaseWishCount(PROPERTY_ID);
    }

    @DisplayName("찜한 적 없는 숙소 해제는 찜 수를 건드리지 않는다.")
    @Test
    void removeDoesNotDecrease_whenNotWished() {
        when(wishlistService.remove(MEMBER_ID, PROPERTY_ID)).thenReturn(false);
        facade.remove(MEMBER_ID, PROPERTY_ID);
        verify(propertyService, never()).decreaseWishCount(PROPERTY_ID);
    }
}
