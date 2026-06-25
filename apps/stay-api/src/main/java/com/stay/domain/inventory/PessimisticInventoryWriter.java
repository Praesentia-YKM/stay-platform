package com.stay.domain.inventory;

import com.stay.domain.shared.DateRange;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 비관적 락(SELECT FOR UPDATE) 전략. 차감 대상 행을 stayDate 오름차순으로 잠가 데드락을 피하고,
 * 락 보유 동안 다른 트랜잭션의 동일 행 차감을 봉쇄해 oversell을 막는다 (AC-1). 다른 날짜는 비블로킹 (AC-5).
 */
@Primary
@RequiredArgsConstructor
@Component
public class PessimisticInventoryWriter implements InventoryWriter {

    private final DailyRoomInventoryRepository inventoryRepository;

    @Override
    public void deductForStay(Long roomTypeId, DateRange period) {
        List<DailyRoomInventory> inventories = inventoryRepository.findForStayWithLock(roomTypeId, period);
        validateCoverage(inventories, period);
        validateNoneSoldOut(inventories);
        inventories.forEach(DailyRoomInventory::deduct);
    }

    @Override
    public void restockForStay(Long roomTypeId, DateRange period) {
        List<DailyRoomInventory> inventories = inventoryRepository.findForStayWithLock(roomTypeId, period);
        validateCoverage(inventories, period);
        inventories.forEach(DailyRoomInventory::restock);
    }
}
