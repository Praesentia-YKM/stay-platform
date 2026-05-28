package com.stay.application.user;

import com.stay.domain.user.FakePasswordEncoder;
import com.stay.domain.user.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

class UserInfoTest {

    @DisplayName("UserInfo.from은 이름 마지막 글자와 휴대폰 가운데 4자리를 마스킹한다.")
    @Test
    void masksNameAndPhone() {
        User user = new User("alice123", "홍길동",
            LocalDate.of(1990, 1, 15), "alice@example.com",
            "010-1234-5678", "StrongPw!23", new FakePasswordEncoder());

        UserInfo info = UserInfo.from(user);

        assertAll(
            () -> assertThat(info.loginId()).isEqualTo("alice123"),
            () -> assertThat(info.name()).isEqualTo("홍길*"),
            () -> assertThat(info.phoneNumber()).isEqualTo("010-****-5678"),
            () -> assertThat(info.email()).isEqualTo("alice@example.com")
        );
    }

    @DisplayName("이름이 1글자면 그 자체를 마스킹한다.")
    @Test
    void masksSingleCharName() {
        User user = new User("bob1", "A",
            LocalDate.of(1990, 1, 15), "b@example.com",
            "010-1111-2222", "StrongPw!23", new FakePasswordEncoder());

        UserInfo info = UserInfo.from(user);

        assertThat(info.name()).isEqualTo("*");
    }
}
