package com.stay.domain.user;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import com.stay.utils.DatabaseCleanUp;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
class UserServiceIntegrationTest {

    @Autowired UserService userService;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder encoder;
    @Autowired DatabaseCleanUp cleanUp;

    @AfterEach void tearDown() { cleanUp.truncateAllTables(); }

    private User signup(String loginId) {
        return userService.signup(loginId, "홍길동",
            LocalDate.of(1990, 1, 15),
            "alice@example.com", "010-1234-5678", "StrongPw!23");
    }

    @DisplayName("회원가입 시,")
    @Nested
    class Signup {
        @DisplayName("정상 가입되면 DB에 영속되고 비밀번호는 해시 저장된다.")
        @Test
        void persistsUser_whenValid() {
            User saved = signup("alice123");

            User reloaded = userRepository.findById(saved.getId()).orElseThrow();
            assertThat(reloaded.getLoginId()).isEqualTo("alice123");
            assertThat(reloaded.getPasswordHash()).isNotEqualTo("StrongPw!23");
            assertThat(encoder.matches("StrongPw!23", reloaded.getPasswordHash())).isTrue();
        }

        @DisplayName("이미 존재하는 loginId면 CONFLICT.")
        @Test
        void throwsConflict_whenLoginIdExists() {
            signup("alice123");

            CoreException e = assertThrows(CoreException.class, () -> signup("alice123"));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.CONFLICT);
        }
    }

    @DisplayName("인증 시,")
    @Nested
    class Authenticate {
        @DisplayName("loginId+PW가 맞으면 User를 반환한다.")
        @Test
        void returnsUser_whenCredentialsValid() {
            User saved = signup("alice123");

            User authed = userService.authenticate("alice123", "StrongPw!23");

            assertThat(authed.getId()).isEqualTo(saved.getId());
        }

        @DisplayName("미존재 ID와 PW 불일치 모두 동일하게 UNAUTHORIZED.")
        @Test
        void throwsUnauthorized_consistently() {
            signup("alice123");

            CoreException unknown = assertThrows(CoreException.class,
                () -> userService.authenticate("ghost", "StrongPw!23"));
            CoreException wrongPw = assertThrows(CoreException.class,
                () -> userService.authenticate("alice123", "WrongPw!23"));

            assertThat(unknown.getErrorType()).isEqualTo(ErrorType.UNAUTHORIZED);
            assertThat(wrongPw.getErrorType()).isEqualTo(ErrorType.UNAUTHORIZED);
        }
    }

    @DisplayName("비밀번호 변경 시,")
    @Nested
    class ChangePassword {
        @DisplayName("정상 변경 후 새 PW로 인증 가능하다.")
        @Test
        void canAuthenticateWithNewPassword() {
            User saved = signup("alice123");

            userService.changePassword(saved.getId(), "StrongPw!23", "NewSecret!9");

            User authed = userService.authenticate("alice123", "NewSecret!9");
            assertThat(authed.getId()).isEqualTo(saved.getId());
        }
    }
}
