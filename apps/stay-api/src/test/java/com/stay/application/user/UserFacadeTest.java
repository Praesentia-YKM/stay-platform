package com.stay.application.user;

import com.stay.domain.user.FakePasswordEncoder;
import com.stay.domain.user.User;
import com.stay.domain.user.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserFacadeTest {

    @Mock UserService userService;
    @InjectMocks UserFacade userFacade;

    @DisplayName("signup은 UserService.signup에 위임하고 마스킹된 Info를 반환한다.")
    @Test
    void signupDelegatesAndReturnsMaskedInfo() {
        User created = new User("alice123", "홍길동",
            LocalDate.of(1990, 1, 15), "alice@example.com",
            "010-1234-5678", "StrongPw!23", new FakePasswordEncoder());
        when(userService.signup(eq("alice123"), eq("홍길동"), any(), any(), any(), any()))
            .thenReturn(created);

        UserInfo info = userFacade.signup(new UserCommand.Signup(
            "alice123", "홍길동", LocalDate.of(1990, 1, 15),
            "alice@example.com", "010-1234-5678", "StrongPw!23"));

        assertThat(info.name()).isEqualTo("홍길*");
        assertThat(info.phoneNumber()).isEqualTo("010-****-5678");
        verify(userService).signup("alice123", "홍길동",
            LocalDate.of(1990, 1, 15), "alice@example.com",
            "010-1234-5678", "StrongPw!23");
    }

    @DisplayName("changePassword는 UserService.changePassword에 위임한다.")
    @Test
    void changePasswordDelegates() {
        userFacade.changePassword(new UserCommand.ChangePassword(42L, "Old!23456", "New!234567"));
        verify(userService).changePassword(42L, "Old!23456", "New!234567");
    }
}
