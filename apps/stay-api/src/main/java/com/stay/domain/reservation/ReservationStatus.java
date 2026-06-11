package com.stay.domain.reservation;

import java.util.Map;
import java.util.Set;

/**
 * 예약 상태머신 — 전이표의 단일 출처. 표에 없는 전이는 전부 불가.
 *
 * PENDING    → CONFIRMED, CANCELLED
 * CONFIRMED  → CHECKED_IN, CANCELLED
 * CHECKED_IN → CHECKED_OUT
 * CHECKED_OUT, CANCELLED → 종료 (전이 없음)
 */
public enum ReservationStatus {
    PENDING,
    CONFIRMED,
    CHECKED_IN,
    CHECKED_OUT,
    CANCELLED;

    private static final Map<ReservationStatus, Set<ReservationStatus>> TRANSITIONS = Map.of(
        PENDING, Set.of(CONFIRMED, CANCELLED),
        CONFIRMED, Set.of(CHECKED_IN, CANCELLED),
        CHECKED_IN, Set.of(CHECKED_OUT),
        CHECKED_OUT, Set.of(),
        CANCELLED, Set.of()
    );

    public boolean canTransitionTo(ReservationStatus target) {
        return TRANSITIONS.get(this).contains(target);
    }

    public boolean isCancellable() {
        return canTransitionTo(CANCELLED);
    }
}
