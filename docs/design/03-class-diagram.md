# 03. 클래스 다이어그램 — 객체 구조와 책임

> **목적**: 도메인을 **객체의 구조(가진 것)와 책임(할 줄 아는 것)** 으로 시각화한다.
> 시퀀스([02](02-sequence-diagrams.md))가 "메시지의 흐름"이라면, 이 문서는 그 메시지를 받는 **객체의 정의**다.
> 프로젝트 헥사고날 레이어(`domain / application / infrastructure / interfaces`)를 그대로 반영한다.

---

## 1. 도메인 모델 (Entity + Value Object)

엔티티는 모두 `BaseEntity`(id, createdAt, updatedAt, deletedAt + soft delete)를 상속한다.
**검증은 생성자/도메인 메서드 안에서** 수행한다 (프로젝트 `ExampleModel` 패턴).

```mermaid
classDiagram
    class BaseEntity {
        <<MappedSuperclass>>
        -Long id
        -ZonedDateTime createdAt
        -ZonedDateTime updatedAt
        -ZonedDateTime deletedAt
        +delete()
        +restore()
        #guard()
    }

    class Property {
        -String name
        -PropertyType type
        -String region
        -String address
        -String description
        -PropertyStatus status
        +isOpen() boolean
    }

    class RoomType {
        -Long propertyId
        -String name
        -int standardCapacity
        -int maxCapacity
        -Money basePrice
        +validateGuests(int numGuests)
    }

    class DailyRoomInventory {
        -Long roomTypeId
        -LocalDate stayDate
        -int totalCount
        -int availableCount
        -Money price
        +deduct()
        +restore()
        +isAvailable() boolean
    }

    class Reservation {
        -String reservationNo
        -Long memberId
        -Long roomTypeId
        -DateRange period
        -int numGuests
        -Money totalPrice
        -ReservationStatus status
        +confirm()
        +cancel()
        +checkIn()
        +checkOut()
        +stayDates() List~LocalDate~
    }

    class Wishlist {
        -Long memberId
        -Long propertyId
    }

    class Payment {
        -Long reservationId
        -Money amount
        -PaymentStatus status
        -String pgTid
        -ZonedDateTime paidAt
        +markPaid(String pgTid)
        +markFailed()
    }

    %% Value Objects
    class DateRange {
        <<Value Object>>
        -LocalDate checkIn
        -LocalDate checkOut
        +nights() int
        +stayDates() List~LocalDate~
    }
    class Money {
        <<Value Object>>
        -long amount
        +plus(Money) Money
    }
    class ReservationStatus {
        <<enum>>
        PENDING
        CONFIRMED
        CHECKED_IN
        CHECKED_OUT
        CANCELLED
        +canTransitionTo(ReservationStatus) boolean
    }
    class PropertyStatus {
        <<enum>>
        OPEN
        CLOSED
    }
    class PropertyType {
        <<enum>>
        HOTEL
        MOTEL
        PENSION
        GUESTHOUSE
        RESORT
    }
    class PaymentStatus {
        <<enum>>
        READY
        PAID
        FAILED
        CANCELLED
    }

    BaseEntity <|-- Property
    BaseEntity <|-- RoomType
    BaseEntity <|-- DailyRoomInventory
    BaseEntity <|-- Reservation
    BaseEntity <|-- Wishlist
    BaseEntity <|-- Payment

    Property "1" o-- "N" RoomType : groups
    RoomType "1" o-- "N" DailyRoomInventory : has daily
    Reservation "1" -- "1" Payment : paid by
    Reservation *-- DateRange
    Reservation *-- ReservationStatus
    Reservation *-- Money
    DailyRoomInventory *-- Money
    RoomType *-- Money
    Property *-- PropertyType
    Property *-- PropertyStatus
    Payment *-- PaymentStatus
```

> **연관 표기 주의**: `Property → RoomType`, `RoomType → DailyRoomInventory`는 **ID 참조**(`propertyId`, `roomTypeId`)로 느슨하게 연결한다(객체 참조 대신). 애그리거트 경계를 넘는 직접 참조를 피해 트랜잭션·로딩을 단순화하기 위함 → 아래 §3 애그리거트 참고.

---

## 2. 책임 분배 — "왜 이 객체가 이 메서드를 갖는가"

설계의 핵심은 **데이터를 가진 객체가 그 데이터에 대한 규칙도 갖는 것**(응집도 / Tell, Don't Ask).

| 객체 | 책임 (메서드) | 왜 여기인가 |
|---|---|---|
| `DailyRoomInventory` | `deduct()` / `restore()` / `isAvailable()` | 재고 수량을 가진 자가 차감·복원·검증의 주인. 음수 방지 규칙(BR-2)이 이 안에 산다 |
| `Reservation` | `confirm/cancel/checkIn/checkOut` | 상태(`status`)를 가진 자가 상태 전이의 주인. 잘못된 전이를 막는 게 자기 책임 |
| `Reservation` | `stayDates()` | 자기 점유 구간(`period`)을 아는 자가 "어떤 날짜를 차지/복원하는지" 안다 (시퀀스 ②의 복원 범위) |
| `RoomType` | `validateGuests()` | 최대 인원을 가진 자가 인원 초과를 판정 (AC-3.2) |
| `DateRange` | `nights()` / `stayDates()` | 반열림 구간 규칙(BR-1)을 한 곳에 캡슐화. 날짜 계산 버그를 한 군데로 모은다 |
| `ReservationStatus` | `canTransitionTo()` | 상태머신 규칙(§4)을 enum이 직접 들고 있어, 전이 검증을 한 곳에서 강제 |

❌ **흔한 안티패턴**: 서비스가 `inventory.getAvailableCount()`를 꺼내 와서(`Ask`) 서비스에서 `-1` 하고 다시 `setAvailableCount()`.
✅ **이 설계**: 서비스는 `inventory.deduct()`만 시킨다(`Tell`). 음수 검증·차감은 inventory 안에서. 규칙이 객체와 함께 있어 샐 틈이 없다.

---

## 3. 애그리거트 경계 (Aggregate)

DDD 애그리거트 = "함께 변경되고 함께 일관성을 지켜야 하는 객체 묶음 + 트랜잭션 단위".

| 애그리거트 루트 | 포함 | 일관성 규칙 |
|---|---|---|
| **Property** | (RoomType은 ID로 약참조) | 숙소 정보 자체 |
| **RoomType** | (DailyRoomInventory는 ID로 약참조) | 객실타입 정의 |
| **DailyRoomInventory** | — | **재고 음수 금지(BR-2)** — 동시성 제어의 최소 단위(행 락) |
| **Reservation** | (Payment는 1:1, 별도 트랜잭션 가능) | **상태머신 + 점유 구간** |

> 핵심: `DailyRoomInventory`가 **독립 애그리거트**라는 점. 그래야 예약과 별개로 **일자별 행 단위 락**을 걸 수 있고(NFR-1), 검색 시 가볍게 읽을 수 있다(시퀀스 ③). 만약 재고를 RoomType 안에 묶었다면 객실타입 전체가 락 단위가 되어 동시성이 죽는다.

---

## 4. 상태머신을 코드로 — `ReservationStatus.canTransitionTo()`

요구사항 §4의 전이표를 enum이 직접 강제한다. 서비스가 아니라 **상태 객체 스스로** 불법 전이를 거부한다.

```mermaid
classDiagram
    class ReservationStatus {
        <<enum>>
        PENDING
        CONFIRMED
        CHECKED_IN
        CHECKED_OUT
        CANCELLED
        +canTransitionTo(target) boolean
        +isCancellable() boolean
    }
    note for ReservationStatus "PENDING → {CONFIRMED, CANCELLED}\nCONFIRMED → {CHECKED_IN, CANCELLED}\nCHECKED_IN → {CHECKED_OUT}\nCHECKED_OUT, CANCELLED → 종료(전이 없음)\n\nisCancellable() = (this ∈ {PENDING, CONFIRMED})"
```

`Reservation.cancel()`은 내부에서 `status.isCancellable()`을 검사하고, 위반 시 `BAD_REQUEST`(AC-5.3)를 던진다.

---

## 5. 레이어 구조 (애플리케이션 관점)

도메인 모델 위에 얹히는 **서비스 / 퍼사드 / 포트(Repository)** 구조. 프로젝트 의존성 역전 규칙(`domain.Repository` 인터페이스 ← `infrastructure.RepositoryImpl` 구현)을 따른다.

```mermaid
classDiagram
    direction LR

    class ReservationV1Controller {
        <<interfaces>>
        +reserve(req)
        +cancel(id)
    }
    class ReservationFacade {
        <<application>>
        +reserve(command)
        +cancel(reservationId)
    }
    class ReservationService {
        <<domain>>
        +createPending(command) Reservation
        +confirm(id, pgTid)
        +cancel(id)
    }
    class InventoryService {
        <<domain>>
        +deductForStay(roomTypeId, period)
        +restoreForStay(roomTypeId, period)
        +getAvailability(roomTypeId, period)
    }
    class WishlistService {
        <<domain>>
        +add(memberId, propertyId)
        +remove(memberId, propertyId)
        +list(memberId)
    }

    class ReservationRepository {
        <<domain port>>
        +save(Reservation)
        +find(id) Optional
    }
    class InventoryRepository {
        <<domain port>>
        +findForUpdate(roomTypeId, date) DailyRoomInventory
        +findByRoomTypeAndDateRange(roomTypeId, period) List
    }
    class WishlistRepository {
        <<domain port>>
        +save(Wishlist)
        +existsByMemberAndProperty(memberId, propertyId) boolean
    }

    class ReservationRepositoryImpl {
        <<infrastructure>>
    }
    class InventoryRepositoryImpl {
        <<infrastructure>>
    }
    class PaymentGateway {
        <<infrastructure / 외부>>
        +requestPayment(reservationId, amount) PaymentResult
    }

    ReservationV1Controller --> ReservationFacade
    ReservationFacade --> ReservationService
    ReservationFacade --> InventoryService
    ReservationFacade --> PaymentGateway
    ReservationService --> ReservationRepository
    InventoryService --> InventoryRepository
    WishlistService --> WishlistRepository
    ReservationRepository <|.. ReservationRepositoryImpl : implements
    InventoryRepository <|.. InventoryRepositoryImpl : implements
```

### 레이어별 책임 경계

| 레이어 | 객체 | 책임 | 금지 |
|---|---|---|---|
| `interfaces` | `*V1Controller` | HTTP 입출력, DTO 변환 | 비즈니스 로직 금지 (얇게) |
| `application` | `*Facade` | **유스케이스 조합**: 여러 도메인 서비스 + 외부 PG를 엮고 **트랜잭션 경계 결정** | 도메인 규칙 자체 구현 금지 |
| `domain` | `*Service`, Model, `*Repository`(port) | 핵심 규칙. 재고 차감·상태 전이 | 인프라(JPA/HTTP) 의존 금지 |
| `infrastructure` | `*RepositoryImpl`, `PaymentGateway` | DB·외부 시스템 어댑터 | 도메인 규칙 금지 |

> **왜 Facade가 트랜잭션 경계를 갖나?** 시퀀스 ①에서 "재고 선점(트랜잭션 #1) → 결제(밖) → 확정/보상(#2/#3)"이라는 **유스케이스 조합**이 Facade의 책임이기 때문. 단일 도메인 서비스는 자기 트랜잭션만, 여러 도메인을 가로지르는 경계는 Facade가 조율한다.

---

## 6. 설계 트레이드오프 노트

- **ID 약참조 vs 객체 참조**: 애그리거트 간(`Reservation` → `RoomType`)은 `roomTypeId`로 약참조. 장점=트랜잭션/로딩 단순, 단점=조인 시 별도 조회. 강한 일관성이 필요 없는 경계라 약참조 채택.
- **`Money` VO vs `long`**: 금액을 `long`으로 두면 단위 혼동·연산 분산 위험. `Money` VO로 감싸 통화·합산을 한 곳에. (1주차 `PhoneNumber` record VO 패턴과 동일 철학)
- **상태 전이를 Service vs enum**: enum(`canTransitionTo`)에 두어 상태 규칙이 상태 객체와 함께 살게 함. 서비스에 흩어진 `if (status == ...)` 분기를 제거.
