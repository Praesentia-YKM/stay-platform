package com.stay.domain.reservation;

import com.stay.support.fixture.EntityIdSupport;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

public class FakeReservationRepository implements ReservationRepository {

    private final List<Reservation> store = new ArrayList<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public Reservation save(Reservation reservation) {
        if (reservation.getId() == null || reservation.getId() == 0L) {
            EntityIdSupport.withId(reservation, sequence.incrementAndGet());
            store.add(reservation);
        }
        return reservation;
    }

    @Override
    public Optional<Reservation> findById(Long id) {
        return store.stream()
            .filter(reservation -> reservation.getId().equals(id))
            .findFirst();
    }

    @Override
    public List<Reservation> findAllByMemberId(Long memberId) {
        return store.stream()
            .filter(reservation -> reservation.getMemberId().equals(memberId))
            .sorted(Comparator.comparing(Reservation::getId).reversed())
            .toList();
    }
}
