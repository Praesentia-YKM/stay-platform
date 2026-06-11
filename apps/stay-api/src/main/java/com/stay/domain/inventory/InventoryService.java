package com.stay.domain.inventory;

import com.stay.domain.shared.DateRange;
import com.stay.support.error.CoreException;
import com.stay.support.error.ErrorType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * 일자별 재고의 기간 단위 차감/복원을 다루는 도메인 서비스.
 * 차감은 [조회 → 커버리지 검증 → 전 일자 선검증 → 일괄 차감] 순서 —
 * 선검증 후 차감이므로 부분 차감이 발생하지 않는다 (BR-3 원자성).
 * 동시 요청에 대한 잠금/원자적 UPDATE 등 동시성 제어는 다음 라운드 범위.
 */
@RequiredArgsConstructor
@Component
public class InventoryService {

    private final DailyRoomInventoryRepository inventoryRepository;

    @Transactional
    public void deductForStay(Long roomTypeId, DateRange period) {
        List<DailyRoomInventory> inventories = inventoryRepository.findForStay(roomTypeId, period);
        validateCoverage(inventories, period);

        List<LocalDate> soldOutDates = inventories.stream()
            .filter(inventory -> !inventory.isAvailable())
            .map(DailyRoomInventory::getStayDate)
            .toList();
        if (!soldOutDates.isEmpty()) {
            throw new CoreException(ErrorType.CONFLICT, "매진된 날짜가 포함되어 있습니다: " + soldOutDates);
        }

        inventories.forEach(DailyRoomInventory::deduct);
    }

    @Transactional
    public void restoreForStay(Long roomTypeId, DateRange period) {
        List<DailyRoomInventory> inventories = inventoryRepository.findForStay(roomTypeId, period);
        validateCoverage(inventories, period);
        inventories.forEach(DailyRoomInventory::restore);
    }

    /** 기간 내 모든 숙박일에 잔여 재고가 있는지 (AC-1.1 / AC-1.3). */
    @Transactional(readOnly = true)
    public boolean isAvailable(Long roomTypeId, DateRange period) {
        List<DailyRoomInventory> inventories = inventoryRepository.findForStay(roomTypeId, period);
        return inventories.size() == period.nights()
            && inventories.stream().allMatch(DailyRoomInventory::isAvailable);
    }

    /** 박 수만큼 재고 행이 존재해야 한다 — 판매가 열리지 않은 날짜가 끼면 전체 실패. */
    private void validateCoverage(List<DailyRoomInventory> inventories, DateRange period) {
        if (inventories.size() != period.nights()) {
            throw new CoreException(ErrorType.NOT_FOUND, "판매가 열리지 않은 날짜가 포함되어 있습니다.");
        }
    }
}
