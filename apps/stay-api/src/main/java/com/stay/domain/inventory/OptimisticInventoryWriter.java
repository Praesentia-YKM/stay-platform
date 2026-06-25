package com.stay.domain.inventory;

import com.stay.domain.shared.DateRange;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 낙관적 락(@Version) 전략. 일반 조회 후 선검증·차감하고, 커밋 시점의 version 충돌은
 * 삼키지 않고 그대로 전파한다 — 재시도는 트랜잭션 밖 ReserveRetryExecutor가 담당한다 (D3').
 */
@RequiredArgsConstructor
@Component
public class OptimisticInventoryWriter implements InventoryWriter {

    private final DailyRoomInventoryRepository inventoryRepository;

    @Override
    public void deductForStay(Long roomTypeId, DateRange period) {
        List<DailyRoomInventory> inventories = inventoryRepository.findForStay(roomTypeId, period);
        validateCoverage(inventories, period);
        validateNoneSoldOut(inventories);
        inventories.forEach(DailyRoomInventory::deduct);
    }

    @Override
    public void restockForStay(Long roomTypeId, DateRange period) {
        List<DailyRoomInventory> inventories = inventoryRepository.findForStay(roomTypeId, period);
        validateCoverage(inventories, period);
        inventories.forEach(DailyRoomInventory::restock);
    }
}
