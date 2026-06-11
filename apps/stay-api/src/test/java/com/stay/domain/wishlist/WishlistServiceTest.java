package com.stay.domain.wishlist;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WishlistServiceTest {

    private static final Long MEMBER_ID = 1L;
    private static final Long PROPERTY_ID = 100L;

    private WishlistService wishlistService;

    @BeforeEach
    void setUp() {
        wishlistService = new WishlistService(new FakeWishlistRepository());
    }

    @DisplayName("찜 등록은,")
    @Nested
    class Add {
        @DisplayName("처음 찜하면 true를 반환하고 목록에 추가된다.")
        @Test
        void addsNewWishlist() {
            boolean added = wishlistService.add(MEMBER_ID, PROPERTY_ID);

            assertThat(added).isTrue();
            assertThat(wishlistService.getWishlists(MEMBER_ID)).hasSize(1);
        }

        @DisplayName("같은 숙소를 다시 찜하면 false — 중복 생성 없이 멱등 (AC-2.1, BR-5).")
        @Test
        void isIdempotent_whenDuplicated() {
            wishlistService.add(MEMBER_ID, PROPERTY_ID);

            boolean added = wishlistService.add(MEMBER_ID, PROPERTY_ID);

            assertThat(added).isFalse();
            assertThat(wishlistService.getWishlists(MEMBER_ID)).hasSize(1);
        }

        @DisplayName("다른 회원은 같은 숙소를 독립적으로 찜할 수 있다.")
        @Test
        void differentMembersCanWishSameProperty() {
            wishlistService.add(MEMBER_ID, PROPERTY_ID);

            assertThat(wishlistService.add(2L, PROPERTY_ID)).isTrue();
        }
    }

    @DisplayName("찜 해제는,")
    @Nested
    class Remove {
        @DisplayName("찜한 숙소를 해제하면 true를 반환하고 목록에서 사라진다 (AC-2.2).")
        @Test
        void removesWishlist() {
            wishlistService.add(MEMBER_ID, PROPERTY_ID);

            boolean removed = wishlistService.remove(MEMBER_ID, PROPERTY_ID);

            assertThat(removed).isTrue();
            assertThat(wishlistService.getWishlists(MEMBER_ID)).isEmpty();
        }

        @DisplayName("찜한 적 없는 숙소 해제는 false — 멱등.")
        @Test
        void isIdempotent_whenNotWished() {
            assertThat(wishlistService.remove(MEMBER_ID, PROPERTY_ID)).isFalse();
        }
    }

    @DisplayName("찜 목록은 최신순으로 조회된다 (AC-2.3).")
    @Test
    void listsLatestFirst() {
        wishlistService.add(MEMBER_ID, 100L);
        wishlistService.add(MEMBER_ID, 200L);
        wishlistService.add(MEMBER_ID, 300L);

        assertThat(wishlistService.getWishlists(MEMBER_ID))
            .extracting(Wishlist::getPropertyId)
            .containsExactly(300L, 200L, 100L);
    }
}
