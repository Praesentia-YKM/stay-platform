package com.stay.interfaces.api;

import com.stay.interfaces.api.user.UserDto;
import com.stay.utils.DatabaseCleanUp;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UserApiE2ETest {

    @Autowired TestRestTemplate restTemplate;
    @Autowired DatabaseCleanUp cleanUp;

    @AfterEach void tearDown() { cleanUp.truncateAllTables(); }

    private static final ParameterizedTypeReference<ApiResponse<UserDto.UserResponse>> USER_RES =
        new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<Object>> VOID_RES =
        new ParameterizedTypeReference<>() {};

    private static UserDto.SignupRequest validSignup() {
        return new UserDto.SignupRequest("alice123", "홍길동",
            LocalDate.of(1990, 1, 15), "alice@example.com",
            "010-1234-5678", "StrongPw!23");
    }

    private HttpHeaders authHeaders(String loginId, String pw) {
        HttpHeaders h = new HttpHeaders();
        h.add("X-Loopers-LoginId", loginId);
        h.add("X-Loopers-LoginPw", pw);
        return h;
    }

    @DisplayName("POST /api/v1/users")
    @Nested
    class Signup {
        @DisplayName("정상 가입 시 200 + 마스킹된 응답.")
        @Test
        void returnsMasked_whenValid() {
            ResponseEntity<ApiResponse<UserDto.UserResponse>> res =
                restTemplate.exchange("/api/v1/users", HttpMethod.POST,
                    new HttpEntity<>(validSignup()), USER_RES);

            assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(res.getBody().data().name()).isEqualTo("홍길*");
            assertThat(res.getBody().data().phoneNumber()).isEqualTo("010-****-5678");
        }

        @DisplayName("중복 loginId면 409.")
        @Test
        void returns409_whenDuplicate() {
            restTemplate.postForEntity("/api/v1/users", validSignup(), ApiResponse.class);
            ResponseEntity<ApiResponse<UserDto.UserResponse>> res =
                restTemplate.exchange("/api/v1/users", HttpMethod.POST,
                    new HttpEntity<>(validSignup()), USER_RES);

            assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        }

        @DisplayName("비밀번호 정책 위반 시 400.")
        @Test
        void returns400_whenPasswordPolicyViolated() {
            UserDto.SignupRequest bad = new UserDto.SignupRequest("alice123", "홍길동",
                LocalDate.of(1990, 1, 15), "alice@example.com",
                "010-1234-5678", "short");

            ResponseEntity<ApiResponse<UserDto.UserResponse>> res =
                restTemplate.exchange("/api/v1/users", HttpMethod.POST,
                    new HttpEntity<>(bad), USER_RES);

            assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
    }

    @DisplayName("GET /api/v1/users/me")
    @Nested
    class GetMe {
        @DisplayName("헤더 없이 호출하면 401.")
        @Test
        void returns401_whenNoHeader() {
            ResponseEntity<ApiResponse<UserDto.UserResponse>> res =
                restTemplate.exchange("/api/v1/users/me", HttpMethod.GET,
                    new HttpEntity<>(null), USER_RES);

            assertThat(res.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        @DisplayName("가입 후 정상 헤더로 호출하면 마스킹된 정보 반환.")
        @Test
        void returnsMaskedMe() {
            restTemplate.postForEntity("/api/v1/users", validSignup(), ApiResponse.class);

            ResponseEntity<ApiResponse<UserDto.UserResponse>> res =
                restTemplate.exchange("/api/v1/users/me", HttpMethod.GET,
                    new HttpEntity<>(authHeaders("alice123", "StrongPw!23")), USER_RES);

            assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(res.getBody().data().phoneNumber()).isEqualTo("010-****-5678");
            assertThat(res.getBody().data().name()).isEqualTo("홍길*");
        }
    }

    @DisplayName("PUT /api/v1/users/password")
    @Nested
    class ChangePassword {
        @DisplayName("현재 PW 틀리면 401.")
        @Test
        void returns401_whenCurrentWrong() {
            restTemplate.postForEntity("/api/v1/users", validSignup(), ApiResponse.class);

            UserDto.ChangePasswordRequest bad = new UserDto.ChangePasswordRequest(
                "WrongPw!23", "NewSecret!9");
            ResponseEntity<ApiResponse<Object>> res =
                restTemplate.exchange("/api/v1/users/password", HttpMethod.PUT,
                    new HttpEntity<>(bad, authHeaders("alice123", "StrongPw!23")), VOID_RES);

            assertThat(res.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        @DisplayName("새 PW가 현재와 같으면 400.")
        @Test
        void returns400_whenNewSameAsCurrent() {
            restTemplate.postForEntity("/api/v1/users", validSignup(), ApiResponse.class);

            UserDto.ChangePasswordRequest same = new UserDto.ChangePasswordRequest(
                "StrongPw!23", "StrongPw!23");
            ResponseEntity<ApiResponse<Object>> res =
                restTemplate.exchange("/api/v1/users/password", HttpMethod.PUT,
                    new HttpEntity<>(same, authHeaders("alice123", "StrongPw!23")), VOID_RES);

            assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @DisplayName("정상 변경 후 새 PW로 /me 200.")
        @Test
        void canGetMeWithNewPassword() {
            restTemplate.postForEntity("/api/v1/users", validSignup(), ApiResponse.class);

            UserDto.ChangePasswordRequest ok = new UserDto.ChangePasswordRequest(
                "StrongPw!23", "NewSecret!9");
            ResponseEntity<ApiResponse<Object>> changeRes =
                restTemplate.exchange("/api/v1/users/password", HttpMethod.PUT,
                    new HttpEntity<>(ok, authHeaders("alice123", "StrongPw!23")), VOID_RES);
            assertThat(changeRes.getStatusCode()).isEqualTo(HttpStatus.OK);

            ResponseEntity<ApiResponse<UserDto.UserResponse>> meRes =
                restTemplate.exchange("/api/v1/users/me", HttpMethod.GET,
                    new HttpEntity<>(authHeaders("alice123", "NewSecret!9")), USER_RES);
            assertThat(meRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        }
    }
}
