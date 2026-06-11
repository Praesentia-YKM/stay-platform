package com.stay.domain.reservation;

import java.util.List;
import java.util.Optional;

public interface ReservationRepository {
    Reservation save(Reservation reservation);

    Optional<Reservation> findById(Long id);

    /** 회원의 예약 목록 — 최신순. */
    List<Reservation> findAllByMemberId(Long memberId);
}
