package com.stay.domain.wishlist;

import com.stay.support.fixture.EntityIdSupport;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

public class FakeWishlistRepository implements WishlistRepository {

    private final List<Wishlist> store = new ArrayList<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public Wishlist save(Wishlist wishlist) {
        EntityIdSupport.withId(wishlist, sequence.incrementAndGet());
        store.add(wishlist);
        return wishlist;
    }

    @Override
    public Optional<Wishlist> findByMemberIdAndPropertyId(Long memberId, Long propertyId) {
        return store.stream()
            .filter(wishlist -> wishlist.getMemberId().equals(memberId)
                && wishlist.getPropertyId().equals(propertyId))
            .findFirst();
    }

    @Override
    public List<Wishlist> findAllByMemberId(Long memberId) {
        return store.stream()
            .filter(wishlist -> wishlist.getMemberId().equals(memberId))
            .sorted(Comparator.comparing(Wishlist::getId).reversed())
            .toList();
    }

    @Override
    public void delete(Wishlist wishlist) {
        store.remove(wishlist);
    }
}
