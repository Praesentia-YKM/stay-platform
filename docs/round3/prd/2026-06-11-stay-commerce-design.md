# Round 3 구현 설계 — 숙박 커머스

> 작성: 2026-06-11 / PRD: [2026-06-11-stay-commerce-prd.md](2026-06-11-stay-commerce-prd.md)
> 클래스·시퀀스·ERD의 상위 설계는 round2 [docs/design](../../design/) 4종을 따른다. 본 문서는 **코드 레벨 결정**만 기록한다.

---

## 1. 패키지 구조 (계층 + 도메인)

```
com.stay
├── domain
│   ├── shared        Money, DateRange                  ← 도메인 공용 VO
│   ├── property      Property, Location, Amenity, PropertyType, PropertyStatus,
│   │                 PropertySortType, PropertyRepository, PropertyService
│   ├── roomtype      RoomType, RoomTypeRepository, RoomTypeService
│   ├── inventory     DailyRoomInventory, DailyRoomInventoryRepository, InventoryService
│   ├── rate          DailyRoomRate, DailyRoomRateRepository, RateService, StayPriceCalculator
│   ├── wishlist      Wishlist, WishlistRepository, WishlistService
│   └── reservation   Reservation, ReservationStatus, ReservationRepository, ReservationService
├── application
│   ├── property      PropertyFacade, PropertyInfo
│   ├── wishlist      WishlistFacade, WishlistInfo
│   └── reservation   ReservationFacade, ReservationCommand, ReservationInfo
├── infrastructure
│   ├── property | roomtype | inventory | rate | wishlist | reservation
│   │                 *JpaRepository + *RepositoryImpl (QueryDSL 검색, 비관적 락)
└── interfaces.api
    ├── property | wishlist | reservation
    │                 *V1Controller + *V1ApiSpec + *V1Dto
```

의존 방향: `interfaces → application → domain ← infrastructure`. Repository 인터페이스는 domain, 구현체는 infrastructure (기존 example/user 패턴 동일).

## 2. Value Object

| VO | 형태 | 불변식 | 비고 |
|---|---|---|---|
| `Money` | `@Embeddable record(long amount)` | `amount >= 0` | `plus()`, `ZERO`. 사용처에서 `@AttributeOverride`로 컬럼명 지정 |
| `DateRange` | `@Embeddable record(LocalDate checkIn, checkOut)` | `checkIn < checkOut` (반열림 BR-1) | `nights()`, `stayDates()`. **과거 날짜 검증은 포함하지 않음** — 영속 재수화 시 과거 예약이 정상 존재하므로, 과거 검증은 `Reservation.create(…, today)` 생성 시점 규칙으로 분리 |
| `Location` | `@Embeddable record(region, address)` | 둘 다 비공백 | Property 전용 |

## 3. 엔티티 책임 (Tell, Don't Ask)

| 엔티티 | 핵심 메서드 | 도메인 규칙 |
|---|---|---|
| `Property` | `increaseWishCount()` / `decreaseWishCount()` / `updateRating()` / `isOpen()` | 찜 수 음수 금지(BR-7), rating 0~5 |
| `RoomType` | `validateOccupancy(guests)` | `1 <= guests <= maxCapacity` 위반 시 BAD_REQUEST (AC-3.2) |
| `DailyRoomInventory` | `deduct()` / `restore()` / `isAvailable()` | 잔여 음수 금지(BR-2), 복원 시 `totalCount` 초과 금지 |
| `DailyRoomRate` | (값 보유) | `(roomTypeId, stayDate)` 단위, 가격 ≥ 0 |
| `Wishlist` | (관계 보유) | `(memberId, propertyId)` UNIQUE (BR-5) |
| `Reservation` | `create(...)` 정적 팩토리, `confirm()` / `cancel()` / `checkIn()` / `checkOut()` / `stayDates()` | 과거 체크인 금지, 상태 전이는 `ReservationStatus`에 위임 |
| `ReservationStatus` | `canTransitionTo(target)` / `isCancellable()` | 상태머신 전이표 단일 출처 |

## 4. 도메인 서비스

| 서비스 | 상태 | 책임 |
|---|---|---|
| `StayPriceCalculator` | **무상태** (의존성 0) | `calculateTotal(period, rates)` — 모든 숙박일의 요금 존재 검증(BR-6) + `Money` 합산(BR-4). 동일 도메인 경계(rate) 내 객체 협력만 다룬다 |
| `InventoryService` | 무상태 (repo 주입) | `deductForStay`: 기간 행을 **조회 → 커버리지 검증 → 전 일자 가용성 선검증 → 일괄 차감**. 선검증 후 차감이므로 부분 차감이 발생하지 않는다 (BR-3). `restoreForStay`, `isAvailable` |
| `WishlistService` | 무상태 (repo 주입) | `add`/`remove`는 **boolean(실제 변경 여부)** 반환 → Facade가 찜 수 증감 여부를 결정 (멱등 AC-2.1) |
| `ReservationService` | 무상태 (repo 주입) | `createPending`, 소유자 검증(`memberId` 불일치 시 NOT_FOUND — 존재 누출 차단), 상태 전이 위임 |
| `PropertyService` / `RoomTypeService` / `RateService` | 무상태 (repo 주입) | 조회 + NOT_FOUND 변환, 찜 수 증감 진입점 |

## 5. 유스케이스 orchestration (Application Layer)

### 예약 생성 — `ReservationFacade.reserve(command)` `@Transactional`
```
1. period = DateRange(checkIn, checkOut)            ← VO 불변식 검증
2. roomType = roomTypeService.getRoomType(id)
3. roomType.validateOccupancy(numGuests)            ← 인원 초과 즉시 실패 (재고 건드리기 전)
4. rates = rateService.getRatesForStay(...)
5. total = stayPriceCalculator.calculateTotal(...)  ← 요금 누락 시 실패 (BR-6)
6. inventoryService.deductForStay(...)              ← 선검증 + 일괄 차감 (BR-2/3)
7. reservationService.createPending(...)            ← PENDING + 재고 선점 완료
```
실패는 어느 단계든 전체 롤백(단일 트랜잭션) — 부분 예약 없음.

### 예약 취소 — `ReservationFacade.cancel(memberId, reservationId)` `@Transactional`
```
1. reservation = reservationService.cancel(...)     ← 소유자 + isCancellable 검증, CANCELLED 전이
2. inventoryService.restoreForStay(reservation.roomTypeId, reservation.period)
```

### 숙소 상세 — `PropertyFacade.getPropertyDetail(propertyId, period, guests)`
```
Property + RoomType 목록 + (객실타입별) 재고 가용성 + 일자별 요금/총액 조합
→ 인원 초과/매진/요금 누락 객실타입은 available=false로 내려준다
```

## 6. 더블부킹 방어 (NFR-1) — 본 라운드 범위

본 라운드는 **순수 DDD 관점의 방어선까지만** 구현한다. 동시 요청 경쟁을 막는 잠금/원자적 UPDATE는 다음 라운드(동시성 제어) 주제로 이연.

- 도메인 불변식: `DailyRoomInventory.deduct()`의 음수 가드 (BR-2) — 단일 요청 흐름에서의 초과 판매 차단.
- 스키마 제약: `UNIQUE(room_type_id, stay_date)` — 재고 행 분열 차단 (ERD §2).
- (다음 라운드) 동시 요청 경쟁: 비관적 락 또는 조건부 UPDATE — `InventoryService.deductForStay`의 조회 지점이 교체 포인트.

## 7. 테스트 전략

| 대상 | 방식 | 핵심 케이스 |
|---|---|---|
| VO (`Money`/`DateRange`) | plain JUnit | 음수 금액, checkIn≥checkOut, 반열림 stayDates |
| 엔티티 | plain JUnit | 재고 0 차감, total 초과 복원, 인원 경계(=max 허용, max+1 거부), 찜 수 0 차감 |
| `ReservationStatus` | `@ParameterizedTest` | 전이 행렬 전수 (합법 5 + 불법 전수) |
| `Reservation` | plain JUnit | 과거 체크인, 전이별 성공/실패 |
| `StayPriceCalculator` | plain JUnit | 2박 합산, 하루 요금 누락 |
| 도메인 서비스 | **Fake Repository** (test 디렉토리, 인메모리 + 리플렉션 id 부여) | 재고 부족 시 무차감 보장, 찜 멱등, 소유자 불일치 |
| Facade | Mockito (위임 컴포넌트 한정 — 프로젝트 Mock 규칙 준수) | orchestration 순서·실패 시 후속 단계 미호출 |

통합/E2E(Testcontainers)는 본 라운드 범위 밖 — 단위 테스트가 퀘스트 요구. 동시성 제어(잠금/원자적 UPDATE)와 그 검증은 다음 라운드 주제로 이연.
