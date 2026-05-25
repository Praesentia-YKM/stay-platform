package com.stay.domain.user;

import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PasswordPolicyTest {

    private static final LocalDate BIRTH = LocalDate.of(1990, 1, 15);

    @DisplayName("비밀번호 정책 검증 시,")
    @Nested
    class Validate {

        @DisplayName("길이가 8~16자 사이면 통과한다. (8, 16 경계)")
        @ParameterizedTest
        @ValueSource(strings = {"Abcd123!", "Abcdefgh12345!@#"})
        void passes_whenLengthIsWithinBounds(String pw) {
            assertThatCode(() -> PasswordPolicy.validate(pw, BIRTH)).doesNotThrowAnyException();
        }

        @DisplayName("길이가 7자 이하 또는 17자 이상이면 BAD_REQUEST.")
        @ParameterizedTest
        @ValueSource(strings = {"Abc12!@", "Abcdefgh12345!@#X"})
        void throwsBadRequest_whenLengthOutOfBounds(String pw) {
            CoreException e = assertThrows(CoreException.class,
                () -> PasswordPolicy.validate(pw, BIRTH));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }

        @DisplayName("허용 문자집합 외(한글/공백/이모지) 1자라도 있으면 BAD_REQUEST.")
        @ParameterizedTest
        @ValueSource(strings = {"Abcd한글1!", "Abcd 12!@", "Abcd12!😀"})
        void throwsBadRequest_whenContainsDisallowedChar(String pw) {
            CoreException e = assertThrows(CoreException.class,
                () -> PasswordPolicy.validate(pw, BIRTH));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }

        @DisplayName("생년월일 substring 패턴(yyyyMMdd, yyMMdd, MMdd, yyyy) 포함 시 BAD_REQUEST.")
        @ParameterizedTest
        @ValueSource(strings = {
            "Pw19900115!",
            "Pw900115!a",
            "Pw0115!abc",
            "Pw1990!abc"
        })
        void throwsBadRequest_whenContainsBirthDate(String pw) {
            CoreException e = assertThrows(CoreException.class,
                () -> PasswordPolicy.validate(pw, BIRTH));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }

        @DisplayName("단독 MM 또는 dd만 포함되면 통과한다 (오탐 회피).")
        @Test
        void passes_whenContainsOnlyMonthOrDay() {
            assertThatCode(() -> PasswordPolicy.validate("Pw01abc!", BIRTH)).doesNotThrowAnyException();
            assertThatCode(() -> PasswordPolicy.validate("Pw15abc!", BIRTH)).doesNotThrowAnyException();
        }

        @DisplayName("모든 규칙을 만족하면 통과한다.")
        @Test
        void passes_whenAllRulesSatisfied() {
            assertThatCode(() -> PasswordPolicy.validate("StrongPw!23", BIRTH))
                .doesNotThrowAnyException();
        }
    }
}
