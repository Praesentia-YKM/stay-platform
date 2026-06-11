# Round 3 요구사항 — DDD와 아키텍처 (숙박 커머스)

> 기간: 3~4주차 (2026-05-29 ~ 2026-06-11)
> 브랜치: `round3` (base: `main`)

---

## 1. 학습 목표

> 객체 간 협력을 설계하고, 의도를 코드로 드러낸다.

- 도메인 모델링을 통해 현실 세계의 개념을 코드로 표현한다.
- DDD의 키워드들(Entity, VO, Aggregate 등)을 공부하고 이들을 구분하며 각각의 책임을 이해한다.
- 객체 간 협력을 유스케이스 기반으로 설계한다.
- 아키텍처를 설계하고 DIP를 적용해 테스트 가능한 구조로 만든다.
- 이 모든 것은 단위 테스트 기반으로 구현을 진행한다.

---

## 2. Implementation Quest

도메인 모델링을 통해 **Property, RoomType, DailyRoomInventory, DailyRoomRate, Wishlist, Reservation** 기능의 핵심 개념을 **Entity, Value Object, Domain Service** 등 적합한 코드로 작성한다.

- 레이어드 아키텍처 + DIP를 적용해 유연하고 테스트 가능한 구조로 구성한다.
- **Application Layer를 경량 수준**으로 구성하여, 도메인 객체를 조합하는 흐름을 실제 구현한다.
- **단위 테스트를 작성**하여 도메인 로직의 정합성과 규칙을 검증한다.

---

## 3. CLAUDE.md 규칙 확장 (별도 작업)

> 아래 섹션을 프로젝트 `CLAUDE.md`에 추가한다. (본 요구사항 문서와 별개의 실행 항목)

- **객체지향 / 도메인 모델링 규칙** 섹션 추가
- **아키텍처 전략 / 패키지 구성 방향** 섹션 추가

작성 예시:

```markdown
## 도메인 & 객체 설계 전략
- 도메인 객체는 비즈니스 규칙을 캡슐화해야 합니다.
- 애플리케이션 서비스는 서로 다른 도메인을 조립해, 도메인 로직을 조정하여 기능을 제공해야 합니다.
- 규칙이 여러 서비스에 나타나면 도메인 객체에 속할 가능성이 높습니다.
- 일자 기반 재고 / 요금은 (room_type_id, date) 단위 도메인 객체로 모델링합니다.
- 각 기능에 대한 책임과 결합도에 대해 개발자의 의도를 확인하고 개발을 진행합니다.

## 아키텍처, 패키지 구성 전략
- 본 프로젝트는 레이어드 아키텍처를 따르며, DIP (의존성 역전 원칙) 을 준수합니다.
- API request, response DTO와 응용 레이어의 DTO는 분리해 작성하도록 합니다.
- 패키징 전략은 4개 레이어 패키지를 두고, 하위에 도메인 별로 패키징하는 형태로 작성합니다.
  - 예시
    > /interfaces/api (presentation 레이어 - API)
      /application/.. (application 레이어 - 도메인 레이어를 조합해 사용 가능한 기능을 제공)
      /domain/.. (domain 레이어 - 도메인 객체 및 엔티티, Repository 인터페이스가 위치)
      /infrastructure/.. (infrastructure 레이어 - JPA, Redis 등을 활용해 Repository 구현체를 제공)
```

---

## 4. 구현 과제

- 숙소, 객실 타입, 일자별 재고/요금, 찜, 예약 기능의 **도메인 모델 및 도메인 서비스**를 구현한다.
- 도메인 간 협력 흐름을 설계하고, 필요한 로직을 **도메인 서비스**로 분리한다.
- Application Layer에서 도메인 객체를 조합하는 흐름을 구현한다.
  - 예: `PropertyFacade.getPropertyDetail(propertyId, period, guests)` → `Property + RoomType + DailyRoomInventory + DailyRoomRate` 조합
- Repository Interface와 구현체는 분리하고, 테스트 가능성을 고려한 구조를 설계한다.
- 모든 핵심 도메인 로직에 대해 단위 테스트를 작성하고, 예외/경계 케이스도 포함한다.

---

## 5. Checklist

### 🏨 Property / RoomType 도메인
- [ ] 숙소 정보 객체는 위치, 편의시설, 찜 수를 포함한다.
- [ ] 숙소 검색의 정렬 조건(`recommended`, `price_asc`, `rating_desc`, `wishes_desc`)을 고려한 조회 기능을 설계했다.
- [ ] 객실 타입은 기준 인원/최대 인원을 가지며, 요청 인원이 초과되면 예약 실패를 보장한다.

### 📅 DailyRoomInventory / DailyRoomRate 도메인
- [ ] 재고와 요금은 `(room_type_id, date)` 단위로 모델링되었다.
- [ ] 재고 차감 시 잔여 수량 음수 방지가 도메인 레벨에서 처리된다.
- [ ] 체크인 ~ 체크아웃 사이의 일자별 재고 차감/복원, 요금 합산 흐름이 명확히 정의되어 있다.

### 👍 Wishlist 도메인
- [ ] 찜은 유저와 숙소 간의 관계로 별도 도메인으로 분리했다.
- [ ] 숙소의 찜 수는 검색/상세 조회에서 함께 제공된다.
- [ ] 단위 테스트에서 찜 등록/취소 흐름을 검증했다.

### 🛒 Reservation 도메인
- [ ] 예약은 객실 타입 + 체크인/체크아웃 + 인원수를 명시한다.
- [ ] 예약 시 일자별 재고 차감을 수행한다.
- [ ] 재고 부족, 인원 초과 등 예외 흐름을 고려해 설계되었다.
- [ ] 예약 상태 머신(`PENDING / CONFIRMED / CHECKED_IN / CHECKED_OUT / CANCELLED`)이 정의되었다.
- [ ] 단위 테스트에서 정상 예약 / 예외 예약 흐름을 모두 검증했다.

### 🧩 도메인 서비스
- [ ] 도메인 내부 규칙은 Domain Service에 위치시켰다.
- [ ] 숙소 상세 조회 시 Property + RoomType + Inventory + Rate 정보 조합은 Application Layer에서 처리했다.
- [ ] 복합 유스케이스는 Application Layer에 존재하고, 도메인 로직은 위임되었다.
- [ ] 도메인 서비스는 상태 없이, 동일한 도메인 경계 내의 도메인 객체의 협력 중심으로 설계되었다.

### 🧱 소프트웨어 아키텍처 & 설계
- [ ] 전체 프로젝트의 구성은 아래 아키텍처를 기반으로 구성되었다: `Application → Domain ← Infrastructure`
- [ ] Application Layer는 도메인 객체를 조합해 흐름을 orchestration 했다.
- [ ] 핵심 비즈니스 로직은 Entity, VO, Domain Service에 위치한다.
- [ ] Repository Interface는 Domain Layer에 정의되고, 구현체는 Infra에 위치한다.
- [ ] 패키지는 계층 + 도메인 기준으로 구성되었다 (`/domain/reservation`, `/application/wishlist` 등).
- [ ] 테스트는 외부 의존성을 분리하고, Fake/Stub 등을 사용해 단위 테스트가 가능하게 구성되었다.
