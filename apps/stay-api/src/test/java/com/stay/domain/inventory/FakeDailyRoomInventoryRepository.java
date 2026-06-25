package com.stay.domain.inventory;

import com.stay.domain.shared.DateRange;
import com.stay.support.fixture.EntityIdSupport;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** 인메모리 Fake. */
public class FakeDailyRoomInventoryRepository implements DailyRoomInventoryRepository {

    private final List<DailyRoomInventory> store = new ArrayList<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public DailyRoomInventory save(DailyRoomInventory inventory) {
        EntityIdSupport.withId(inventory, sequence.incrementAndGet());
        store.add(inventory);
        return inventory;
    }

    @Override
    public List<DailyRoomInventory> findForStay(Long roomTypeId, DateRange period) {
        return store.stream()
            .filter(inventory -> inventory.getRoomTypeId().equals(roomTypeId))
            .filter(inventory -> !inventory.getStayDate().isBefore(period.checkIn())
                && inventory.getStayDate().isBefore(period.checkOut()))
            .sorted(Comparator.comparing(DailyRoomInventory::getStayDate))
            .toList();
    }

    /** 인메모리 Fake에는 행 락이 없으므로 일반 조회와 동일하게 동작한다. */
    @Override
    public List<DailyRoomInventory> findForStayWithLock(Long roomTypeId, DateRange period) {
        return findForStay(roomTypeId, period);
    }

    @Override
    public int tryDeduct(Long roomTypeId, LocalDate stayDate) {
        return findRow(roomTypeId, stayDate)
            .filter(DailyRoomInventory::isAvailable)
            .map(inventory -> { inventory.deduct(); return 1; })
            .orElse(0);
    }

    @Override
    public int tryRestock(Long roomTypeId, LocalDate stayDate) {
        return findRow(roomTypeId, stayDate)
            .filter(inventory -> inventory.getAvailableCount() < inventory.getTotalCount())
            .map(inventory -> { inventory.restock(); return 1; })
            .orElse(0);
    }

    private Optional<DailyRoomInventory> findRow(Long roomTypeId, LocalDate stayDate) {
        return store.stream()
            .filter(inventory -> inventory.getRoomTypeId().equals(roomTypeId))
            .filter(inventory -> inventory.getStayDate().equals(stayDate))
            .findFirst();
    }
}
