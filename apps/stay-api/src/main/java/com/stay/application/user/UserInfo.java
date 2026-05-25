package com.stay.application.user;

import com.stay.domain.user.User;

import java.time.LocalDate;

public record UserInfo(
    String loginId,
    String name,
    LocalDate birthDate,
    String email,
    String phoneNumber
) {
    public static UserInfo from(User user) {
        return new UserInfo(
            user.getLoginId(),
            maskName(user.getName()),
            user.getBirthDate(),
            user.getEmail(),
            maskPhone(user.getPhoneNumber())
        );
    }

    private static String maskName(String name) {
        if (name.length() <= 1) return "*";
        return name.substring(0, name.length() - 1) + "*";
    }

    private static String maskPhone(String phone) {
        return phone.replaceFirst("-\\d{4}-", "-****-");
    }
}
