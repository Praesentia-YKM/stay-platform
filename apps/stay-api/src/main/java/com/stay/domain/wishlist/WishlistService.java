package com.stay.domain.wishlist;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 찜 등록/해제는 멱등 — 중복 찜·없는 찜 해제는 에러가 아니라 no-op.
 * 반환값(실제 변경 여부)으로 상위 레이어가 찜 수 증감을 결정한다 (BR-7).
 */
@RequiredArgsConstructor
@Component
public class WishlistService {

    private final WishlistRepository wishlistRepository;

    /** @return 새로 등록되었으면 true, 이미 찜한 상태였으면 false (AC-2.1 멱등) */
    @Transactional
    public boolean add(Long memberId, Long propertyId) {
        if (wishlistRepository.findByMemberIdAndPropertyId(memberId, propertyId).isPresent()) {
            return false;
        }
        wishlistRepository.save(new Wishlist(memberId, propertyId));
        return true;
    }

    /** @return 실제로 해제되었으면 true, 찜한 적 없으면 false (멱등) */
    @Transactional
    public boolean remove(Long memberId, Long propertyId) {
        return wishlistRepository.findByMemberIdAndPropertyId(memberId, propertyId)
            .map(wishlist -> {
                wishlistRepository.delete(wishlist);
                return true;
            })
            .orElse(false);
    }

    @Transactional(readOnly = true)
    public List<Wishlist> getWishlists(Long memberId) {
        return wishlistRepository.findAllByMemberId(memberId);
    }
}
