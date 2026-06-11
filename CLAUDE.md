# Project Guide for AI Agents

stay-platform — Spring Boot 3.4 / Java 21 멀티모듈 백엔드.

## 작업 원칙
- 변경 후 자동으로 `git commit`을 실행하지 않는다. 항상 사용자 명시 요청을 기다린다.
- 새 도메인은 example 패턴(`domain → application → infrastructure ← interfaces`)을 따른다. 명확한 이유가 있을 때만 벗어나고 그 이유를 PRD/트레이드오프 문서에 기록한다.
- 검증은 도메인 레이어 단일 출처. Bean Validation 어노테이션은 사용하지 않는다.

## 모듈 의존 규칙
- `apps/*` → `modules/*`, `supports/*` 의존 OK
- `modules/*`, `supports/*` 끼리 / 도메인을 모름
- 같은 레이어끼리 상호 참조 금지

## 빌드 환경
- JDK 21 필요. 시스템 Java가 다른 버전이면 `JAVA_HOME=/path/to/jdk21`를 명시 (Gradle 8.13은 Java 22+에서 동작하지 않음).
- 통합/E2E 테스트는 Docker 데몬이 실행 중이어야 한다 (Testcontainers MySQL).

## 테스트 컨벤션
- 단위: plain JUnit (Spring 미사용), `@ParameterizedTest` 적극 활용
- 통합: `@SpringBootTest` + `DatabaseCleanUp` (Testcontainers MySQL 자동 기동)
- E2E: `@SpringBootTest(RANDOM_PORT)` + `TestRestTemplate`
- Mock: 도메인 엔티티는 mock 금지. Facade/Resolver처럼 위임만 하는 컴포넌트에 한정.
- `@MockBean` 사용 안 함 (통합 테스트의 의미가 사라짐)

## 비밀번호
- 도메인은 `PasswordEncoder` 인터페이스에만 의존. 구현은 infrastructure(`BCryptPasswordEncoder`, `at.favre.lib:bcrypt`).
- 테스트는 `FakePasswordEncoder` (test 디렉토리, prefix `enc:`).

## 헤더 인증
- `X-Loopers-LoginId` / `X-Loopers-LoginPw` 두 헤더로 인증.
- 컨트롤러 파라미터에 `@LoginUser User user`를 붙이면 `LoginUserArgumentResolver`가 자동 주입.
- 미존재 ID와 PW 불일치는 동일하게 401 (가입 여부 누출 차단).

## 라운드 문서
- 라운드별 PRD / 트레이드오프 / 회고는 `docs/round{N}/{prd,tradeoff,learning-point}/` 에 작성.
- 파일명: `YYYY-MM-DD-<topic>-{design,plan,tradeoff,...}.md`

## 도메인 & 객체 설계 전략
- 도메인 객체(Entity, VO)는 자신의 데이터에 대한 비즈니스 규칙을 캡슐화한다 (Tell, Don't Ask — getter로 꺼내 서비스에서 판단하지 않는다).
- 같은 규칙이 여러 서비스에 나타나면 도메인 객체로 옮길 신호다.
- 상태 전이 규칙은 상태 enum이 직접 보유한다 (`ReservationStatus.canTransitionTo`).
- 일자 기반 재고/요금은 `(room_type_id, stay_date)` 단위 도메인 객체로 모델링한다 (`DailyRoomInventory`, `DailyRoomRate`).
- 애그리거트 간 참조는 객체 그래프가 아니라 **ID 약참조** (`propertyId`, `roomTypeId`). 조합은 Application Layer가 한다.
- 도메인 서비스는 무상태로, 동일 도메인 경계 내 객체의 협력만 다룬다. 시계가 필요한 규칙은 `LocalDate today`를 파라미터로 받는다 (테스트 가능성).
- 책임/결합도에 영향 주는 설계 결정(새 도메인 분리, 비정규화 등)은 구현 전 의도를 확인하고 트레이드오프 문서에 기록한다.

## 아키텍처 & 패키지 구성 전략
- 레이어드 아키텍처 + DIP: `interfaces → application → domain ← infrastructure`. 핵심 비즈니스 로직은 Entity/VO/Domain Service에 둔다.
- Application Layer(Facade)는 경량 orchestration 전담 — 도메인 객체를 조합하고 트랜잭션 경계를 정하되, 도메인 규칙을 직접 구현하지 않는다.
- Repository 인터페이스는 `domain/`, 구현체(JPA/QueryDSL)는 `infrastructure/`.
- 패키징: 4개 레이어 패키지 하위에 도메인별 패키징 (`/domain/reservation`, `/application/wishlist`, `/infrastructure/inventory`, `/interfaces/api/property`).
- API request/response DTO(`*Dto`)와 응용 레이어 DTO(`*Command`/`*Info`)는 분리한다. 도메인 엔티티를 컨트롤러 밖으로 노출하지 않는다.
- 단위 테스트는 Fake/Stub으로 외부 의존성을 분리한다 (Fake Repository는 test 디렉토리).

## API 컨벤션
- 대고객: `/api/v1/*` prefix, 인증 필요 시 `X-Loopers-LoginId/Pw`
- 어드민: `/api-admin/v1/*` prefix, `X-Loopers-Ldap` 헤더 (라운드2 이후)
- 응답 envelope: `ApiResponse<T>` (meta + data)
- 에러는 `CoreException(ErrorType, customMessage)` 를 던지면 `ApiControllerAdvice`가 변환
