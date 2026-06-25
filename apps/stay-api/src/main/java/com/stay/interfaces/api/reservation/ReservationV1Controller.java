package com.stay.interfaces.api.reservation;

import com.stay.application.reservation.ReservationFacade;
import com.stay.application.reservation.ReserveRetryExecutor;
import com.stay.domain.user.User;
import com.stay.interfaces.api.ApiResponse;
import com.stay.interfaces.api.auth.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationV1Controller implements ReservationV1ApiSpec {

    private final ReservationFacade reservationFacade;
    private final ReserveRetryExecutor reserveRetryExecutor;

    @PostMapping
    @Override
    public ApiResponse<ReservationV1Dto.ReservationResponse> reserve(
        @LoginUser User user, @RequestBody ReservationV1Dto.ReserveRequest request) {
        return ApiResponse.success(ReservationV1Dto.ReservationResponse.from(
            reserveRetryExecutor.reserveWithRetry(request.toCommand(user.getId()))));
    }

    @PostMapping("/{reservationId}/confirm")
    @Override
    public ApiResponse<ReservationV1Dto.ReservationResponse> confirm(
        @LoginUser User user, @PathVariable Long reservationId) {
        return ApiResponse.success(ReservationV1Dto.ReservationResponse.from(
            reservationFacade.confirm(user.getId(), reservationId)));
    }

    @PostMapping("/{reservationId}/cancel")
    @Override
    public ApiResponse<ReservationV1Dto.ReservationResponse> cancel(
        @LoginUser User user, @PathVariable Long reservationId) {
        return ApiResponse.success(ReservationV1Dto.ReservationResponse.from(
            reservationFacade.cancel(user.getId(), reservationId)));
    }

    @PostMapping("/{reservationId}/check-in")
    @Override
    public ApiResponse<ReservationV1Dto.ReservationResponse> checkIn(
        @LoginUser User user, @PathVariable Long reservationId) {
        return ApiResponse.success(ReservationV1Dto.ReservationResponse.from(
            reservationFacade.checkIn(user.getId(), reservationId)));
    }

    @PostMapping("/{reservationId}/check-out")
    @Override
    public ApiResponse<ReservationV1Dto.ReservationResponse> checkOut(
        @LoginUser User user, @PathVariable Long reservationId) {
        return ApiResponse.success(ReservationV1Dto.ReservationResponse.from(
            reservationFacade.checkOut(user.getId(), reservationId)));
    }

    @GetMapping
    @Override
    public ApiResponse<List<ReservationV1Dto.ReservationResponse>> getMyReservations(@LoginUser User user) {
        return ApiResponse.success(reservationFacade.getMyReservations(user.getId()).stream()
            .map(ReservationV1Dto.ReservationResponse::from)
            .toList());
    }
}
