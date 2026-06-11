package com.stay.application.reservation;

import com.stay.domain.inventory.InventoryService;
import com.stay.domain.rate.DailyRoomRate;
import com.stay.domain.rate.RateService;
import com.stay.domain.rate.StayPriceCalculator;
import com.stay.domain.reservation.Reservation;
import com.stay.domain.reservation.ReservationService;
import com.stay.domain.roomtype.RoomType;
import com.stay.domain.roomtype.RoomTypeService;
import com.stay.domain.shared.DateRange;
import com.stay.domain.shared.Money;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * 예약 유스케이스 orchestration. 도메인 규칙은 전부 도메인 객체/서비스에 위임하고,
 * 여기서는 협력 순서와 트랜잭션 경계만 책임진다.
 */
@RequiredArgsConstructor
@Component
public class ReservationFacade {

    private final RoomTypeService roomTypeService;
    private final RateService rateService;
    private final StayPriceCalculator stayPriceCalculator;
    private final InventoryService inventoryService;
    private final ReservationService reservationService;

    /**
     * 예약 생성 — 인원 검증 → 요금 합산 → 재고 선점 → PENDING 예약.
     * 단일 트랜잭션: 어느 단계든 실패하면 전체 롤백 (BR-3 부분 예약 없음).
     */
    @Transactional
    public ReservationInfo reserve(ReservationCommand.Reserve command) {
        DateRange period = command.period();

        RoomType roomType = roomTypeService.getRoomType(command.roomTypeId());
        roomType.validateOccupancy(command.numGuests());

        List<DailyRoomRate> rates = rateService.getRatesForStay(roomType.getId(), period);
        Money totalPrice = stayPriceCalculator.calculateTotal(period, rates);

        inventoryService.deductForStay(roomType.getId(), period);

        Reservation reservation = reservationService.createPending(
            command.memberId(), roomType.getId(), period,
            command.numGuests(), totalPrice, LocalDate.now());
        return ReservationInfo.from(reservation);
    }

    /** 결제 성공 → CONFIRMED (AC-4.1). PG 연동은 범위 밖 — API 트리거로 시뮬레이션. */
    @Transactional
    public ReservationInfo confirm(Long memberId, Long reservationId) {
        return ReservationInfo.from(reservationService.confirm(memberId, reservationId));
    }

    /** 취소 — 상태 전이 후 점유했던 모든 숙박일의 재고 복원 (AC-5.2 보상). */
    @Transactional
    public ReservationInfo cancel(Long memberId, Long reservationId) {
        Reservation reservation = reservationService.cancel(memberId, reservationId);
        inventoryService.restoreForStay(reservation.getRoomTypeId(), reservation.getPeriod());
        return ReservationInfo.from(reservation);
    }

    @Transactional
    public ReservationInfo checkIn(Long memberId, Long reservationId) {
        return ReservationInfo.from(reservationService.checkIn(memberId, reservationId));
    }

    @Transactional
    public ReservationInfo checkOut(Long memberId, Long reservationId) {
        return ReservationInfo.from(reservationService.checkOut(memberId, reservationId));
    }

    @Transactional(readOnly = true)
    public List<ReservationInfo> getMyReservations(Long memberId) {
        return reservationService.getReservations(memberId).stream()
            .map(ReservationInfo::from)
            .toList();
    }
}
