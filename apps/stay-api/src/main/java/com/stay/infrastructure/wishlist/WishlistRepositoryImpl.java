package com.stay.infrastructure.wishlist;

import com.stay.domain.wishlist.Wishlist;
import com.stay.domain.wishlist.WishlistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@RequiredArgsConstructor
@Component
public class WishlistRepositoryImpl implements WishlistRepository {

    private final WishlistJpaRepository wishlistJpaRepository;

    @Override
    public Wishlist save(Wishlist wishlist) {
        return wishlistJpaRepository.save(wishlist);
    }

    @Override
    public Optional<Wishlist> findByMemberIdAndPropertyId(Long memberId, Long propertyId) {
        return wishlistJpaRepository.findByMemberIdAndPropertyId(memberId, propertyId);
    }

    @Override
    public List<Wishlist> findAllByMemberId(Long memberId) {
        return wishlistJpaRepository.findAllByMemberIdOrderByIdDesc(memberId);
    }

    @Override
    public void delete(Wishlist wishlist) {
        wishlistJpaRepository.delete(wishlist);
    }
}
