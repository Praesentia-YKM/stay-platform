package com.stay.infrastructure.wishlist;

import com.stay.domain.wishlist.Wishlist;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WishlistJpaRepository extends JpaRepository<Wishlist, Long> {
    Optional<Wishlist> findByMemberIdAndPropertyId(Long memberId, Long propertyId);

    List<Wishlist> findAllByMemberIdOrderByIdDesc(Long memberId);
}
