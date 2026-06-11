package com.stay.domain.wishlist;

import java.util.List;
import java.util.Optional;

public interface WishlistRepository {
    Wishlist save(Wishlist wishlist);

    Optional<Wishlist> findByMemberIdAndPropertyId(Long memberId, Long propertyId);

    /** 회원의 찜 목록 — 최신순 (AC-2.3). */
    List<Wishlist> findAllByMemberId(Long memberId);

    void delete(Wishlist wishlist);
}
