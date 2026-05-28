# PRD — Round 1: 회원 도메인 설계

- **작성일**: 2026-05-25
- **브랜치**: `round1`
- **범위**: 회원가입 / 내 정보 조회 / 비밀번호 변경 (3개 API)
- **학습 목표**: 레이어드 아키텍처 위에서 TDD(단위·통합·E2E) 사이클을 한 도메인에 대해 끝까지 돌려본다. 구현은 최소, 문서(트레이드오프·회고)는 풍부하게.

---

## 1. 기능 요구사항

| METHOD | URI | 인증 | 설명 |
|---|---|---|---|
| `POST` | `/api/v1/users` | X | 회원가입 |
| `GET`  | `/api/v1/users/me` | O | 내 정보 조회 |
| `PUT`  | `/api/v1/users/password` | O | 비밀번호 변경 |

인증이 필요한 요청은 다음 헤더로 식별:
- `X-Loopers-LoginId`
- `X-Loopers-LoginPw`

---

## 2. 도메인 규칙

### 2.1 User 필드

| 필드 | 형식 | 기타 |
|---|---|---|
| `loginId` | 영문 + 숫자만, 1자 이상 | unique, 인덱스 |
| `name` | 비어있지 않음 | 응답 시 마지막 글자 마스킹 |
| `birthDate` | `LocalDate`, 과거 | PW 검증에도 사용 |
| `email` | RFC 5322 일반 패턴 | |
| `phoneNumber` | `010-XXXX-XXXX` 고정 | 응답 시 가운데 4자리 마스킹 |
| `passwordHash` | BCrypt 결과 | 원문 저장 금지 |

### 2.2 비밀번호 정책 (`PasswordPolicy`)

- 길이 8 ~ 16자
- 허용 문자집합: `[A-Za-z0-9!@#$%^&*()_\-+=\[\]{};:'",.<>/?\\|\`~]` — 한글/공백/이모지 1자라도 있으면 거절
- 생년월일 포함 금지 — 다음 4개 substring 패턴 모두 검사 (`yyyyMMdd`, `yyMMdd`, `MMdd`, `yyyy`). 단독 `MM`/`dd`는 오탐 회피 위해 허용.
- 변경 시 추가 규칙: 새 PW가 현재 PW와 동일하면 안 됨.

### 2.3 마스킹

- **이름**: 마지막 글자를 `*`로. 1글자면 `*`. 예: `홍길동` → `홍길*`
- **휴대폰**: 가운데 4자리를 `****`로. 예: `010-1234-5678` → `010-****-5678`
- 마스킹 문자는 `*` 통일

---

## 3. 아키텍처

### 3.1 패키지 구조

```
apps/stay-api/src/main/java/com/stay/
├── domain/user/
│   ├── User.java                  # 엔티티, 모든 invariant 강제
│   ├── UserRepository.java        # 인터페이스
│   ├── UserService.java           # 가입(중복), 인증, PW 변경
│   ├── PasswordPolicy.java        # 정적 검증 (★ 분리)
│   └── PasswordEncoder.java       # 인터페이스만
├── application/user/
│   ├── UserFacade.java
│   ├── UserCommand.java           # Signup / ChangePassword (records)
│   └── UserInfo.java              # 마스킹 적용한 응답 DTO
├── infrastructure/user/
│   ├── UserJpaRepository.java
│   ├── UserRepositoryImpl.java
│   └── BCryptPasswordEncoder.java # PasswordEncoder 구현
├── interfaces/api/
│   ├── auth/
│   │   ├── LoginUser.java                  # @Target(PARAMETER)
│   │   └── LoginUserArgumentResolver.java
│   └── user/
│       ├── UserController.java
│       ├── UserApiSpec.java
│       └── UserDto.java
└── config/
    └── WebConfig.java             # ArgumentResolver 등록
```

### 3.2 example 패턴에서 의도적으로 벗어난 결정

| 결정 | 이유 |
|---|---|
| `PasswordPolicy`를 `User` 메서드가 아닌 별도 클래스로 | 가입과 PW 변경에서 재사용. 순수 단위 테스트가 millisecond 단위로 행렬 케이스 다수 실행 가능 |
| `LoginUser` 어노테이션과 ArgumentResolver를 `interfaces/api/user/auth/`가 아닌 `interfaces/api/auth/`로 | 횡단 관심사. 라운드2 이후 Wishlist, Reservation 등 다른 도메인 컨트롤러가 user 패키지 의존 없이 사용 |
| `application/user/UserCommand` 추가 | Facade/Service 시그니처를 transport DTO에서 분리. 도메인 변경이 컨트롤러에 새지 않음 |
| `PasswordEncoder`를 도메인 인터페이스, BCrypt 구현은 infrastructure | 도메인이 spring-security 의존성을 가지지 않음. 단위 테스트에서 fake encoder로 BCrypt 비용 회피 |
| 컨트롤러/스펙/DTO 클래스명에서 `V1` 제거 | URL prefix `/api/v1/users`에 이미 버전 존재. 버전 분기는 추후 패키지 단위로(`interfaces/api/v2/user/`) |

호출 방향은 example과 동일: `interfaces → application → domain ← infrastructure` (의존성 역전).

---

## 4. 헤더 인증 흐름

```
[Request]
   X-Loopers-LoginId: alice123
   X-Loopers-LoginPw: P@ssw0rd!
        │
        ▼
[LoginUserArgumentResolver.resolveArgument]
  1. 두 헤더 추출, 하나라도 없으면 UNAUTHORIZED
  2. userService.authenticate(loginId, rawPw)
  3. 반환된 User를 컨트롤러 파라미터로 주입
        │
        ▼
[UserController.getMe(@LoginUser User user)]
        │
        ▼
[UserFacade.getMe(user.id)] → UserInfo (masked)
```

`UserService.authenticate`:
- 미존재 loginId와 PW 불일치를 **동일하게 UNAUTHORIZED**로 응답 (가입 여부 정보 누출 차단)
- 성공 시 `User` 반환

가입 API(`POST /users`)는 `@LoginUser`를 컨트롤러 파라미터에 붙이지 않음 → resolver 우회.

---

## 5. 에러 타입

기존 `ErrorType` enum에 다음 추가:

```java
UNAUTHORIZED(HttpStatus.UNAUTHORIZED, ..., "인증에 실패했습니다.")
```

매핑:

| 상황 | ErrorType | HTTP |
|---|---|---|
| 형식 위반 (이메일/전화/PW 정책) | `BAD_REQUEST` | 400 |
| 중복 `loginId` | `CONFLICT` | 409 |
| 헤더 누락, ID 미존재, PW 불일치, changePassword의 현재 PW 틀림 | `UNAUTHORIZED` | 401 |
| changePassword에서 새 PW = 현재 PW | `BAD_REQUEST` | 400 |

---

## 6. 테스트 전략

총 25 케이스. 분포:

| 레이어 | 기법 | 수 |
|---|---|---|
| 도메인 단위 (Policy, User) | plain JUnit, FakePasswordEncoder | 9 |
| Facade / Resolver 단위 | Mockito `@Mock`, `verify` | 4 |
| Service 통합 | `@SpringBootTest` + Testcontainers + DatabaseCleanUp | 4 |
| E2E | `TestRestTemplate` + RANDOM_PORT | 8 |

상세 매트릭스는 다음 절.

### 6.1 테스트 케이스 매트릭스

**PasswordPolicy** (순수 단위)
1. 길이 7/8/16/17 경계
2. 한글/공백/이모지 포함 → 거절
3. 생년월일 4 패턴(yyyyMMdd, yyMMdd, MMdd, yyyy) 포함 → 거절
4. 단독 MM/dd 허용 (`P@01word`)
5. 정상 케이스

**User 엔티티** (순수 단위, FakePasswordEncoder 주입)
6. 필수 필드 누락 (이름/이메일/생년월일/전화/loginId) → 거절
7. 형식 위반 (이메일/전화/loginId 영숫자 외) → 거절
8. 생성 시 PW가 해시 형태로 저장됨 (raw 비저장)
9. `changePassword` 새 PW == 현재 PW → 거절

**UserService** (`@SpringBootTest` 통합)
10. signup 성공 → DB 영속 + 해시 저장
11. signup 중복 loginId → `CONFLICT`
12. authenticate 미존재 ID와 틀린 PW 모두 동일하게 `UNAUTHORIZED`
13. changePassword 성공 후 새 PW로 재인증 가능

**UserFacade** (단위, Mockito)
14. `getMe`가 마스킹된 `UserInfo` 반환
15. `signup` 호출 시 service에 Command 위임 (`verify`)

**LoginUserArgumentResolver** (단위, Mockito + `MockHttpServletRequest`)
16. 헤더 누락 → `UNAUTHORIZED`
17. 헤더 OK + 인증 성공 → `User` 반환

**E2E** (`TestRestTemplate`)
18. `POST /users` 200 + 마스킹된 응답
19. `POST /users` 중복 loginId → 409
20. `POST /users` PW 정책 위반 → 400
21. `GET /me` 헤더 없이 → 401
22. `GET /me` 정상 → 200, `010-****-5678`, 이름 마지막 `*`
23. `PUT /users/password` 현재 PW 틀림 → 401
24. `PUT /users/password` 새 PW = 현재 PW → 400
25. `PUT /users/password` 성공 후 새 PW로 `GET /me` 200

### 6.2 사용 기법 / 회피 기법 (구현 후 `learning-point/`에 상세 기록)

사용 예정:
- 순수 JUnit (Spring 미사용) — 도메인 단위
- `@ParameterizedTest` — 경계/패턴 케이스
- `Fake` 객체 (`FakePasswordEncoder`) — BCrypt 비용 회피
- Mockito `@Mock` + `verify` — Facade·Resolver 위임 검증
- `@SpringBootTest` + Testcontainers — 실제 MySQL 무결성 제약
- `TestRestTemplate` — E2E

의도적으로 회피:
- `@MockBean` — 통합 테스트의 가치를 깎음
- `@Spy` — 거의 필요 없음. 부분 mock은 설계 신호로 봄
- H2 in-memory DB — Testcontainers MySQL과 dialect/제약 차이로 false-positive 위험

각 기법의 **왜·언제·어떻게**는 구현 후 `docs/round1/learning-point/`에 코드 인용과 함께 정리.

---

## 7. 범위 밖

- 인증/인가 보안 모델 (JWT/세션 등) — 헤더 단순 위임으로 충분
- 회원 탈퇴 / 이메일 변경 / 휴대폰 변경
- 동시성 (중복 가입 동시 시도)은 DB unique index 제약에만 의존, 별도 락 미적용
- 회원 도메인 이외 (숙소/예약/찜은 round1 범위 외)

---

## 8. 결정 로그

| 결정 | 비고 |
|---|---|
| 클래스명 `V1` prefix 제거 | URL prefix에 버전 존재. 추후 패키지 분기 |
| PW 정책 단독 MM/dd 허용 | 오탐 폭증 회피 |
| 미존재 ID와 PW 불일치를 동일 응답 | 가입 여부 누출 차단 |
| 마스킹 위치 = `UserInfo.from` (application) | 도메인 순수성 + DTO에 transport 디테일 미혼합 |
| 마스킹 별도 클래스 미분리 | 이름/전화 2 케이스 한정, 재사용 없음 |
