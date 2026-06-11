package com.stay.interfaces.api.wishlist;

import com.stay.domain.user.User;
import com.stay.interfaces.api.ApiResponse;
import com.stay.interfaces.api.auth.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

@Tag(name = "Wishlist V1 API", description = "찜")
public interface WishlistV1ApiSpec {

    @Operation(summary = "찜 등록", description = "멱등 — 이미 찜한 숙소면 no-op")
    ApiResponse<Object> add(@LoginUser User user, WishlistV1Dto.AddRequest request);

    @Operation(summary = "찜 해제", description = "멱등 — 찜하지 않은 숙소면 no-op")
    ApiResponse<Object> remove(@LoginUser User user, Long propertyId);

    @Operation(summary = "내 찜 목록", description = "최신순")
    ApiResponse<List<WishlistV1Dto.WishlistResponse>> getMyWishlists(@LoginUser User user);
}
