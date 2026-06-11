package com.stay.domain.reservation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class ReservationStatusTest {

    /** 요구사항 §4 전이표 — 테스트가 독립적으로 선언하는 기대값 (구현과 별도). */
    private static final Set<String> ALLOWED = Set.of(
        "PENDING->CONFIRMED",
        "PENDING->CANCELLED",
        "CONFIRMED->CHECKED_IN",
        "CONFIRMED->CANCELLED",
        "CHECKED_IN->CHECKED_OUT"
    );

    static Stream<org.junit.jupiter.params.provider.Arguments> allTransitions() {
        return Stream.of(ReservationStatus.values())
            .flatMap(from -> Stream.of(ReservationStatus.values())
                .map(to -> arguments(from, to,
                    ALLOWED.contains(from.name() + "->" + to.name()))));
    }

    @DisplayName("상태머신 전이 행렬 전수 검증 — 표에 없는 전이는 전부 불가.")
    @ParameterizedTest(name = "{0} -> {1} : {2}")
    @MethodSource("allTransitions")
    void transitionMatrix(ReservationStatus from, ReservationStatus to, boolean expected) {
        assertThat(from.canTransitionTo(to)).isEqualTo(expected);
    }

    @DisplayName("취소 가능 상태는 PENDING, CONFIRMED 뿐이다 (AC-5.1/5.3).")
    @Test
    void onlyPendingAndConfirmedAreCancellable() {
        assertThat(ReservationStatus.PENDING.isCancellable()).isTrue();
        assertThat(ReservationStatus.CONFIRMED.isCancellable()).isTrue();
        assertThat(ReservationStatus.CHECKED_IN.isCancellable()).isFalse();
        assertThat(ReservationStatus.CHECKED_OUT.isCancellable()).isFalse();
        assertThat(ReservationStatus.CANCELLED.isCancellable()).isFalse();
    }
}
