# 02. 시퀀스 다이어그램 — 객체 간 메시지 흐름

> **목적**: 기능을 **시간 순서의 메시지 흐름**으로 표현해, "누가 누구에게 무엇을 시키는가(책임)"와
> **트랜잭션 경계 · 동시성 제어 지점**을 드러낸다.
> 용어는 [요구사항 명세](01-requirements.md)를, 등장 객체는 [클래스 다이어그램](03-class-diagram.md)을 따른다.

레이어 매핑 (프로젝트 헥사고날 구조):
`Controller(interfaces)` → `Facade(application)` → `Service(domain)` → `Repository(domain port) ← RepositoryImpl(infrastructure)`

---

## 시퀀스 1. 예약 생성 + 결제 (핵심 — 더블부킹 방지 / 일자별 차감 / 트랜잭션 경계)

가장 중요한 흐름. 핵심 포인트 세 가지를 한 그림에 담는다.
1. **일자별 재고를 반복 차감** (`loop`)
2. **더블부킹 방지** — 재고 행을 잠그고 검증 (`SELECT ... FOR UPDATE`)
3. **트랜잭션 경계** — 재고 선점은 트랜잭션 안, 결제(외부 PG)는 트랜잭션 밖 + 보상

```mermaid
sequenceDiagram
    actor Guest as 게스트
    participant C as ReservationV1Controller
    participant F as ReservationFacade
    participant RS as ReservationService
    participant IS as InventoryService
    participant IR as InventoryRepository
    participant PG as PaymentGateway(외부)

    Guest->>C: POST /reservations (roomTypeId, 기간, 인원)
    C->>F: reserve(command)

    rect rgb(235, 245, 255)
    note over F,IR: 【트랜잭션 #1 시작】 재고 선점 + 예약 PENDING 생성 (원자적)
    F->>RS: createPending(command)
    RS->>RS: 기간/인원 검증 (AC-3.1, 3.2)

    F->>IS: deductForStay(roomTypeId, [checkIn, checkOut))
    loop 각 숙박일 stayDate
        IS->>IR: findForUpdate(roomTypeId, stayDate)
        note right of IR: SELECT ... FOR UPDATE<br/>= 해당 일자 재고 행 잠금
        IR-->>IS: DailyRoomInventory
        alt availableCount >= 1
            IS->>IS: inventory.deduct() (availableCount −1)
            IS->>IR: save(inventory)
        else 매진 (availableCount = 0)
            IS-->>F: throw CONFLICT (더블부킹 차단, AC-3.4)
            note over F,IR: 【롤백】 앞서 차감한 일자도 함께 원복
        end
    end
    RS-->>F: Reservation(PENDING), totalPrice
    note over F,IR: 【트랜잭션 #1 커밋】 — 재고 선점 확정
    end

    F->>PG: requestPayment(reservationId, totalPrice)
    note right of PG: 외부 호출은 트랜잭션 밖<br/>(느리고 실패 가능)

    alt 결제 성공
        PG-->>F: PAID(pgTid)
        rect rgb(235, 255, 235)
        note over F,RS: 【트랜잭션 #2】 확정
        F->>RS: confirm(reservationId, pgTid)
        RS->>RS: PENDING → CONFIRMED (AC-4.1)
        end
        F-->>C: 201 Created (CONFIRMED)
        C-->>Guest: 예약 확정
    else 결제 실패 / 타임아웃
        PG-->>F: FAILED
        rect rgb(255, 238, 238)
        note over F,IS: 【트랜잭션 #3】 보상 — 선점 재고 복원
        F->>RS: cancel(reservationId)
        RS->>RS: PENDING → CANCELLED (AC-4.2)
        F->>IS: restoreForStay(roomTypeId, [checkIn, checkOut))
        loop 각 숙박일 stayDate
            IS->>IR: findForUpdate(roomTypeId, stayDate)
            IS->>IS: inventory.restore() (availableCount +1)
            IS->>IR: save(inventory)
        end
        end
        F-->>C: 402 결제 실패
        C-->>Guest: 결제 실패 — 예약 취소됨
    end
```

### 이 그림에서 읽어야 할 설계 결정

| 질문 | 답 | 근거 |
|---|---|---|
| 왜 재고 선점(트랜잭션 #1)과 결제를 **분리**했나? | 외부 PG는 느리고 실패할 수 있다. DB 트랜잭션을 PG 응답까지 잡고 있으면 락이 길어져 동시성이 죽는다. | NFR-1, NFR-4 |
| 더블부킹은 어디서 막히나? | `findForUpdate`의 **행 잠금** + `availableCount >= 1` 검증. 동시 요청은 락 앞에서 줄 서고, 매진이면 CONFLICT. | NFR-1 |
| 한 숙박일이 매진이면? | 전체 트랜잭션 롤백 → 앞서 차감한 날도 자동 원복. **부분 예약 없음**. | AC-3.4, BR-3 |
| 결제 실패 시 재고는? | 보상 트랜잭션(#3)으로 명시적 복원. 트랜잭션 #1이 이미 커밋됐으므로 롤백이 아니라 **역연산**이 필요. | AC-4.2 |

### 동시성 제어 — 두 가지 구현 방안 (트레이드오프)

위 그림은 **(A) 비관적 락**으로 그렸지만, 아래 **(B) 원자적 조건부 UPDATE**도 가능하다.

| 방안 | 메커니즘 | 장점 | 단점 |
|---|---|---|---|
| **(A) 비관적 락** | `SELECT ... FOR UPDATE`로 행 잠금 후 검증·차감 | 직관적, 검증 로직을 코드로 표현 | 락 보유 구간만큼 처리량 저하, 데드락 주의(일자 정렬로 완화) |
| **(B) 원자적 UPDATE** | `UPDATE ... SET available_count = available_count - 1 WHERE room_type_id=? AND stay_date=? AND available_count >= 1` → 영향행=0이면 매진 | 락 구간 짧음, 단일 쿼리로 검증+차감 | 검증이 SQL에 숨음, 도메인 규칙이 DB로 샘 |
| **(C) 분산 락 (옵션)** | Redis(`SETNX`)로 (roomType, 기간) 락 | 멀티 인스턴스에서 DB 락 경합 완화 | 인프라 의존, 락 해제 실패 대비 필요 |

> 본 설계 1차 구현은 **(A)**. 트래픽이 커지면 **(B)** 로 전환하고, 멀티 인스턴스 스케일아웃 시 **(C)** 를 얹는다.

---

## 시퀀스 2. 예약 취소 (재고 복원)

확정된 예약을 게스트가 취소한다. 핵심은 **점유했던 모든 숙박일을 정확히 되돌리는 것**.

```mermaid
sequenceDiagram
    actor Guest as 게스트
    participant C as ReservationV1Controller
    participant F as ReservationFacade
    participant RS as ReservationService
    participant IS as InventoryService
    participant IR as InventoryRepository

    Guest->>C: POST /reservations/{id}/cancel
    C->>F: cancel(reservationId)

    rect rgb(235, 245, 255)
    note over F,IR: 【단일 트랜잭션】 상태 전이 + 재고 복원
    F->>RS: getCancellable(reservationId)
    RS-->>F: Reservation

    alt 상태 ∈ {PENDING, CONFIRMED}
        F->>RS: cancel() : 상태 → CANCELLED (AC-5.1)
        F->>IS: restoreForStay(roomTypeId, [checkIn, checkOut))
        loop 각 숙박일 stayDate
            IS->>IR: findForUpdate(roomTypeId, stayDate)
            IS->>IS: inventory.restore() (availableCount +1)
            IS->>IR: save(inventory)
        end
        F-->>C: 200 OK (취소 완료)
        C-->>Guest: 취소되었습니다
    else 상태 ∈ {CHECKED_IN, CHECKED_OUT, CANCELLED}
        RS-->>F: throw BAD_REQUEST (취소 불가, AC-5.3)
        F-->>C: 400 취소 불가 상태
        C-->>Guest: 이미 투숙했거나 취소된 예약입니다
    end
    end
```

### 읽어야 할 포인트
- **복원 범위**는 예약이 보유한 `[checkIn, checkOut)`로 결정된다 → 예약이 자기 점유 구간을 알고 있어야 한다(클래스 다이어그램의 `Reservation.stayDates()`).
- 취소는 **상태 전이 + 재고 복원이 한 트랜잭션**. 둘 중 하나만 성공하면 정합성이 깨진다(NFR-2).

---

## 시퀀스 3. 객실 검색 (기간 내 예약 가능 객실 조회)

게스트가 지역·기간으로 검색한다. **"모든 숙박일에 재고가 있는 객실만"** 노출하는 규칙(AC-1.1, 1.3)이 흐름의 핵심.

```mermaid
sequenceDiagram
    actor Guest as 게스트
    participant C as PropertyV1Controller
    participant F as SearchFacade
    participant PS as PropertyService
    participant IS as InventoryService
    participant IR as InventoryRepository

    Guest->>C: GET /properties?region=&checkIn=&checkOut=
    C->>F: search(region, [checkIn, checkOut))

    F->>PS: findRoomTypes(region)
    PS-->>F: List<RoomType> (후보)

    loop 각 RoomType
        F->>IS: getAvailability(roomTypeId, [checkIn, checkOut))
        IS->>IR: findByRoomTypeAndDateRange(roomTypeId, 기간)
        IR-->>IS: List<DailyRoomInventory>
        IS->>IS: 모든 숙박일 availableCount >= 1 인가?
        alt 전 기간 재고 있음
            IS-->>F: 예약가능 + 일자별요금 합산(BR-4)
        else 하루라도 매진
            IS-->>F: 예약불가 (AC-1.3)
        end
    end

    F-->>C: 검색 결과 (예약가능 객실 + 총액)
    C-->>Guest: 목록 표시
```

### 읽어야 할 포인트
- 검색은 **읽기 전용**(`@Transactional(readOnly = true)`) — 락 불필요.
- "예약 가능" 판정 = **기간 내 모든 숙박일 재고 충족** (AND 조건). 하루라도 0이면 제외.
- 일자별 요금을 합산해 총액을 같이 내려준다(BR-4) → 검색 결과에서 바로 가격 비교 가능.
- N+1 우려: 후보 객실마다 재고를 조회하므로, 실제 구현은 기간 재고를 **한 번에 IN 조회**로 최적화한다(NFR-3).

---

## 부록. 시퀀스 3종이 커버하는 요구사항

| 시퀀스 | 커버하는 AC | 드러내는 설계 관심사 |
|---|---|---|
| ① 예약 생성+결제 | AC-3.*, 4.* | 동시성·트랜잭션 경계·보상 |
| ② 예약 취소 | AC-5.* | 상태머신·재고 복원·정합성 |
| ③ 객실 검색 | AC-1.* | 읽기 최적화·재고 충족 판정 |
