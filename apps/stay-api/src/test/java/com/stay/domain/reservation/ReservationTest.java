package com.stay.domain.reservation;

import com.stay.domain.shared.DateRange;
import com.stay.domain.shared.Money;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReservationTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 11);
    private static final DateRange FUTURE_PERIOD =
        new DateRange(TODAY.plusDays(7), TODAY.plusDays(9)); // 2박

    private Reservation newReservation() {
        return Reservation.create(1L, 10L, FUTURE_PERIOD, 2, new Money(250_000), TODAY);
    }

    @DisplayName("예약을 생성할 때,")
    @Nested
    class Create {
        @DisplayName("생성 직후 상태는 PENDING이고 예약번호가 부여된다 (AC-3.5).")
        @Test
        void createsAsPending() {
            Reservation reservation = newReservation();

            assertAll(
                () -> assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING),
                () -> assertThat(reservation.getReservationNo()).startsWith("RSV-"),
                () -> assertThat(reservation.getNumGuests()).isEqualTo(2),
                () -> assertThat(reservation.getTotalPrice()).isEqualTo(new Money(250_000))
            );
        }

        @DisplayName("당일 체크인은 허용된다 (경계).")
        @Test
        void allowsSameDayCheckIn() {
            Reservation reservation = Reservation.create(1L, 10L,
                new DateRange(TODAY, TODAY.plusDays(1)), 2, new Money(100_000), TODAY);

            assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING);
        }

        @DisplayName("과거 날짜 체크인은 BAD_REQUEST (AC-3.1).")
        @Test
        void throwsBadRequest_whenCheckInPast() {
            DateRange pastPeriod = new DateRange(TODAY.minusDays(1), TODAY.plusDays(1));

            CoreException e = assertThrows(CoreException.class,
                () -> Reservation.create(1L, 10L, pastPeriod, 2, new Money(100_000), TODAY));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }

        @DisplayName("투숙 인원이 1명 미만이면 BAD_REQUEST.")
        @Test
        void throwsBadRequest_whenGuestsBelowOne() {
            CoreException e = assertThrows(CoreException.class,
                () -> Reservation.create(1L, 10L, FUTURE_PERIOD, 0, new Money(100_000), TODAY));
            assertThat(e.getErrorType()).isEqualTo(ErrorType.BAD_REQUEST);
        }
    }

    @DisplayName("상태 전이는,")
    @Nested
    class Transitions {
        @DisplayName("정상 라이프사이클: PENDING → CONFIRMED → CHECKED_IN → CHECKED_OUT.")
        @Test
        void happyPathLifecycle() {
            Reservation reservation = newReservation();

            reservation.confirm();
            assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);

            reservation.checkIn();
            assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CHECKED_IN);

            reservation.checkOut();
            assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CHECKED_OUT);
        }

        @DisplayName("PENDING/CONFIRMED 모두 취소할 수 있다 (AC-5.1).")
        @Test
        void cancellableFromPendingAndConfirmed() {
            Reservation pending = newReservation();
            pending.cancel();
            assertThat(pending.getStatus()).isEqualTo(ReservationStatus.CANCELLED);

            Reservation confirmed = newReservation();
            confirmed.confirm();
            confirmed.cancel();
            assertThat(confirmed.getStatus()).isEqualTo(ReservationStatus.CANCELLED);
        }

        @DisplayName("체크인 이후에는 취소할 수 없다 — CONFLICT (AC-5.3).")
        @Test
        void throwsConflict_whenCancelAfterCheckIn() {
            Reservation reservation = newReservation();
            reservation.confirm();
            reservation.checkIn();

            CoreException e = assertThrows(CoreException.class, reservation::cancel);
            assertThat(e.getErrorType()).isEqualTo(ErrorType.CONFLICT);
            assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CHECKED_IN);
        }

        @DisplayName("PENDING 상태에서 체크인은 불가 — 결제 없이 투숙 차단 (AC-6.1).")
        @Test
        void throwsConflict_whenCheckInFromPending() {
            Reservation reservation = newReservation();

            CoreException e = assertThrows(CoreException.class, reservation::checkIn);
            assertThat(e.getErrorType()).isEqualTo(ErrorType.CONFLICT);
        }

        @DisplayName("이미 확정된 예약을 다시 확정하면 CONFLICT.")
        @Test
        void throwsConflict_whenConfirmTwice() {
            Reservation reservation = newReservation();
            reservation.confirm();

            CoreException e = assertThrows(CoreException.class, reservation::confirm);
            assertThat(e.getErrorType()).isEqualTo(ErrorType.CONFLICT);
        }
    }

    @DisplayName("stayDates는 점유한 숙박일을 반환한다 — 재고 차감/복원 범위 (AC-5.2).")
    @Test
    void stayDatesMatchPeriod() {
        Reservation reservation = newReservation();

        assertThat(reservation.stayDates())
            .containsExactly(TODAY.plusDays(7), TODAY.plusDays(8));
    }

    @DisplayName("isOwnedBy는 소유자 여부를 반환한다.")
    @Test
    void isOwnedByChecksMember() {
        Reservation reservation = newReservation();

        assertThat(reservation.isOwnedBy(1L)).isTrue();
        assertThat(reservation.isOwnedBy(2L)).isFalse();
    }
}
