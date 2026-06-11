package com.stay.application.reservation;

import com.stay.domain.shared.DateRange;

import java.time.LocalDate;

public class ReservationCommand {

    public record Reserve(
        Long memberId,
        Long roomTypeId,
        LocalDate checkIn,
        LocalDate checkOut,
        int numGuests
    ) {
        public DateRange period() {
            return new DateRange(checkIn, checkOut);
        }
    }
}
