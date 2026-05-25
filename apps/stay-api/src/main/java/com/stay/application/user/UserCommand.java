package com.stay.application.user;

import java.time.LocalDate;

public class UserCommand {
    public record Signup(
        String loginId,
        String name,
        LocalDate birthDate,
        String email,
        String phoneNumber,
        String password
    ) {}

    public record ChangePassword(
        Long userId,
        String currentPassword,
        String newPassword
    ) {}
}
