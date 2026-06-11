package com.stay.interfaces.api.reservation;

import com.stay.domain.user.User;
import com.stay.interfaces.api.ApiResponse;
import com.stay.interfaces.api.auth.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

@Tag(name = "Reservation V1 API", description = "예약")
public interface ReservationV1ApiSpec {

    @Operation(summary = "예약 생성", description = "재고 선점 후 PENDING 상태로 생성")
    ApiResponse<ReservationV1Dto.ReservationResponse> reserve(
        @LoginUser User user, ReservationV1Dto.ReserveRequest request);

    @Operation(summary = "예약 확정", description = "결제 성공 시뮬레이션 — PENDING → CONFIRMED")
    ApiResponse<ReservationV1Dto.ReservationResponse> confirm(@LoginUser User user, Long reservationId);

    @Operation(summary = "예약 취소", description = "PENDING/CONFIRMED → CANCELLED + 재고 복원")
    ApiResponse<ReservationV1Dto.ReservationResponse> cancel(@LoginUser User user, Long reservationId);

    @Operation(summary = "체크인", description = "CONFIRMED → CHECKED_IN")
    ApiResponse<ReservationV1Dto.ReservationResponse> checkIn(@LoginUser User user, Long reservationId);

    @Operation(summary = "체크아웃", description = "CHECKED_IN → CHECKED_OUT")
    ApiResponse<ReservationV1Dto.ReservationResponse> checkOut(@LoginUser User user, Long reservationId);

    @Operation(summary = "내 예약 목록", description = "최신순")
    ApiResponse<List<ReservationV1Dto.ReservationResponse>> getMyReservations(@LoginUser User user);
}
