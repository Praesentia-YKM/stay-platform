package com.stay.domain.rate;

import com.stay.domain.BaseEntity;
import com.stay.domain.shared.Money;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;

import java.time.LocalDate;

/**
 * (객실타입 × 숙박일) 단위 판매 요금. 재고(DailyRoomInventory)와 같은 그레인이지만
 * 수명주기·접근 패턴이 달라 별도 도메인으로 분리한다 (트레이드오프 문서 §1).
 */
@Entity
@Table(
    name = "daily_room_rate",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_rate_roomtype_date", columnNames = {"room_type_id", "stay_date"})
)
@Getter
public class DailyRoomRate extends BaseEntity {

    @Column(name = "room_type_id", nullable = false)
    private Long roomTypeId;

    @Column(name = "stay_date", nullable = false)
    private LocalDate stayDate;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "price", nullable = false))
    private Money price;

    protected DailyRoomRate() {}

    public DailyRoomRate(Long roomTypeId, LocalDate stayDate, Money price) {
        if (roomTypeId == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "객실타입 ID가 필요합니다.");
        }
        if (stayDate == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "숙박일이 필요합니다.");
        }
        if (price == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "요금이 필요합니다.");
        }

        this.roomTypeId = roomTypeId;
        this.stayDate = stayDate;
        this.price = price;
    }
}
