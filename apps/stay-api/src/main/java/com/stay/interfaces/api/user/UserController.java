package com.stay.interfaces.api.user;

import com.stay.application.user.UserFacade;
import com.stay.application.user.UserInfo;
import com.stay.domain.user.User;
import com.stay.interfaces.api.ApiResponse;
import com.stay.interfaces.api.auth.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/v1/users")
public class UserController implements UserApiSpec {

    private final UserFacade userFacade;

    @PostMapping
    @Override
    public ApiResponse<UserDto.UserResponse> signup(@RequestBody UserDto.SignupRequest request) {
        UserInfo info = userFacade.signup(request.toCommand());
        return ApiResponse.success(UserDto.UserResponse.from(info));
    }

    @GetMapping("/me")
    @Override
    public ApiResponse<UserDto.UserResponse> getMe(@LoginUser User user) {
        return ApiResponse.success(UserDto.UserResponse.from(userFacade.getMe(user)));
    }

    @PutMapping("/password")
    @Override
    public ApiResponse<Object> changePassword(@LoginUser User user,
                                              @RequestBody UserDto.ChangePasswordRequest request) {
        userFacade.changePassword(request.toCommand(user.getId()));
        return ApiResponse.success();
    }
}
