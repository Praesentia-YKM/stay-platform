package com.stay.application.reservation;

import com.stay.domain.reservation.Reservation;

import java.time.LocalDate;

public record ReservationInfo(
    Long reservationId,
    String reservationNo,
    Long roomTypeId,
    LocalDate checkIn,
    LocalDate checkOut,
    int numGuests,
    long totalPrice,
    String status
) {
    public static ReservationInfo from(Reservation reservation) {
        return new ReservationInfo(
            reservation.getId(),
            reservation.getReservationNo(),
            reservation.getRoomTypeId(),
            reservation.getPeriod().checkIn(),
            reservation.getPeriod().checkOut(),
            reservation.getNumGuests(),
            reservation.getTotalPrice().amount(),
            reservation.getStatus().name()
        );
    }
}
