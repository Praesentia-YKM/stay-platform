package com.stay.domain.reservation;

import com.stay.domain.BaseEntity;
import com.stay.domain.shared.DateRange;
import com.stay.domain.shared.Money;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * 예약 — 게스트가 한 객실타입을 특정 기간 점유하기로 한 계약. 상태머신을 가진다.
 * 상태 전이 규칙은 ReservationStatus에 위임하고, 자신은 전이 시점만 통제한다.
 */
@Entity
@Table(
    name = "reservation",
    uniqueConstraints = @UniqueConstraint(name = "uk_reservation_no", columnNames = "reservation_no")
)
@Getter
public class Reservation extends BaseEntity {

    @Column(name = "reservation_no", nullable = false, length = 40)
    private String reservationNo;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "room_type_id", nullable = false)
    private Long roomTypeId;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "checkIn", column = @Column(name = "check_in_date", nullable = false)),
        @AttributeOverride(name = "checkOut", column = @Column(name = "check_out_date", nullable = false))
    })
    private DateRange period;

    @Column(name = "num_guests", nullable = false)
    private int numGuests;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "total_price", nullable = false))
    private Money totalPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    protected Reservation() {}

    private Reservation(String reservationNo, Long memberId, Long roomTypeId,
                        DateRange period, int numGuests, Money totalPrice) {
        this.reservationNo = reservationNo;
        this.memberId = memberId;
        this.roomTypeId = roomTypeId;
        this.period = period;
        this.numGuests = numGuests;
        this.totalPrice = totalPrice;
        this.status = ReservationStatus.PENDING;
    }

    /**
     * 예약 생성 (AC-3.1/3.5). 과거 체크인 금지는 생성 시점 규칙이므로
     * today를 파라미터로 받는다 (시계 의존 없는 단위 테스트 가능).
     */
    public static Reservation create(Long memberId, Long roomTypeId, DateRange period,
                                     int numGuests, Money totalPrice, LocalDate today) {
        if (memberId == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "회원 ID가 필요합니다.");
        }
        if (roomTypeId == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "객실타입 ID가 필요합니다.");
        }
        if (period == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "숙박 기간이 필요합니다.");
        }
        if (totalPrice == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "총 결제금액이 필요합니다.");
        }
        if (today == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "기준 일자가 필요합니다.");
        }
        if (numGuests < 1) {
            throw new CoreException(ErrorType.BAD_REQUEST, "투숙 인원은 1명 이상이어야 합니다.");
        }
        if (period.checkIn().isBefore(today)) {
            throw new CoreException(ErrorType.BAD_REQUEST, "과거 날짜는 예약할 수 없습니다.");
        }
        return new Reservation(generateReservationNo(), memberId, roomTypeId, period, numGuests, totalPrice);
    }

    private static String generateReservationNo() {
        return "RSV-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }

    /** 결제 성공 → CONFIRMED (AC-4.1) */
    public void confirm() {
        transitionTo(ReservationStatus.CONFIRMED, "결제 확정");
    }

    /** 취소 → CANCELLED. PENDING/CONFIRMED에서만 가능 (AC-5.1/5.3). 재고 복원은 상위 레이어 책임. */
    public void cancel() {
        transitionTo(ReservationStatus.CANCELLED, "취소");
    }

    /** 투숙 시작 (AC-6.1) */
    public void checkIn() {
        transitionTo(ReservationStatus.CHECKED_IN, "체크인");
    }

    /** 퇴실 (AC-6.2) */
    public void checkOut() {
        transitionTo(ReservationStatus.CHECKED_OUT, "체크아웃");
    }

    private void transitionTo(ReservationStatus target, String action) {
        if (!status.canTransitionTo(target)) {
            throw new CoreException(ErrorType.CONFLICT,
                action + "할 수 없는 상태입니다: " + status);
        }
        this.status = target;
    }

    /** 점유한 숙박일 — 재고 차감/복원 범위 (AC-5.2). */
    public List<LocalDate> stayDates() {
        return period.stayDates();
    }

    public boolean isOwnedBy(Long memberId) {
        return this.memberId.equals(memberId);
    }
}
