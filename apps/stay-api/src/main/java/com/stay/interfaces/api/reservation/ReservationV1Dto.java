package com.stay.interfaces.api.reservation;

import com.stay.application.reservation.ReservationCommand;
import com.stay.application.reservation.ReservationInfo;

import java.time.LocalDate;

public class ReservationV1Dto {

    public record ReserveRequest(
        Long roomTypeId,
        LocalDate checkIn,
        LocalDate checkOut,
        int numGuests
    ) {
        public ReservationCommand.Reserve toCommand(Long memberId) {
            return new ReservationCommand.Reserve(memberId, roomTypeId, checkIn, checkOut, numGuests);
        }
    }

    public record ReservationResponse(
        Long reservationId,
        String reservationNo,
        Long roomTypeId,
        LocalDate checkIn,
        LocalDate checkOut,
        int numGuests,
        long totalPrice,
        String status
    ) {
        public static ReservationResponse from(ReservationInfo info) {
            return new ReservationResponse(info.reservationId(), info.reservationNo(),
                info.roomTypeId(), info.checkIn(), info.checkOut(),
                info.numGuests(), info.totalPrice(), info.status());
        }
    }
}
