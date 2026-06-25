package com.stay.domain.inventory;

import com.stay.domain.shared.DateRange;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 일자별 재고의 기간 단위 차감/복원을 다루는 도메인 서비스.
 * 차감/복원의 동시성 제어는 주입된 InventoryWriter 전략에 위임한다 (D1) —
 * 차감 성공/실패 판단의 단일 출처는 도메인(DailyRoomInventory)이다 (BR-1).
 */
@RequiredArgsConstructor
@Component
public class InventoryService {

    private final DailyRoomInventoryRepository inventoryRepository;
    private final InventoryWriter inventoryWriter;

    @Transactional
    public void deductForStay(Long roomTypeId, DateRange period) {
        inventoryWriter.deductForStay(roomTypeId, period);
    }

    @Transactional
    public void restoreForStay(Long roomTypeId, DateRange period) {
        inventoryWriter.restockForStay(roomTypeId, period);
    }

    /** 기간 내 모든 숙박일에 잔여 재고가 있는지 (AC-1.1 / AC-1.3). */
    @Transactional(readOnly = true)
    public boolean isAvailable(Long roomTypeId, DateRange period) {
        List<DailyRoomInventory> inventories = inventoryRepository.findForStay(roomTypeId, period);
        return inventories.size() == period.nights()
            && inventories.stream().allMatch(DailyRoomInventory::isAvailable);
    }
}
