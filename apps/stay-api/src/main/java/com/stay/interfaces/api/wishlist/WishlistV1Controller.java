package com.stay.interfaces.api.wishlist;

import com.stay.application.wishlist.WishlistFacade;
import com.stay.domain.user.User;
import com.stay.interfaces.api.ApiResponse;
import com.stay.interfaces.api.auth.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/v1/wishlists")
public class WishlistV1Controller implements WishlistV1ApiSpec {

    private final WishlistFacade wishlistFacade;

    @PostMapping
    @Override
    public ApiResponse<Object> add(@LoginUser User user,
                                   @RequestBody WishlistV1Dto.AddRequest request) {
        wishlistFacade.add(user.getId(), request.propertyId());
        return ApiResponse.success();
    }

    @DeleteMapping("/{propertyId}")
    @Override
    public ApiResponse<Object> remove(@LoginUser User user, @PathVariable Long propertyId) {
        wishlistFacade.remove(user.getId(), propertyId);
        return ApiResponse.success();
    }

    @GetMapping
    @Override
    public ApiResponse<List<WishlistV1Dto.WishlistResponse>> getMyWishlists(@LoginUser User user) {
        return ApiResponse.success(wishlistFacade.getMyWishlists(user.getId()).stream()
            .map(WishlistV1Dto.WishlistResponse::from)
            .toList());
    }
}
