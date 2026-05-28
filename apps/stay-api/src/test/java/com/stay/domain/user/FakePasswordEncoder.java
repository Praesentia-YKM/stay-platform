package com.stay.domain.user;

public class FakePasswordEncoder implements PasswordEncoder {
    private static final String PREFIX = "enc:";

    @Override
    public String encode(String rawPassword) {
        return PREFIX + rawPassword;
    }

    @Override
    public boolean matches(String rawPassword, String encodedPassword) {
        return encodedPassword != null && encodedPassword.equals(PREFIX + rawPassword);
    }
}
