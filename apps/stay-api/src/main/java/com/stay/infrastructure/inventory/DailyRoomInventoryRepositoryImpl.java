package com.stay.infrastructure.inventory;

import com.stay.domain.inventory.DailyRoomInventory;
import com.stay.domain.inventory.DailyRoomInventoryRepository;
import com.stay.domain.shared.DateRange;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@RequiredArgsConstructor
@Component
public class DailyRoomInventoryRepositoryImpl implements DailyRoomInventoryRepository {

    private final DailyRoomInventoryJpaRepository inventoryJpaRepository;

    @Override
    public DailyRoomInventory save(DailyRoomInventory inventory) {
        return inventoryJpaRepository.save(inventory);
    }

    @Override
    public List<DailyRoomInventory> findForStay(Long roomTypeId, DateRange period) {
        return inventoryJpaRepository.findForStay(roomTypeId, period.checkIn(), period.checkOut());
    }
}
