package com.stay.domain.user;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UserTest {

    private static final PasswordEncoder ENCODER = new FakePasswordEncoder();
    private static final LocalDate BIRTH = LocalDate.of(1990, 1, 15);

    private User newUser(String loginId, String name, String email, String phone, String pw) {
        return new User(loginId, name, BIRTH, email, phone, pw, ENCODER);
    }

    @DisplayName("회원을 생성할 때,")
    @Nested
    class Create {
        @DisplayName("모든 필드가 유효하면 생성되고 비밀번호는 해시 저장된다.")
        @Test
        void createsUser_whenAllFieldsValid() {
            User user = newUser("alice123", "홍길동", "alice@example.com",
                "010-1234-5678", "StrongPw!23");

            assertAll(
                () -> assertThat(user.getLoginId()).isEqualTo("alice123"),
                () -> assertThat(user.getName()).isEqualTo("홍길동"),
                () -> assertThat(user.getPasswordHash()).isEqualTo("enc:StrongPw!23"),
                () -> assertThat(user.getPasswordHash()).isNotEqualTo("StrongPw!23")
            );
        }

        @DisplayName("loginId가 영문/숫자 외 문자를 포함하면 BAD_REQUEST.")
        @Test
        void throwsBadRequest_whenLoginIdHasInvalidChars() {
            CoreException e = assertThrows(CoreException.class,
                () -> newUser("alice_123", "홍길동", "a@b.com",
                    "010-1234-5678", "StrongPw!23"));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }

        @DisplayName("이름이 빈 값이면 BAD_REQUEST.")
        @Test
        void throwsBadRequest_whenNameBlank() {
            CoreException e = assertThrows(CoreException.class,
                () -> newUser("alice123", "  ", "a@b.com",
                    "010-1234-5678", "StrongPw!23"));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }

        @DisplayName("이메일 형식이 잘못되면 BAD_REQUEST.")
        @Test
        void throwsBadRequest_whenEmailInvalid() {
            CoreException e = assertThrows(CoreException.class,
                () -> newUser("alice123", "홍길동", "not-an-email",
                    "010-1234-5678", "StrongPw!23"));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }

        @DisplayName("휴대폰 형식이 010-XXXX-XXXX 가 아니면 BAD_REQUEST.")
        @Test
        void throwsBadRequest_whenPhoneInvalid() {
            CoreException e = assertThrows(CoreException.class,
                () -> newUser("alice123", "홍길동", "a@b.com",
                    "01012345678", "StrongPw!23"));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }

        @DisplayName("비밀번호가 PasswordPolicy를 위반하면 BAD_REQUEST.")
        @Test
        void throwsBadRequest_whenPasswordViolatesPolicy() {
            CoreException e = assertThrows(CoreException.class,
                () -> newUser("alice123", "홍길동", "a@b.com",
                    "010-1234-5678", "short"));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }
    }

    @DisplayName("비밀번호를 변경할 때,")
    @Nested
    class ChangePassword {
        @DisplayName("현재 비밀번호가 맞고 새 비밀번호가 정책을 만족하면 변경된다.")
        @Test
        void changesPassword_whenValid() {
            User user = newUser("alice123", "홍길동", "a@b.com",
                "010-1234-5678", "StrongPw!23");

            user.changePassword("StrongPw!23", "NewSecret!9", ENCODER);

            assertThat(user.getPasswordHash()).isEqualTo("enc:NewSecret!9");
        }

        @DisplayName("현재 비밀번호가 틀리면 UNAUTHORIZED.")
        @Test
        void throwsUnauthorized_whenCurrentMismatch() {
            User user = newUser("alice123", "홍길동", "a@b.com",
                "010-1234-5678", "StrongPw!23");

            CoreException e = assertThrows(CoreException.class,
                () -> user.changePassword("WrongPw!23", "NewSecret!9", ENCODER));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.UNAUTHORIZED);
        }

        @DisplayName("새 비밀번호가 현재와 같으면 BAD_REQUEST.")
        @Test
        void throwsBadRequest_whenNewSameAsCurrent() {
            User user = newUser("alice123", "홍길동", "a@b.com",
                "010-1234-5678", "StrongPw!23");

            CoreException e = assertThrows(CoreException.class,
                () -> user.changePassword("StrongPw!23", "StrongPw!23", ENCODER));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }
    }

    @DisplayName("verifyPassword는 일치 여부를 반환한다.")
    @Test
    void verifyPasswordReturnsMatch() {
        User user = newUser("alice123", "홍길동", "a@b.com",
            "010-1234-5678", "StrongPw!23");

        assertAll(
            () -> assertThat(user.verifyPassword("StrongPw!23", ENCODER)).isTrue(),
            () -> assertThat(user.verifyPassword("Wrong!!23", ENCODER)).isFalse()
        );
    }
}
