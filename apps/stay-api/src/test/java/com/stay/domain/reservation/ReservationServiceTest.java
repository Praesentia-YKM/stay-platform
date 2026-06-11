package com.stay.domain.reservation;

import com.stay.domain.shared.DateRange;
import com.stay.domain.shared.Money;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReservationServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 11);
    private static final Long OWNER_ID = 1L;
    private static final Long OTHER_MEMBER_ID = 2L;
    private static final DateRange PERIOD = new DateRange(TODAY.plusDays(7), TODAY.plusDays(9));

    private ReservationService reservationService;

    @BeforeEach
    void setUp() {
        reservationService = new ReservationService(new FakeReservationRepository());
    }

    private Reservation createPending() {
        return reservationService.createPending(OWNER_ID, 10L, PERIOD, 2, new Money(250_000), TODAY);
    }

    @DisplayName("createPending은 PENDING 예약을 저장하고 id가 부여된다.")
    @Test
    void createsAndPersistsPendingReservation() {
        Reservation reservation = createPending();

        assertThat(reservation.getId()).isPositive();
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING);
        assertThat(reservationService.getReservations(OWNER_ID)).hasSize(1);
    }

    @DisplayName("소유자는 확정/취소/체크인/체크아웃을 수행할 수 있다.")
    @Test
    void ownerCanTransition() {
        Reservation reservation = createPending();

        reservationService.confirm(OWNER_ID, reservation.getId());
        reservationService.checkIn(OWNER_ID, reservation.getId());
        reservationService.checkOut(OWNER_ID, reservation.getId());

        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CHECKED_OUT);
    }

    @DisplayName("타인의 예약에 접근하면 NOT_FOUND — 존재 자체를 숨긴다.")
    @Test
    void throwsNotFound_whenNotOwner() {
        Reservation reservation = createPending();

        CoreException e = assertThrows(CoreException.class,
            () -> reservationService.cancel(OTHER_MEMBER_ID, reservation.getId()));
        assertThat(e.getErrorType()).isEqualTo(ErrorType.NOT_FOUND);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING);
    }

    @DisplayName("존재하지 않는 예약은 NOT_FOUND.")
    @Test
    void throwsNotFound_whenReservationMissing() {
        CoreException e = assertThrows(CoreException.class,
            () -> reservationService.confirm(OWNER_ID, 999L));
        assertThat(e.getErrorType()).isEqualTo(ErrorType.NOT_FOUND);
    }

    @DisplayName("cancel은 전이된 예약을 반환한다 — Facade가 재고 복원에 사용.")
    @Test
    void cancelReturnsCancelledReservation() {
        Reservation reservation = createPending();

        Reservation cancelled = reservationService.cancel(OWNER_ID, reservation.getId());

        assertThat(cancelled.getStatus()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(cancelled.getRoomTypeId()).isEqualTo(10L);
        assertThat(cancelled.getPeriod()).isEqualTo(PERIOD);
    }
}
