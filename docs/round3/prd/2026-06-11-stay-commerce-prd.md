# Round 3 PRD — 숙박 커머스 도메인 구현 (야놀자 벤치마킹)

> 작성: 2026-06-11 / 브랜치: `round3`
> 상위 설계 SSOT: [docs/design/01-requirements.md](../../design/01-requirements.md) ~ [04-erd.md](../../design/04-erd.md) (round2 산출물)
> 본 문서는 round2 설계를 **구현 가능한 범위로 확정**하고, 야놀자 벤치마킹으로 도출한 추가 요구를 반영한다.

---

## 1. 제품 비전

게스트가 **지역·기간·인원**으로 숙소를 탐색하고, 마음에 드는 숙소를 찜하고,
객실타입을 기간 지정해 예약하는 숙박 커머스. 핵심 난제 두 가지가 설계를 끌고 간다.

1. **더블부킹 0건** — 같은 (객실타입 × 날짜) 재고가 동시 요청에 의해 초과 판매되지 않는다.
2. **일자별 재고·요금** — 같은 객실도 날짜마다 재고와 가격이 다르다 (주말 할증, 성수기).

## 2. 야놀자 벤치마킹 — 도출 요구사항

| 야놀자 관찰 | 본 프로젝트 반영 | 비고 |
|---|---|---|
| 검색 결과 정렬: 추천순/낮은가격순/평점순/인기순 | `PropertySortType`: `recommended`, `price_asc`, `rating_desc`, `wishes_desc` | 퀘스트 체크리스트와 일치 |
| 숙소 카드에 평점·찜(하트)수 노출 | `Property.rating`, `Property.wishCount` 보유 (비정규화 카운터) | 리뷰 도메인은 범위 밖 — rating은 집계 반영 지점만 둠 |
| 숙소 상세: 편의시설 아이콘 목록 | `Property.amenities` (`Amenity` enum 컬렉션) | WIFI/주차/조식 등 |
| 객실 카드: 기준 2인 / 최대 4인 표기 | `RoomType.standardCapacity / maxCapacity` | 최대 인원 초과 시 예약 차단 |
| 날짜 선택 시 일자별 가격 합산 표기 | `DailyRoomRate` + `StayPriceCalculator` 합산 | 1박이라도 요금 미설정이면 판매 불가 |
| 매진 객실 "예약 마감" 표기 | 기간 내 하루라도 재고 0이면 해당 객실타입 예약 불가 | AC-1.3 |
| 예약 → 결제 대기 → 확정 흐름 | 상태머신 `PENDING → CONFIRMED → CHECKED_IN → CHECKED_OUT / CANCELLED` | 결제 PG 연동은 범위 밖, 전이 API만 제공 |

## 3. 구현 범위 (Round 3)

### In Scope
- **도메인 6개념**: `Property`, `RoomType`, `DailyRoomInventory`, `DailyRoomRate`, `Wishlist`, `Reservation`
- 숙소 검색(지역 + 4종 정렬) / 숙소 상세(기간·인원 기준 객실타입별 예약 가능 여부 + 일자별 요금 + 총액)
- 찜 등록/해제/목록 (멱등) + 숙소 찜 수 노출
- 예약 생성(재고 선점)/확정/취소(재고 복원)/체크인/체크아웃
- 레이어드 아키텍처 + DIP, Application Layer 경량 orchestration
- 핵심 도메인 로직 전체 단위 테스트 (예외·경계 포함)

### Out of Scope
- **동시성 제어 (잠금/원자적 UPDATE)** — 다음 라운드 학습 주제. 본 라운드는 도메인 불변식(재고 음수 금지)과 스키마 제약까지만 다루고, 동시 요청 경쟁은 다루지 않는다.
- 결제 PG 실연동·Payment 엔티티 (확정 전이는 API 트리거로 시뮬레이션)
- 리뷰 도메인 (rating은 외부 집계가 채우는 필드로만 존재)
- 호스트/어드민, 물리 객실(호수) 배정, 쿠폰/프로모션, 다실 예약(1예약=1실)
- 결제 타임아웃 배치 (stay-batch 후속 라운드)

## 4. 기능 요구사항 확정

round2 [01-requirements.md](../../design/01-requirements.md)의 FR-1~6, BR-1~5, 상태머신 §4를 그대로 채택하되, 아래를 추가·변경한다.

### 추가 — FR-7. 숙소 검색 정렬
- **AC-7.1** `recommended`: 평점 내림차순 → 찜 수 내림차순 (동점 보조키)
- **AC-7.2** `price_asc`: 객실타입 최저 `basePrice` 오름차순
- **AC-7.3** `rating_desc`: 평점 내림차순
- **AC-7.4** `wishes_desc`: 찜 수 내림차순
- **AC-7.5** 정렬 파라미터 미지정 시 `recommended`, 알 수 없는 값은 400

### 변경 — 요금 모델 분리 🔄
round2 ERD §6.1은 요금을 `daily_room_inventory.price`로 **통합**했으나, round3는 `DailyRoomRate`를 **별도 도메인 객체로 분리**한다.
사유: ① 퀘스트가 `DailyRoomRate`를 1급 개념으로 요구 ② 요금 정책(주말 할증·시즌가)이 재고와 독립적으로 진화 ③ 재고 차감(쓰기 락)과 요금 조회(읽기)의 접근 패턴 분리.
→ 상세 근거: [트레이드오프 문서](../tradeoff/2026-06-11-stay-commerce-tradeoff.md)

### 추가 — BR-6. 요금 누락 시 판매 불가
숙박일 중 하루라도 `DailyRoomRate`가 없으면 총액을 계산할 수 없으므로 **예약 불가** 처리한다 (목록에서도 예약 불가 표기).

### 추가 — BR-7. 찜 수 정합
`Property.wishCount`는 찜 등록/해제와 같은 트랜잭션에서 증감한다. 음수가 될 수 없다.

## 5. API 표면 (대고객 `/api/v1`)

| Method | Path | 인증 | 설명 |
|---|---|---|---|
| GET | `/api/v1/properties?region=&sort=` | — | 숙소 검색 (정렬 4종) |
| GET | `/api/v1/properties/{id}?checkIn=&checkOut=&guests=` | — | 숙소 상세 + 객실타입별 가용성·총액 |
| POST | `/api/v1/wishlists` | ✅ | 찜 등록 (멱등) |
| DELETE | `/api/v1/wishlists/{propertyId}` | ✅ | 찜 해제 (멱등) |
| GET | `/api/v1/wishlists` | ✅ | 내 찜 목록 (최신순) |
| POST | `/api/v1/reservations` | ✅ | 예약 생성 (PENDING, 재고 선점) |
| POST | `/api/v1/reservations/{id}/confirm` | ✅ | 결제 성공 → CONFIRMED |
| POST | `/api/v1/reservations/{id}/cancel` | ✅ | 취소 → CANCELLED + 재고 복원 |
| POST | `/api/v1/reservations/{id}/check-in` | ✅ | CONFIRMED → CHECKED_IN |
| POST | `/api/v1/reservations/{id}/check-out` | ✅ | CHECKED_IN → CHECKED_OUT |
| GET | `/api/v1/reservations` | ✅ | 내 예약 목록 |

인증은 기존 `X-Loopers-LoginId/Pw` 헤더 + `@LoginUser` 패턴. `memberId` = `User.id`.

## 6. 성공 기준

- 퀘스트 체크리스트 전 항목 충족 (요구사항 문서 `docs/round3/requirements.md` §5)
- 도메인 단위 테스트: 재고 음수 방지 / 상태머신 불법 전이 / 인원 초과 / 요금 누락 / 찜 멱등 — 전부 검증
- `Application → Domain ← Infrastructure` 의존 방향 준수 (domain 패키지에 Spring Web·JPA 구현 의존 없음, JPA 어노테이션은 매핑 한정)
