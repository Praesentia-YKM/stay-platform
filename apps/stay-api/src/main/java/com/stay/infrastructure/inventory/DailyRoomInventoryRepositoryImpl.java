package com.stay.infrastructure.inventory;

import com.stay.domain.inventory.DailyRoomInventory;
import com.stay.domain.inventory.DailyRoomInventoryRepository;
import com.stay.domain.shared.DateRange;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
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

    @Override
    public List<DailyRoomInventory> findForStayWithLock(Long roomTypeId, DateRange period) {
        return inventoryJpaRepository.findForStayWithLock(roomTypeId, period.checkIn(), period.checkOut());
    }

    @Override
    public int tryDeduct(Long roomTypeId, LocalDate stayDate) {
        return inventoryJpaRepository.tryDeduct(roomTypeId, stayDate);
    }

    @Override
    public int tryRestock(Long roomTypeId, LocalDate stayDate) {
        return inventoryJpaRepository.tryRestock(roomTypeId, stayDate);
    }
}
