package com.stay.interfaces.api.user;

import com.stay.domain.user.User;
import com.stay.interfaces.api.ApiResponse;
import com.stay.interfaces.api.auth.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "User API", description = "회원 도메인")
public interface UserApiSpec {

    @Operation(summary = "회원가입")
    ApiResponse<UserDto.UserResponse> signup(UserDto.SignupRequest request);

    @Operation(summary = "내 정보 조회")
    ApiResponse<UserDto.UserResponse> getMe(@LoginUser User user);

    @Operation(summary = "비밀번호 변경")
    ApiResponse<Object> changePassword(@LoginUser User user, UserDto.ChangePasswordRequest request);
}
