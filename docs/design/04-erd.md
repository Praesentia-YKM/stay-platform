# 04. ERD — 데이터 모델과 영속성

> **목적**: 도메인 객체([클래스 다이어그램](03-class-diagram.md))를 **관계형 테이블**로 옮기고,
> 정합성(키·제약·인덱스)과 **더블부킹 방지를 위한 복합키**를 못 박는다. 가장 구체적인 설계 단계다.
> DB는 **MySQL 8.0** (프로젝트 기준). 공통 컬럼은 `BaseEntity`를 따른다.

---

## 1. ERD

```mermaid
erDiagram
    MEMBER ||--o{ WISHLIST : "찜한다"
    MEMBER ||--o{ RESERVATION : "예약한다"
    PROPERTY ||--o{ ROOM_TYPE : "객실타입을 보유"
    PROPERTY ||--o{ WISHLIST : "찜 대상"
    ROOM_TYPE ||--o{ DAILY_ROOM_INVENTORY : "일자별 재고/요금"
    ROOM_TYPE ||--o{ RESERVATION : "예약 단위"
    RESERVATION ||--o| PAYMENT : "결제"

    MEMBER {
        bigint id PK "1주차 도메인 — 참조만"
    }

    PROPERTY {
        bigint id PK
        varchar name "숙소명"
        varchar type "HOTEL/MOTEL/PENSION/GUESTHOUSE/RESORT"
        varchar region "지역(검색 키)"
        varchar address
        varchar description
        varchar status "OPEN/CLOSED"
        datetime created_at
        datetime updated_at
        datetime deleted_at "soft delete"
    }

    ROOM_TYPE {
        bigint id PK
        bigint property_id FK
        varchar name "스탠다드/디럭스 등"
        int standard_capacity "기준 인원"
        int max_capacity "최대 인원"
        bigint base_price "기준 요금(원) — 일자 요금의 폴백"
        datetime created_at
        datetime updated_at
        datetime deleted_at
    }

    DAILY_ROOM_INVENTORY {
        bigint id PK "surrogate (구현 편의)"
        bigint room_type_id FK "↘ 복합 자연키"
        date stay_date "↗ 복합 자연키 (UNIQUE)"
        int total_count "총 재고"
        int available_count "잔여 재고 (>= 0)"
        bigint price "해당 일자 판매가(원)"
        datetime created_at
        datetime updated_at
        datetime deleted_at
    }

    RESERVATION {
        bigint id PK
        varchar reservation_no "예약번호 (UNIQUE, 비즈니스 키)"
        bigint member_id FK
        bigint room_type_id FK
        date check_in_date
        date check_out_date
        int num_guests "투숙 인원"
        bigint total_price "총 결제금액(원)"
        varchar status "PENDING/CONFIRMED/CHECKED_IN/CHECKED_OUT/CANCELLED"
        datetime created_at
        datetime updated_at
        datetime deleted_at
    }

    WISHLIST {
        bigint id PK
        bigint member_id FK "↘ UNIQUE(member_id, property_id)"
        bigint property_id FK "↗"
        datetime created_at
        datetime updated_at
        datetime deleted_at
    }

    PAYMENT {
        bigint id PK
        bigint reservation_id FK "UNIQUE (1:1)"
        bigint amount "결제금액(원)"
        varchar status "READY/PAID/FAILED/CANCELLED"
        varchar pg_tid "PG 거래 ID"
        datetime paid_at
        datetime created_at
        datetime updated_at
        datetime deleted_at
    }
```

---

## 2. 핵심 테이블 — `daily_room_inventory` (복합키 모델링)

이 과제의 **심장**. "객실타입 하나가 날짜마다 재고·요금이 다르다"를 표현한다.

### 2.1 논리적 자연키 vs 물리적 PK (트레이드오프)

| 모델 | PK | 더블부킹 방지 | 비고 |
|---|---|---|---|
| **(A) 복합 자연키** | `PRIMARY KEY (room_type_id, stay_date)` | 복합 PK 자체가 유일성 보장 | 순수. FK가 이 복합키를 참조해야 하면 번거로움 |
| **(B) surrogate + unique** | `id` + `UNIQUE (room_type_id, stay_date)` | unique 제약이 보장 | `BaseEntity`(단일 `id` 강제)와 일관. JPA 친화적 |

> **본 설계 채택: (B)**. 이유 — 프로젝트 `BaseEntity`가 `@GeneratedValue` 단일 `id`를 모든 엔티티에 강제하므로, 일관성을 위해 surrogate `id`를 두고 **`(room_type_id, stay_date)`에 UNIQUE 제약**을 건다.
> **논리적으로는 `(room_type_id, stay_date)`가 진짜 식별자**라는 점이 핵심이며, 이 유일 제약이 곧 "한 객실타입의 한 날짜 재고 행은 단 하나"를 보장한다.

```sql
CREATE TABLE daily_room_inventory (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    room_type_id    BIGINT      NOT NULL,
    stay_date       DATE        NOT NULL,
    total_count     INT         NOT NULL,
    available_count INT         NOT NULL,
    price           BIGINT      NOT NULL,
    created_at      DATETIME(6) NOT NULL,
    updated_at      DATETIME(6) NOT NULL,
    deleted_at      DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_inventory_roomtype_date UNIQUE (room_type_id, stay_date),
    CONSTRAINT fk_inventory_roomtype FOREIGN KEY (room_type_id) REFERENCES room_type (id),
    CONSTRAINT ck_inventory_available CHECK (available_count >= 0 AND available_count <= total_count)
) ENGINE = InnoDB;
```

### 2.2 이 한 장의 DDL이 막는 사고

| 제약 | 막는 사고 | 연결 요구사항 |
|---|---|---|
| `UNIQUE (room_type_id, stay_date)` | 같은 객실타입·날짜에 재고 행이 둘 생겨 재고가 분열 | 더블부킹 근본 차단 |
| `CHECK (available_count >= 0)` | 재고가 음수로 떨어짐 (오버부킹) | BR-2 |
| `CHECK (available_count <= total_count)` | 복원이 과해 총량 초과 | BR-2 |
| `available_count` 행 단위 락 / 조건부 UPDATE | 동시 예약의 경쟁 상태 | NFR-1 (→ [시퀀스 ①](02-sequence-diagrams.md)) |

> 더블부킹 방지의 **1차 방어선은 동시성 제어(락/원자적 UPDATE)**, **2차 방어선은 위 CHECK 제약**이다. 애플리케이션 버그가 음수 차감을 시도해도 DB가 마지막에 거부한다.

---

## 3. 인덱스 설계

| 테이블 | 인덱스 | 목적 |
|---|---|---|
| `property` | `idx_property_region (region)` | 지역 검색 (시퀀스 ③) |
| `room_type` | `idx_roomtype_property (property_id)` | 숙소→객실타입 조회 |
| `daily_room_inventory` | `uk_inventory_roomtype_date (room_type_id, stay_date)` | **재고 조회·기간 범위 스캔의 핵심** (검색·차감 모두 이 키로 접근) |
| `reservation` | `uk_reservation_no (reservation_no)` | 예약번호 단건 조회 |
| `reservation` | `idx_reservation_member (member_id)` | 내 예약 목록 |
| `wishlist` | `uk_wishlist_member_property (member_id, property_id)` | 찜 멱등성(BR-5) + 내 찜 목록 |
| `payment` | `uk_payment_reservation (reservation_id)` | 예약:결제 = 1:1 보장 |

> `daily_room_inventory`의 복합 unique 키는 `(room_type_id, stay_date)` 순서가 중요하다. **선두 컬럼이 `room_type_id`** 이므로 "특정 객실타입의 기간 재고를 stay_date 범위로 스캔"하는 쿼리(`WHERE room_type_id=? AND stay_date BETWEEN ? AND ?`)가 인덱스를 그대로 탄다.

---

## 4. 관계 카디널리티 요약

| 관계 | 카디널리티 | 구현 |
|---|---|---|
| Property : RoomType | 1 : N | `room_type.property_id` FK |
| RoomType : DailyRoomInventory | 1 : N (날짜만큼) | `daily_room_inventory.room_type_id` FK |
| Member : Reservation | 1 : N | `reservation.member_id` FK |
| RoomType : Reservation | 1 : N | `reservation.room_type_id` FK |
| Member : Wishlist : Property | M : N (Wishlist가 교차 테이블) | `wishlist(member_id, property_id)` UNIQUE |
| Reservation : Payment | 1 : 1 | `payment.reservation_id` UNIQUE FK |

---

## 5. 재고 차감의 데이터 흐름 (예: 5/1 체크인, 5/3 체크아웃 = 2박)

```
reservation: check_in=2026-05-01, check_out=2026-05-03  →  stayDates = {05-01, 05-02}  (05-03 제외, 반열림 BR-1)

차감 대상 행:
  daily_room_inventory(room_type_id=10, stay_date=2026-05-01).available_count −1
  daily_room_inventory(room_type_id=10, stay_date=2026-05-02).available_count −1
  (05-03은 건드리지 않음)

total_price = price(05-01) + price(05-02)   (BR-4)
```

> `reservation`은 `check_in_date`·`check_out_date`만 저장하고, 점유한 날짜 집합은 이 범위에서 **계산**한다(`Reservation.stayDates()`). 별도 `reservation_day` 매핑 테이블을 두지 않는 이유는 §6 참조.

---

## 6. 설계 트레이드오프 노트

### 6.1 일자별 요금: 통합 vs 분리
- **채택(통합)**: `daily_room_inventory.price`. 재고와 요금이 **같은 그레인(객실타입 × 날짜)** 이라 한 테이블이 자연스럽고 조회가 단순(검색 시 재고+요금 한 번에).
- **분리안**: 별도 `daily_room_price` 테이블. 요금 정책이 다층화(멤버등급·프로모션·채널별 가격)되면 그때 분리. 현 요구사항에는 과한 정규화 → YAGNI로 보류.

### 6.2 예약 점유 날짜: 범위 저장 vs 매핑 테이블
- **채택(범위 저장)**: `reservation`에 `check_in/out`만. 점유 날짜는 계산. 단순하고 행 수가 적다.
- **매핑안**: `reservation_day(reservation_id, room_type_id, stay_date)` 행을 명시 생성. 장점=어떤 예약이 어떤 재고 행을 점유했는지 **감사 추적**과 부분 변경이 쉽다. 단점=예약당 N행 증가.
- 현재는 취소 복원이 "범위 재계산"으로 충분하므로 범위 저장 채택. **감사·부분취소·일자별 변경**이 요구사항에 들어오면 매핑 테이블로 승격.

### 6.3 다실 예약 확장
- 현 모델: 1예약=1실 → `available_count −1`.
- 확장: `reservation.room_count` 추가 → `available_count - room_count`, 조건부 UPDATE도 `>= room_count`로 일반화. 스키마 변경 최소(컬럼 1개).

---

## 부록. 4개 문서 추적성 (Traceability)

| 요구사항 | 시퀀스 | 클래스 | ERD |
|---|---|---|---|
| AC-3.3 일자별 차감 | 시퀀스 ① loop | `DailyRoomInventory.deduct()` | `available_count` + 복합 unique |
| NFR-1 더블부킹 0 | 시퀀스 ① 락/조건부 UPDATE | `DailyRoomInventory`(독립 애그리거트) | `UNIQUE` + `CHECK(>=0)` |
| §4 상태머신 | 시퀀스 ①②(전이) | `ReservationStatus.canTransitionTo()` | `reservation.status` |
| AC-5.2 취소 복원 | 시퀀스 ② loop | `Reservation.stayDates()` | `check_in/out` 범위 |
| BR-5 찜 멱등 | — | `WishlistService.add()` | `UNIQUE(member_id, property_id)` |
