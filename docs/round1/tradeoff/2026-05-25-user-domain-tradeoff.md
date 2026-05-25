# Round 1 — 회원 도메인 트레이드오프 회고

이 문서는 회원 도메인 구현에서 "어떤 단위로 클래스를 분리했고, 왜 그렇게 했으며, 테스트에 어떤 이점이 생겼는가" 를 정리한다. 각 항목은 **분리한 선택 / 이유 / 분리 안 했다면 테스트가 어떻게 어려웠을지** 3단으로 기술한다.

---

## 1. `PasswordPolicy` — `User` 메서드가 아닌 별도 정적 클래스로

### 선택
비밀번호 정책(길이, 문자셋, 생년월일 미포함)을 `User` 엔티티의 private 메서드가 아니라 `domain/user/PasswordPolicy.java` 라는 별도의 **정적 유틸 클래스**로 분리.

```java
public final class PasswordPolicy {
    public static void validate(String rawPw, LocalDate birthDate) { ... }
}
```

### 이유
- **재사용 지점이 두 개**다. 가입(`new User(...)`)과 비밀번호 변경(`user.changePassword(...)`) 모두 같은 규칙을 적용해야 한다.
- 비밀번호 규칙은 **다른 모든 필드 검증과 결이 다르다**. 이름·이메일·휴대폰은 단순 정규식 한 줄이지만 PW 정책은 길이 + 문자셋 + 생년월일 조합 다중 조건. 규칙 자체가 **테스트 행렬을 가질 만큼 복잡**하다.
- 정책은 **상태가 없는 순수 함수**다. 엔티티 컨텍스트(JPA, BaseEntity) 없이 동작한다.

### 테스트 이점
`PasswordPolicyTest`는 **15 케이스를 약 30ms 안에** 통과한다. JPA·Spring·encoder 어느 것도 끌어오지 않는다. 경계값 4 + 문자셋 3 + 생년월일 4 + 단독MMdd 2 + green 1, 모두 `@ParameterizedTest`로 한 줄에 한 케이스.

만약 정책을 `User` 안에 두었다면:
1. 모든 PW 정책 테스트가 `new User("loginId", "이름", LocalDate.of(...), "email@x.com", "010-...", pw, encoder)` 라는 **풀 생성자 호출**을 통과해야 한다.
2. 그러면 정책과 무관한 필드(이메일, 휴대폰)의 유효성도 우연히 통과시켜야 함 → 테스트 가독성 하락, 케이스마다 30+ 글자 보일러플레이트.
3. PW 변경 시점 정책 검증을 별도로 테스트하려면 또 user 생성 + change 호출의 흐름을 거쳐야 함 → 동일 규칙을 두 흐름에서 중복 검증.
4. 단위 테스트 시간이 늘어나서 TDD red→green 사이클의 리듬이 깨진다.

---

## 2. `PasswordEncoder` 인터페이스(domain) + BCrypt 구현(infrastructure) 분리

### 선택
도메인에 `PasswordEncoder` 인터페이스만 두고, `at.favre.lib:bcrypt`를 사용하는 구현체 `BCryptPasswordEncoder`는 `infrastructure/user/` 에 둔다.

```java
// domain/user/PasswordEncoder.java
public interface PasswordEncoder {
    String encode(String rawPassword);
    boolean matches(String rawPassword, String encodedPassword);
}

// infrastructure/user/BCryptPasswordEncoder.java
@Component
public class BCryptPasswordEncoder implements PasswordEncoder { ... }

// test/.../FakePasswordEncoder.java (prefix "enc:")
public class FakePasswordEncoder implements PasswordEncoder { ... }
```

### 이유
- **의존성 역전.** 도메인이 BCrypt 라이브러리 한 줄도 직접 import하지 않는다. 내일 Argon2로 갈아끼울 수 있다.
- **테스트 비용 격리.** BCrypt cost 10은 한 번 hash에 ~100ms. 10개 테스트면 1초. 100개면 10초. 이게 매 TDD 사이클마다 쌓이면 리듬이 죽는다.

### 테스트 이점
`UserTest`는 `FakePasswordEncoder`(prefix `enc:`)를 주입해서 10개 케이스를 **40ms** 에 끝낸다.
- `assertThat(user.getPasswordHash()).isEqualTo("enc:StrongPw!23")` — 결과가 deterministic하므로 정확 일치 비교 가능.
- BCrypt의 salt randomness 때문에 같은 입력의 hash도 매번 다른데, fake는 결정론적이므로 테스트가 단순해진다.

만약 도메인이 BCrypt에 직접 의존했다면:
1. `UserTest`가 매번 BCrypt cost를 그대로 감수 → 100ms × 10 = 1초/회.
2. 해시 결과 비교는 `encoder.matches(raw, hash)` 우회밖에 없음. 의도("PW가 해시되어 저장됐는가")와 검증("해시가 raw와 매칭되는가")이 한 단계 떨어짐.
3. 도메인 모듈에 spring-security 또는 외부 crypto 의존성 추가 → 도메인의 "비즈니스 규칙 단일" 원칙을 위반.

---

## 3. `LoginUser` ArgumentResolver를 `interfaces/api/auth/` 에 (user 도메인 밖)

### 선택
`@LoginUser` 어노테이션과 `LoginUserArgumentResolver`를 `interfaces/api/user/auth/`가 아닌 **`interfaces/api/auth/`** 에 배치.

### 이유
- 헤더 인증은 **횡단 관심사**다. Round 2 이후 Wishlist, Reservation, Coupon 컨트롤러도 모두 동일한 `@LoginUser User user` 주입을 쓴다.
- 만약 user 도메인 패키지 안에 두면, 다른 도메인 컨트롤러가 `import com.stay.interfaces.api.user.auth.LoginUser` 같이 **역방향 패키지 결합**이 생긴다. 컨트롤러 슬라이스 테스트 시 user 패키지를 통째로 스캔해야 하는 부작용도 있음.

### 테스트 이점
- `LoginUserArgumentResolverTest`가 user 도메인을 import하긴 하지만(반환 타입이 `User`이므로 어쩔 수 없음), **패키지 위치 자체는 도메인 중립**이라 다음 라운드 추가 컨트롤러 작성 시 그대로 재사용된다.
- `WebConfig`도 도메인 비종속 — `addArgumentResolvers(...)` 한 줄. 새 도메인 추가 시 손댈 게 없음.

만약 user 도메인 패키지 안에 두었다면:
1. Wishlist 컨트롤러 e2e 테스트가 user 패키지 변경에 영향받는다 (테스트 격리 약화).
2. 누군가 user 도메인을 통째로 다른 모듈로 분리하고 싶을 때, 인증 어노테이션이 따라가버려서 다른 도메인 코드가 깨진다.

---

## 4. `application/user/UserCommand` 추가 (transport DTO와 분리)

### 선택
Application 레이어에 입력 전용 DTO `UserCommand`를 별도로 둔다.

```java
public class UserCommand {
    public record Signup(String loginId, String name, LocalDate birthDate, ...) {}
    public record ChangePassword(Long userId, String currentPassword, String newPassword) {}
}
```

컨트롤러는 `UserDto.SignupRequest.toCommand()` 로 변환한 뒤 Facade에 넘긴다.

### 이유
- Example 도메인은 GET 한 개라 출력만(`ExampleInfo`) 있고 입력 Command가 불필요했음. User는 입력 필드가 많고(가입 6개, 변경 3개) **Facade/Service 시그니처가 transport에 묶이면 안 된다**.
- `UserController`가 사라져도, Kafka 컨슈머나 Batch 잡에서 `Signup` Command만 만들면 같은 Facade를 재사용할 수 있다.

### 테스트 이점
- `UserFacadeTest`가 **Jackson·HTTP 한 줄도 안 끌어오고** `UserFacade.signup(new UserCommand.Signup(...))` 를 직접 호출.
- `verify(userService).signup("alice123", "홍길동", ...)` 같은 행위 검증이 깔끔. 입력이 Command 단일 타입이라 Mock argument matcher 작성이 1줄.
- DTO 필드가 변해도 Facade 테스트는 영향 없음. Facade가 변해도 컨트롤러 테스트(E2E)는 영향 없음. **변경 비용이 레이어별로 격리**된다.

만약 `SignupRequest`를 직접 Facade에 넘겼다면:
1. Facade 테스트가 `UserDto.SignupRequest`를 import해야 함 → application이 interfaces를 알게 됨 → 의존 방향 위반.
2. 도메인 입력 형상을 바꾸려고 할 때 transport DTO부터 손대야 함.

---

## 5. 마스킹을 `UserInfo.from`에 (application 레이어, 도메인 비오염)

### 선택
이름·전화 마스킹은 `UserInfo` record의 `from(User)` 정적 팩토리 안 private 메서드로 처리.

```java
public static UserInfo from(User user) {
    return new UserInfo(user.getLoginId(), maskName(user.getName()), ..., maskPhone(user.getPhoneNumber()));
}
```

도메인 `User`는 원본 값을 그대로 들고 있고, 외부 노출되는 `UserInfo`만 마스킹된 형태.

### 이유
- 마스킹은 **표현(presentation) 관심사**다. 도메인이 자신을 "어떻게 보여줄지"를 알면 안 됨.
- 그렇다고 컨트롤러 DTO 변환 단에서 하면, application과 interfaces 양쪽에서 마스킹 정책을 알아야 함 → 정책이 두 곳에 산재.
- **application 레이어가 "외부에 노출되는 사용자 정보"의 단일 정의** 가 된다. 다른 진입점(예: 미래의 GraphQL 어댑터)도 `UserInfo`만 받으면 마스킹된 형태를 보장받음.

### 테스트 이점
- `UserInfoTest`는 2 케이스(일반/1글자 이름)로 마스킹을 검증. 도메인 의존성 없이 순수 데이터 변환 테스트.
- `UserFacadeTest`가 `signup` 후 받은 `UserInfo`의 마스킹을 한 줄로 검증 (`info.phoneNumber().equals("010-****-5678")`). 즉, **마스킹이 Facade의 부산물로 자동 검증**된다 — 별도 통합 테스트 불필요.

만약 도메인 메서드(`user.getMaskedName()`)로 두었다면:
1. 도메인에 "왜 마스킹 형태가 필요한지" 문맥이 새 들어가 응집도가 깨진다.
2. 도메인 테스트가 마스킹까지 다루게 되어 도메인 invariant 테스트가 비대해진다.

만약 컨트롤러 DTO(`UserResponse.from(User)`)에서 했다면:
1. 마스킹 규칙이 컨트롤러 레이어에 의존 → 같은 규칙을 다른 출구(예: WebSocket, EventEmitter)가 재발견해야 함.
2. `UserFacadeTest`가 마스킹을 확인할 방법이 없어짐 → E2E에서만 검증 가능 → 피드백 루프 1초 vs 100ms.

---

## 종합 — 분리의 가치

5개 분리 결정의 공통 패턴:

| 분리한 단위 | 분리 안 했을 때 가장 큰 비용 |
|---|---|
| `PasswordPolicy` | 행렬 테스트가 풀 엔티티 생성에 묶임 |
| `PasswordEncoder` 인터페이스 | 도메인 테스트가 BCrypt 비용을 매번 지불 |
| `LoginUserArgumentResolver` 위치 | 다른 도메인이 user 패키지에 결합 |
| `UserCommand` | application이 transport에 결합 |
| `UserInfo` 마스킹 | 표현 규칙이 도메인이나 컨트롤러로 새어나감 |

**모든 분리는 결국 "테스트 한 개의 의존성 표면적을 줄이는" 결정**이었다. TDD에서 의존성 표면이 작을수록 사이클이 빠르고, 한 변경의 폭발 반경이 좁아진다. 이게 레이어드 아키텍처가 단순한 폴더 구조가 아니라 **테스트 전략의 뼈대**라는 것을 라운드를 거치며 체득했다.
