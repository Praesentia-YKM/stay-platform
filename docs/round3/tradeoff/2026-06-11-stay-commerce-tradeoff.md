# Round 3 트레이드오프 — 숙박 커머스 구현 결정

> 작성: 2026-06-11. round2 [docs/design/04-erd.md §6](../../design/04-erd.md) 트레이드오프의 후속 — 구현하며 내린 결정과 **round2 결정 변경 1건**을 기록한다.

---

## 1. 🔄 [변경] 일자별 요금: 통합 → `DailyRoomRate` 분리

| | round2 결정 (통합) | round3 결정 (분리) |
|---|---|---|
| 모델 | `daily_room_inventory.price` | `daily_room_rate(room_type_id, stay_date, price)` 별도 엔티티 |
| 장점 | 테이블 1개, 검색 시 재고+요금 한 번에 | 요금 정책 독립 진화, 쓰기 락 경합 분리, 퀘스트 1급 개념 충족 |
| 단점 | 요금 정책 변화 흡수 못함 | 조회 시 2테이블, (roomTypeId, date) 정합 유지 필요 |

**변경 사유**
1. round3 퀘스트가 `DailyRoomRate`를 6대 도메인 개념으로 명시 — 통합 모델은 "요금"의 책임 주체가 사라진다.
2. 재고 차감은 `PESSIMISTIC_WRITE` 잠금 경로, 요금은 읽기 전용 경로. 한 테이블이면 **요금 조회가 재고 잠금에 끌려 들어간다** (상세 조회 트래픽 ≫ 예약 트래픽).
3. 야놀자류 요금 정책(주말 할증, 시즌가, 채널별가)은 재고와 수명주기가 다르다 — 요금만 일괄 갱신하는 운영이 흔하다.

**영향**: ERD에 `daily_room_rate` 테이블 추가, `daily_room_inventory.price` 제거. 검색/상세는 두 저장소를 Application Layer에서 조합.

## 2. `Property.wishCount` 비정규화 카운터

- **대안 A**: 조회 시 `COUNT(wishlist)` — 정합 완벽, 그러나 검색 목록 N건마다 카운트 쿼리 + `wishes_desc` 정렬이 집계 정렬이 됨.
- **대안 B (채택)**: `property.wish_count` 컬럼 + 찜 등록/해제와 **같은 트랜잭션에서 증감**.
- 근거: 정렬 키(`wishes_desc`)는 인덱스 가능한 실컬럼이어야 검색이 산다. 증감 동시성은 현 규모에서 갱신 손실 가능성이 낮고, 틀어져도 `COUNT` 재집계로 복구 가능한 **파생 데이터**다.
- 한계: 대규모 트래픽에서는 원자적 UPDATE(`SET wish_count = wish_count + 1`) 또는 Redis 카운터로 승격 필요 — 후속 과제.

## 3. `Property.rating` 보유 (리뷰 도메인 없이)

`rating_desc` 정렬이 요구되지만 리뷰는 범위 밖. → rating을 **외부 집계가 채우는 파생 필드**로만 두고 `updateRating()` 진입점만 제공. 리뷰 도메인이 생기면 집계 이벤트가 이 메서드를 호출하는 구조로 자연 확장.

## 4. 찜 멱등: 예외 vs 무시(no-op)

- **대안 A**: 중복 찜 → `409 CONFLICT`.
- **대안 B (채택)**: 중복 찜/없는 찜 해제 → no-op 성공. `WishlistService.add/remove`가 `boolean`(실제 변경 여부)을 반환.
- 근거: 하트 버튼 UI는 연타·재시도가 일상 — 멱등이 클라이언트 계약으로 우월. boolean 반환으로 **Facade가 찜 수 증감을 실제 변경 시에만 수행** → BR-7(카운터 정합)이 자연스럽게 보장된다.

## 5. 재고 차감: 선검증 후 일괄 차감 (check-then-act)

`InventoryService.deductForStay`는 ① 조회 ② 행 수=박 수 커버리지 검증 ③ **전 일자 `isAvailable()` 선검증** ④ 일괄 `deduct()`.
- 순수 "차감하다 실패하면 롤백" 방식과 달리, **트랜잭션 롤백 없이도 부분 차감이 없음**을 도메인 수준에서 보장 → Fake 저장소 단위 테스트로 원자성(BR-3) 검증 가능.
- 한계(의도적): check-then-act는 동시 요청 경쟁에 노출된다. 동시성 제어(잠금/원자적 UPDATE)는 **다음 라운드 학습 범위**라 본 라운드는 도메인 불변식(`deduct()` 음수 가드)과 스키마 제약까지만 둔다. ①의 조회 지점이 락 도입 시 교체 포인트다.

## 6. 과거 날짜 검증의 위치: VO 밖

`DateRange`에 "과거 금지"를 넣으면 영속 재수화(과거 예약 로드) 시 깨진다. → `DateRange`는 **시간 무관 불변식**(순서)만, 과거 금지는 `Reservation.create(..., LocalDate today)` **생성 시점 규칙**으로 분리. `today`를 파라미터로 받아 시계 의존 없이 단위 테스트 가능.

## 7. 소유자 불일치 응답: 403 vs 404

타인 예약 취소 시도 → **404 NOT_FOUND** (채택). 403은 "그 예약이 존재한다"를 누출한다. round1 인증(미존재 ID/PW 불일치 동일 401)과 같은 철학.

## 8. ID 약참조 유지 (round2 결정 계승)

`Reservation → RoomType`, `RoomType → Property`, `Wishlist → Property` 전부 ID 참조. 애그리거트 경계를 넘는 객체 그래프를 만들지 않아 잠금·로딩 단위가 작다. 조합은 Application Layer 책임 — 퀘스트의 "Application Layer 조합 흐름" 요구와 정확히 일치.
