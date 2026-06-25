package com.stay.domain.inventory;

import com.stay.domain.shared.DateRange;

import java.time.LocalDate;
import java.util.List;

public interface DailyRoomInventoryRepository {
    DailyRoomInventory save(DailyRoomInventory inventory);

    /** 기간 내 숙박일 재고 행 조회 (stayDate 오름차순). */
    List<DailyRoomInventory> findForStay(Long roomTypeId, DateRange period);

    /** 비관적 락(SELECT FOR UPDATE)으로 기간 내 재고 행 조회 (stayDate 오름차순, 데드락 회피). */
    List<DailyRoomInventory> findForStayWithLock(Long roomTypeId, DateRange period);

    /** 잔여>0이면 1 차감하는 원자적 조건부 UPDATE. 영향 행 수를 반환한다 (0이면 매진). */
    int tryDeduct(Long roomTypeId, LocalDate stayDate);

    /** 잔여<총재고면 1 복원하는 원자적 조건부 UPDATE. 영향 행 수를 반환한다 (0이면 총재고 도달). */
    int tryRestock(Long roomTypeId, LocalDate stayDate);
}
