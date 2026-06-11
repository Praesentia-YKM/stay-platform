package com.stay.domain.inventory;

import com.stay.domain.shared.DateRange;

import java.util.List;

public interface DailyRoomInventoryRepository {
    DailyRoomInventory save(DailyRoomInventory inventory);

    /** 기간 내 숙박일 재고 행 조회 (stayDate 오름차순). */
    List<DailyRoomInventory> findForStay(Long roomTypeId, DateRange period);
}
