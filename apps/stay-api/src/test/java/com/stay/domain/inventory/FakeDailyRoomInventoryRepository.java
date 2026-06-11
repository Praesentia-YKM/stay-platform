package com.stay.domain.inventory;

import com.stay.domain.shared.DateRange;
import com.stay.support.fixture.EntityIdSupport;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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
}
