package com.stay.domain.inventory;

import com.stay.domain.shared.DateRange;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;

import java.time.LocalDate;
import java.util.List;

/**
 * 기간 단위 재고 차감/복원의 동시성 제어 계약. 한 구현 = 한 전략(비관/낙관/원자).
 * 차감 성공/실패 판단의 단일 출처는 도메인(DailyRoomInventory)이다 (BR-1) —
 * 구현은 잠금/조건부 UPDATE 등 동시성 메커니즘만 더한다.
 */
public interface InventoryWriter {

    void deductForStay(Long roomTypeId, DateRange period);

    void restockForStay(Long roomTypeId, DateRange period);

    /** 박 수만큼 재고 행이 존재해야 한다 — 판매가 열리지 않은 날짜가 끼면 전체 실패. */
    default void validateCoverage(List<DailyRoomInventory> inventories, DateRange period) {
        if (inventories.size() != period.nights()) {
            throw new CoreException(ErrorType.NOT_FOUND, "판매가 열리지 않은 날짜가 포함되어 있습니다.");
        }
    }

    /** 하루라도 매진이면 CONFLICT — 선검증으로 부분 차감을 막는다 (BR-2). */
    default void validateNoneSoldOut(List<DailyRoomInventory> inventories) {
        List<java.time.LocalDate> soldOutDates = inventories.stream()
            .filter(inventory -> !inventory.isAvailable())
            .map(DailyRoomInventory::getStayDate)
            .toList();
        if (!soldOutDates.isEmpty()) {
            throw new CoreException(ErrorType.CONFLICT, "매진된 날짜가 포함되어 있습니다: " + soldOutDates);
        }
    }
}
