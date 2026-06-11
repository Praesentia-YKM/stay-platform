package com.stay.domain.reservation;

import com.stay.domain.shared.DateRange;
import com.stay.domain.shared.Money;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@RequiredArgsConstructor
@Component
public class ReservationService {

    private final ReservationRepository reservationRepository;

    @Transactional
    public Reservation createPending(Long memberId, Long roomTypeId, DateRange period,
                                     int numGuests, Money totalPrice, LocalDate today) {
        Reservation reservation = Reservation.create(memberId, roomTypeId, period, numGuests, totalPrice, today);
        return reservationRepository.save(reservation);
    }

    @Transactional
    public Reservation confirm(Long memberId, Long reservationId) {
        Reservation reservation = getOwnedReservation(memberId, reservationId);
        reservation.confirm();
        return reservation;
    }

    /** 상태 전이만 수행. 재고 복원은 Facade가 후속 조치한다. */
    @Transactional
    public Reservation cancel(Long memberId, Long reservationId) {
        Reservation reservation = getOwnedReservation(memberId, reservationId);
        reservation.cancel();
        return reservation;
    }

    @Transactional
    public Reservation checkIn(Long memberId, Long reservationId) {
        Reservation reservation = getOwnedReservation(memberId, reservationId);
        reservation.checkIn();
        return reservation;
    }

    @Transactional
    public Reservation checkOut(Long memberId, Long reservationId) {
        Reservation reservation = getOwnedReservation(memberId, reservationId);
        reservation.checkOut();
        return reservation;
    }

    @Transactional(readOnly = true)
    public List<Reservation> getReservations(Long memberId) {
        return reservationRepository.findAllByMemberId(memberId);
    }

    /** 타인 예약은 존재 자체를 숨긴다 — 403이 아닌 404 (존재 누출 차단). */
    private Reservation getOwnedReservation(Long memberId, Long reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
            .orElseThrow(() -> new CoreException(ErrorType.NOT_FOUND, "존재하지 않는 예약입니다."));
        if (!reservation.isOwnedBy(memberId)) {
            throw new CoreException(ErrorType.NOT_FOUND, "존재하지 않는 예약입니다.");
        }
        return reservation;
    }
}
