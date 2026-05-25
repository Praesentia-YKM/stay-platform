package com.stay.interfaces.api.user;

import com.stay.application.user.UserCommand;
import com.stay.application.user.UserInfo;

import java.time.LocalDate;

public class UserDto {

    public record SignupRequest(
        String loginId,
        String name,
        LocalDate birthDate,
        String email,
        String phoneNumber,
        String password
    ) {
        public UserCommand.Signup toCommand() {
            return new UserCommand.Signup(loginId, name, birthDate, email, phoneNumber, password);
        }
    }

    public record ChangePasswordRequest(String currentPassword, String newPassword) {
        public UserCommand.ChangePassword toCommand(Long userId) {
            return new UserCommand.ChangePassword(userId, currentPassword, newPassword);
        }
    }

    public record UserResponse(
        String loginId,
        String name,
        LocalDate birthDate,
        String email,
        String phoneNumber
    ) {
        public static UserResponse from(UserInfo info) {
            return new UserResponse(info.loginId(), info.name(),
                info.birthDate(), info.email(), info.phoneNumber());
        }
    }
}
