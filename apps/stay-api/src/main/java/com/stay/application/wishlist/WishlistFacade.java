package com.stay.application.wishlist;

import com.stay.domain.property.PropertyService;
import com.stay.domain.wishlist.WishlistService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 찜 유스케이스 — Wishlist 등록/해제와 Property 찜 수 증감을 한 트랜잭션으로 묶는다 (BR-7).
 * 실제 변경이 있을 때만 카운터를 움직인다 (멱등 보장).
 */
@RequiredArgsConstructor
@Component
public class WishlistFacade {

    private final WishlistService wishlistService;
    private final PropertyService propertyService;

    @Transactional
    public void add(Long memberId, Long propertyId) {
        propertyService.getProperty(propertyId); // 숙소 존재 검증
        if (wishlistService.add(memberId, propertyId)) {
            propertyService.increaseWishCount(propertyId);
        }
    }

    @Transactional
    public void remove(Long memberId, Long propertyId) {
        if (wishlistService.remove(memberId, propertyId)) {
            propertyService.decreaseWishCount(propertyId);
        }
    }

    @Transactional(readOnly = true)
    public List<WishlistInfo> getMyWishlists(Long memberId) {
        return wishlistService.getWishlists(memberId).stream()
            .map(wishlist -> WishlistInfo.of(wishlist, propertyService.getProperty(wishlist.getPropertyId())))
            .toList();
    }
}
