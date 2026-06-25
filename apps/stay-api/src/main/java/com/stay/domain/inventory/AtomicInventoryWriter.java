package com.stay.domain.inventory;

import com.stay.domain.shared.DateRange;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * 원자적 조건부 UPDATE 전략. 잔여>0을 WHERE에 박은 UPDATE로 조회~차감 갭 없이 차감해 oversell을 막는다 (AC-1).
 * 영향 행이 0이면(=매진) 즉시 CONFLICT로 트랜잭션 전체를 롤백해 다일자 원자성을 지킨다 (AC-4).
 * 차감 판정을 DB 조건절에 위임하므로 도메인 deduct()를 거치지 않는다 (BR-1 긴장, D2) — 규칙의 SSOT는 단위테스트가 보존하고,
 * 여기서는 도메인과 동일한 CoreException(CONFLICT) 계약만 일치시킨다.
 */
@RequiredArgsConstructor
@Component
public class AtomicInventoryWriter implements InventoryWriter {

    private final DailyRoomInventoryRepository inventoryRepository;

    @Override
    public void deductForStay(Long roomTypeId, DateRange period) {
        List<DailyRoomInventory> inventories = inventoryRepository.findForStay(roomTypeId, period);
        validateCoverage(inventories, period);
        validateNoneSoldOut(inventories);

        for (LocalDate stayDate : period.stayDates()) {
            if (inventoryRepository.tryDeduct(roomTypeId, stayDate) == 0) {
                throw new CoreException(ErrorType.CONFLICT, "잔여 객실이 없습니다: " + stayDate);
            }
        }
    }

    @Override
    public void restockForStay(Long roomTypeId, DateRange period) {
        List<DailyRoomInventory> inventories = inventoryRepository.findForStay(roomTypeId, period);
        validateCoverage(inventories, period);

        for (LocalDate stayDate : period.stayDates()) {
            if (inventoryRepository.tryRestock(roomTypeId, stayDate) == 0) {
                throw new CoreException(ErrorType.CONFLICT, "복원이 총 재고를 초과할 수 없습니다: " + stayDate);
            }
        }
    }
}
