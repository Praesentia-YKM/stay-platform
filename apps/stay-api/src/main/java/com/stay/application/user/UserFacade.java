package com.stay.application.user;

import com.stay.domain.user.User;
import com.stay.domain.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@RequiredArgsConstructor
@Component
public class UserFacade {
    private final UserService userService;

    public UserInfo signup(UserCommand.Signup cmd) {
        User user = userService.signup(cmd.loginId(), cmd.name(), cmd.birthDate(),
            cmd.email(), cmd.phoneNumber(), cmd.password());
        return UserInfo.from(user);
    }

    public UserInfo getMe(User authenticated) {
        return UserInfo.from(authenticated);
    }

    public void changePassword(UserCommand.ChangePassword cmd) {
        userService.changePassword(cmd.userId(), cmd.currentPassword(), cmd.newPassword());
    }
}
