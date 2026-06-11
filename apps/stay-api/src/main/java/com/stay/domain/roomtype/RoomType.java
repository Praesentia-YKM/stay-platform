package com.stay.domain.roomtype;

import com.stay.domain.BaseEntity;
import com.stay.domain.shared.Money;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;

/**
 * 객실타입 — 판매·재고의 기본 단위 (개별 물리 객실이 아니라 동질 객실의 묶음).
 * Property 와는 ID 약참조.
 */
@Entity
@Table(name = "room_type")
@Getter
public class RoomType extends BaseEntity {

    @Column(name = "property_id", nullable = false)
    private Long propertyId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "standard_capacity", nullable = false)
    private int standardCapacity;

    @Column(name = "max_capacity", nullable = false)
    private int maxCapacity;

    /** 기준 요금 — 일자별 요금(DailyRoomRate)의 폴백/표시용. 실제 청구는 일자별 요금을 따른다 (BR-4). */
    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "base_price", nullable = false))
    private Money basePrice;

    protected RoomType() {}

    public RoomType(Long propertyId, String name, int standardCapacity, int maxCapacity, Money basePrice) {
        if (propertyId == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "숙소 ID가 필요합니다.");
        }
        if (name == null || name.isBlank()) {
            throw new CoreException(ErrorType.BAD_REQUEST, "객실타입명은 비어있을 수 없습니다.");
        }
        if (standardCapacity < 1) {
            throw new CoreException(ErrorType.BAD_REQUEST, "기준 인원은 1명 이상이어야 합니다.");
        }
        if (maxCapacity < standardCapacity) {
            throw new CoreException(ErrorType.BAD_REQUEST, "최대 인원은 기준 인원보다 작을 수 없습니다.");
        }
        if (basePrice == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "기준 요금이 필요합니다.");
        }

        this.propertyId = propertyId;
        this.name = name;
        this.standardCapacity = standardCapacity;
        this.maxCapacity = maxCapacity;
        this.basePrice = basePrice;
    }

    /** 요청 인원이 수용 범위를 벗어나면 예약 실패 (AC-3.2). */
    public void validateOccupancy(int numGuests) {
        if (numGuests < 1) {
            throw new CoreException(ErrorType.BAD_REQUEST, "투숙 인원은 1명 이상이어야 합니다.");
        }
        if (numGuests > maxCapacity) {
            throw new CoreException(ErrorType.BAD_REQUEST,
                "최대 인원(" + maxCapacity + "명)을 초과할 수 없습니다.");
        }
    }

    /** 예외 없이 수용 가능 여부만 판단 — 상세 조회의 available 플래그용. */
    public boolean canAccommodate(int numGuests) {
        return numGuests >= 1 && numGuests <= maxCapacity;
    }
}
