package com.stay.domain.inventory;

import com.stay.domain.BaseEntity;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;

import java.time.LocalDate;

/**
 * (객실타입 × 숙박일) 단위 재고. 동시성 제어의 최소 단위(행 락)이며 독립 애그리거트.
 * 재고 수량을 가진 자가 차감·복원·검증의 주인이다 (BR-2).
 */
@Entity
@Table(
    name = "daily_room_inventory",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_inventory_roomtype_date", columnNames = {"room_type_id", "stay_date"})
)
@Getter
public class DailyRoomInventory extends BaseEntity {

    @Column(name = "room_type_id", nullable = false)
    private Long roomTypeId;

    @Column(name = "stay_date", nullable = false)
    private LocalDate stayDate;

    @Column(name = "total_count", nullable = false)
    private int totalCount;

    @Column(name = "available_count", nullable = false)
    private int availableCount;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected DailyRoomInventory() {}

    public DailyRoomInventory(Long roomTypeId, LocalDate stayDate, int totalCount) {
        if (roomTypeId == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "객실타입 ID가 필요합니다.");
        }
        if (stayDate == null) {
            throw new CoreException(ErrorType.BAD_REQUEST, "숙박일이 필요합니다.");
        }
        if (totalCount < 1) {
            throw new CoreException(ErrorType.BAD_REQUEST, "총 재고는 1개 이상이어야 합니다.");
        }

        this.roomTypeId = roomTypeId;
        this.stayDate = stayDate;
        this.totalCount = totalCount;
        this.availableCount = totalCount;
    }

    public boolean isAvailable() {
        return availableCount > 0;
    }

    /** 재고 1 차감. 잔여 0에서의 차감은 더블부킹이므로 거부한다 (BR-2). */
    public void deduct() {
        if (availableCount == 0) {
            throw new CoreException(ErrorType.CONFLICT, "잔여 객실이 없습니다: " + stayDate);
        }
        this.availableCount--;
    }

    /** 재고 1 복원. 총 재고 초과 복원은 정합 붕괴이므로 거부한다. */
    public void restock() {
        if (availableCount >= totalCount) {
            throw new CoreException(ErrorType.CONFLICT, "복원이 총 재고를 초과할 수 없습니다: " + stayDate);
        }
        this.availableCount++;
    }
}
