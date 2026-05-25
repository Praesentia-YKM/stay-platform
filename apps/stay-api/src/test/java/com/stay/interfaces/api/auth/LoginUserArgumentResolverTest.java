package com.stay.interfaces.api.auth;

import com.stay.domain.user.FakePasswordEncoder;
import com.stay.domain.user.User;
import com.stay.domain.user.UserService;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

import java.lang.reflect.Method;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginUserArgumentResolverTest {

    @Mock UserService userService;
    LoginUserArgumentResolver resolver;
    MethodParameter parameter;

    @BeforeEach
    void setUp() throws Exception {
        resolver = new LoginUserArgumentResolver(userService);
        Method m = Sample.class.getDeclaredMethod("handler", User.class);
        parameter = new MethodParameter(m, 0);
    }

    @DisplayName("두 헤더가 모두 있고 인증에 성공하면 User를 반환한다.")
    @Test
    void returnsUser_whenHeadersValid() throws Exception {
        User user = new User("alice123", "홍길동", LocalDate.of(1990, 1, 15),
            "alice@example.com", "010-1234-5678", "StrongPw!23", new FakePasswordEncoder());
        when(userService.authenticate("alice123", "StrongPw!23")).thenReturn(user);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("X-Loopers-LoginId", "alice123");
        req.addHeader("X-Loopers-LoginPw", "StrongPw!23");

        Object result = resolver.resolveArgument(parameter, null, new ServletWebRequest(req), null);

        assertThat(result).isSameAs(user);
    }

    @DisplayName("헤더가 누락되면 UNAUTHORIZED.")
    @Test
    void throwsUnauthorized_whenHeaderMissing() {
        MockHttpServletRequest req = new MockHttpServletRequest();

        CoreException e = assertThrows(CoreException.class,
            () -> resolver.resolveArgument(parameter, null, new ServletWebRequest(req), null));
        assertThat(e.getErrorType()).isEqualTo(ErrorType.UNAUTHORIZED);
    }

    @DisplayName("supportsParameter는 @LoginUser가 붙은 User 타입만 true.")
    @Test
    void supportsParameter() {
        assertThat(resolver.supportsParameter(parameter)).isTrue();
    }

    static class Sample {
        void handler(@LoginUser User user) {}
    }
}
