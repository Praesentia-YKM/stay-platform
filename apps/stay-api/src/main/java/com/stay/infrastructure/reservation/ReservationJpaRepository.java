package com.stay.infrastructure.reservation;

import com.stay.domain.reservation.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReservationJpaRepository extends JpaRepository<Reservation, Long> {
    List<Reservation> findAllByMemberIdOrderByIdDesc(Long memberId);
}
