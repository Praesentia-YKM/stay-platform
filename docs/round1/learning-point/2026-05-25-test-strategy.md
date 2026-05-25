# Round 1 — 테스트 전략 학습 회고

> 회원 도메인 TDD 라운드에서 **어떤 테스트 기법을 어디에 썼고, 왜 골랐고, 어떻게 쓰는가**. 안티패턴(의도적으로 피한 기법)도 함께 정리.

---

## 사용한 기법

### 1. 순수 JUnit (Spring 미사용)

**사용 위치**: `PasswordPolicyTest`, `UserTest`, `UserInfoTest`

**왜 골랐나 (TDD 관점)**
- Spring 컨텍스트 로딩이 없으니 첫 실행 < 1초, 이후 < 100ms.
- "도메인 규칙은 도메인이 자기 책임" 이라는 결정과 결을 같이함 — Spring 없이 검증된다는 사실 자체가 도메인 순수성의 증거.

**사용 예시**
```java
class UserTest {
    private static final PasswordEncoder ENCODER = new FakePasswordEncoder();

    @Test
    void createsUser_whenAllFieldsValid() {
        User user = new User("alice123", "홍길동", LocalDate.of(1990,1,15), ...);
        assertThat(user.getPasswordHash()).isEqualTo("enc:StrongPw!23");
    }
}
```

**안티패턴**
- 도메인 테스트에 `@SpringBootTest`나 `@DataJpaTest`를 갖다 붙이는 것. 도메인 단위 테스트가 1초 이상 걸리기 시작하면 TDD 사이클이 깨진다.

---

### 2. `@ParameterizedTest` + `@ValueSource`

**사용 위치**: `PasswordPolicyTest` 전반 (길이 경계, 문자셋, 생년월일 패턴)

**왜 골랐나 (TDD 관점)**
- 경계값 테스트(7/8/16/17)는 4 개의 별도 `@Test`로 쓰면 보일러플레이트가 폭발. 한 메서드 = 한 의도, 입력만 바뀐다.
- 새 케이스 추가가 `@ValueSource` 배열에 한 줄 추가. RED를 만들 때 입력만 바꾸면 됨.

**사용 예시**
```java
@ParameterizedTest
@ValueSource(strings = {"Abc12!@", "Abcdefgh12345!@#X"})  // 7, 17
void throwsBadRequest_whenLengthOutOfBounds(String pw) {
    CoreException e = assertThrows(CoreException.class,
        () -> PasswordPolicy.validate(pw, BIRTH));
    assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
}
```

**안티패턴**
- 입력이 다르지만 의도가 다른 케이스를 억지로 한 `@ParameterizedTest`로 묶기. 의도가 다르면 별도 메서드로 분리해야 DisplayName이 살아남는다.

---

### 3. Fake (`FakePasswordEncoder`)

**사용 위치**: `UserTest`, `UserInfoTest`, `UserFacadeTest`, `LoginUserArgumentResolverTest`

**왜 골랐나 (TDD 관점)**
- BCrypt cost 10 한 번 = ~100ms. 도메인 테스트 100개면 10초 → 사이클이 망가짐.
- BCrypt는 salt 때문에 같은 입력의 해시 결과가 매번 다르다 → 결과를 정확 비교할 수 없음. Fake는 deterministic하므로 `isEqualTo("enc:StrongPw!23")` 같은 직관적 비교가 가능.

**사용 예시**
```java
public class FakePasswordEncoder implements PasswordEncoder {
    private static final String PREFIX = "enc:";
    @Override public String encode(String raw) { return PREFIX + raw; }
    @Override public boolean matches(String raw, String encoded) {
        return encoded != null && encoded.equals(PREFIX + raw);
    }
}
```

**Mock과 Fake의 차이**
- Mock은 "이 호출이 이렇게 동작하라"고 매번 설정해줘야 함 (`when().thenReturn()`).
- Fake는 "단순화된 진짜 구현". 한 번 만들어두면 어디서나 그냥 쓴다. PasswordEncoder처럼 동작 일관성이 중요한 인터페이스에 적합.

**안티패턴**
- BCrypt 자체를 단위 테스트에서 쓰는 것 → 시간 낭비 + non-deterministic.
- PasswordEncoder를 Mockito mock으로 만들고 매 테스트마다 `when(encoder.encode(any())).thenReturn(...)` 반복 → Fake를 한 번 정의하는 게 훨씬 깔끔.

---

### 4. Mockito `@Mock` + `@InjectMocks`

**사용 위치**: `UserFacadeTest`, `LoginUserArgumentResolverTest`

**왜 골랐나 (TDD 관점)**
- Facade와 Resolver는 **위임(delegation)이 본질**인 컴포넌트. 호출이 어떤 인자로 어떤 메서드에 갔는지가 핵심.
- 도메인 서비스나 엔티티는 mock하지 않는다(원칙). 하지만 Facade가 의존하는 `UserService`는 행위 검증의 대상이지 비즈니스 규칙의 대상이 아님.

**사용 예시**
```java
@ExtendWith(MockitoExtension.class)
class UserFacadeTest {
    @Mock UserService userService;
    @InjectMocks UserFacade userFacade;

    @Test
    void changePasswordDelegates() {
        userFacade.changePassword(new UserCommand.ChangePassword(42L, "Old!23456", "New!234567"));
        verify(userService).changePassword(42L, "Old!23456", "New!234567");
    }
}
```

**안티패턴**
- 도메인 엔티티(`User`)를 mock하는 것. 도메인 규칙이 사라진 mock은 어떤 의미도 검증하지 않는다.
- `@Mock UserRepository`로 service 단위 테스트를 짜는 것. UserService는 도메인 규칙 + 영속 행위가 결합돼있어서 통합 테스트가 진실. Mock으로 짜면 "이 service가 repository에 save를 호출했다" 정도밖에 검증 못 함 → 가치 낮음.

---

### 5. Mockito `verify` (행위 검증)

**사용 위치**: `UserFacadeTest`

**왜 골랐나 (TDD 관점)**
- "이 메서드를 호출했다" 자체가 결과인 경우 (예: `changePassword`는 void 반환). 상태 검증이 불가능하니 행위로.
- `signupDelegatesAndReturnsMaskedInfo` 처럼 **상태(`UserInfo` 반환) + 행위(`userService.signup` 호출)** 둘 다 검증하는 케이스에서 두 측면을 분리해서 본다.

**사용 예시**
```java
verify(userService).signup("alice123", "홍길동",
    LocalDate.of(1990, 1, 15), "alice@example.com",
    "010-1234-5678", "StrongPw!23");
```

**안티패턴**
- 모든 메서드 호출에 `verify`를 박는 "interaction overspecification" — 리팩토링 한 번에 테스트 5개가 깨진다.
- 도메인 메서드 호출 verify (도메인 호출은 결과로 검증, 호출 자체는 구현 세부).

---

### 6. `@SpringBootTest` 통합 + `DatabaseCleanUp`

**사용 위치**: `UserServiceIntegrationTest`

**왜 골랐나 (TDD 관점)**
- 중복 ID 검증은 `UNIQUE` 제약 + repository + service 모두 진짜로 도는지 봐야 의미. Mock으로 흉내내면 false-positive.
- `signup → DB 영속 → re-find → 해시값 확인` 같은 round-trip은 in-memory 객체로는 시뮬레이션 못 함.

**사용 예시**
```java
@SpringBootTest
class UserServiceIntegrationTest {
    @Autowired UserService userService;
    @Autowired DatabaseCleanUp cleanUp;
    @AfterEach void tearDown() { cleanUp.truncateAllTables(); }

    @Test
    void throwsConflict_whenLoginIdExists() {
        signup("alice123");
        assertThrows(CoreException.class, () -> signup("alice123"));
    }
}
```

**안티패턴**
- `@DataJpaTest` (slice 테스트) — UserService 의존 빈을 직접 조립해야 함 → 통합 테스트 의도와 어긋남. 도메인 서비스 입장에서는 풀 컨텍스트가 더 적합.
- `@AfterEach` 없이 테스트 격리 깨뜨리기 — 테스트 실행 순서에 따라 결과가 달라짐. DatabaseCleanUp은 모든 통합 테스트의 필수.

---

### 7. Testcontainers MySQL

**사용 위치**: 통합/E2E 테스트의 DB 백엔드 (자동, `modules/jpa` testFixtures 제공)

**왜 골랐나 (TDD 관점)**
- 운영 DB와 dialect 일치. H2가 통과해도 실제 MySQL에서 깨지는 경우(`UNIQUE` 인덱스, FK constraint, 예약어) 차단.
- 통합 테스트가 "운영과 동등한 환경에서 통과했다" 는 신뢰를 준다.

**사용법** (이미 `modules/jpa/src/testFixtures` 에 구성됨)
- 테스트 시작 시 자동으로 MySQL 컨테이너 기동, 종료 시 자동 정리.
- `spring.profiles.active=test` 가 자동 적용 (`build.gradle.kts`).

**안티패턴**
- H2 in-memory DB로 통합 테스트 → 빠르지만 신뢰 낮음. 정렬 동작, 시퀀스, JSON 컬럼 등에서 silent 불일치 발생.

---

### 8. `TestRestTemplate` E2E

**사용 위치**: `UserApiE2ETest`

**왜 골랐나 (TDD 관점)**
- 헤더 인증(`X-Loopers-LoginId/Pw`)은 ArgumentResolver를 거쳐야 의미. MockMvc + standaloneSetup으로 짜면 ArgumentResolver 등록을 또 흉내내야 함.
- 직렬화/역직렬화, ApiControllerAdvice, CORS 등 풀 스택을 한 번에 검증.

**사용 예시**
```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UserApiE2ETest {
    @Autowired TestRestTemplate restTemplate;

    @Test
    void canGetMeWithNewPassword() {
        restTemplate.postForEntity("/api/v1/users", validSignup(), ApiResponse.class);
        // changePassword → 새 PW로 /me 호출 → 200
    }
}
```

**안티패턴**
- E2E 케이스를 너무 많이 만드는 것. E2E는 한 케이스당 컨텍스트 로딩 + 네트워크 비용. **골든 패스 + 핵심 실패 분기**만. 세부 분기는 단위·통합에서.

---

## 의도적으로 피한 기법

### `@MockBean` — 사용 안 함

**왜 피했나**
- `@SpringBootTest`로 통합 테스트를 짜는 의도는 "실제 빈 그래프가 동작하는가" 확인. 그런데 그 안에서 빈 하나를 mock으로 갈아치우면 **통합 테스트가 사실상 단위 테스트로 격하**된다.
- 통합 테스트가 통과한다는 신뢰가 줄어듦 → CI 그린 = 안전 함수가 아니게 됨.

**언제는 OK** — 정말 외부 시스템(PG, SMS) 호출이 들어가서 테스트 환경에서 호출하면 안 될 때. 회원 도메인 round1에는 그런 외부 의존이 없으므로 `@MockBean` 0회.

---

### `@Spy` — 사용 안 함

**왜 피했나**
- Spy는 "실제 객체의 메서드 일부만 stub" 하는 도구. 이걸 필요로 한다는 것은 **대상 객체의 책임이 너무 많아 부분만 stub해야 한다**는 설계 신호.
- 잘 분리된 도메인/Facade에서는 Spy가 필요한 상황 자체가 거의 안 나옴. 필요하다면 분리부터 다시 본다.

---

### H2 in-memory DB — 사용 안 함

**왜 피했나** — Testcontainers 항목 참조. MySQL dialect 차이로 인한 silent 통과는 가장 비싼 종류의 false-positive.

---

## 회고 — 이번 라운드의 TDD 사이클

### 가장 부드러웠던 곳
**`PasswordPolicy` 테스트.** 정책 분리 + Fake encoder + ParameterizedTest 3가지 결정이 맞아떨어져 RED → GREEN 사이클이 한 케이스당 10초 이하. 새 규칙(예: 생년월일 yyyy 패턴 추가)을 떠올렸을 때 테스트 한 줄, 구현 한 줄로 끝났다. **테스트가 가벼우면 명세를 더 풍부하게 쓰게 된다.**

### 가장 막혔던 곳
**환경 설정 — Java 21 vs 시스템 Java 25.** Gradle 8.13이 Java 25 미지원이라 첫 빌드부터 `IllegalArgumentException: 25.0.1` 한 줄 에러로 막혔다. 스택트레이스 보고 Java version mismatch임을 파악 → `JAVA_HOME` 명시. CLAUDE.md에 이 함정을 기록해 다음 라운드에서 재발 방지.

또 하나 — **Docker 의존 테스트 실행이 첫 회 dispatch 시점에 못 돌아서** 통합/E2E 테스트는 코드만 작성하고 그린 확인은 나중에. 환경 준비를 implementation 전에 점검해야 한다는 교훈.

### 다음에 다르게 해볼 것
1. **세션 시작 시 환경 사전 점검을 명시적 Task 0으로 두기** — JDK 버전, Docker, Gradle 데몬 캐시 워밍업. 학습 라운드라도 환경이 무너지면 학습 시간이 갈린다.
2. **Fake를 더 일찍 만들기** — Task 3에서 만들 때 "이게 진짜 도움 될까?" 의문이 잠깐 들었는데, Task 4 (User) 들어가자마자 가치를 체감. **인터페이스를 만들면 Fake도 같이** 라는 규칙을 다음 라운드에 적용.
3. **E2E를 처음부터 한 번에 다 쓰지 말기** — Task 13에서 8 케이스를 한 번에 작성했는데, 실제 RED→GREEN으로 한 케이스씩 진행했다면 컨트롤러 시그니처를 더 일찍 검증할 수 있었을 것. 다음 라운드부터 E2E도 케이스별 sub-Task로 분해.
