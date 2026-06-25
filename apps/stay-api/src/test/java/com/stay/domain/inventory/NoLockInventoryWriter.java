package com.stay.domain.inventory;

import com.stay.domain.shared.DateRange;
import jakarta.persistence.EntityManager;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 동시성 제어가 전혀 없는 차감/복원 구현 — 조회~차감 갭에 다른 트랜잭션이 끼면 oversell이 발생한다 (AC-2).
 * round4 이전의 무방비 동작을 재현하기 위한 test 전용 구현이다. 운영 코드에 두지 않는다.
 *
 * 차감은 @Version의 낙관 검사를 우회하는 절대값 네이티브 UPDATE로 수행한다 — 락도 version도 없던
 * 무방비 상태를 재현하기 위함이다 (도메인 deduct()는 dirty-checking 시 version 조건이 붙어 lost update가 막힌다).
 * gap Runnable은 조회와 차감 사이에 끼워 모든 워커가 같은 잔여를 읽은 뒤 차감하도록 경합을 결정론적으로 벌린다 (QE-1).
 */
public class NoLockInventoryWriter implements InventoryWriter {

    private final DailyRoomInventoryRepository inventoryRepository;
    private final EntityManager entityManager;
    private final Runnable gap;

    public NoLockInventoryWriter(DailyRoomInventoryRepository inventoryRepository,
                                 EntityManager entityManager, Runnable gap) {
        this.inventoryRepository = inventoryRepository;
        this.entityManager = entityManager;
        this.gap = gap;
    }

    @Override
    @Transactional
    public void deductForStay(Long roomTypeId, DateRange period) {
        List<DailyRoomInventory> inventories = inventoryRepository.findForStay(roomTypeId, period);
        validateCoverage(inventories, period);
        validateNoneSoldOut(inventories);

        gap.run();

        inventories.forEach(inventory -> writeAbsolute(inventory, inventory.getAvailableCount() - 1));
    }

    @Override
    @Transactional
    public void restockForStay(Long roomTypeId, DateRange period) {
        List<DailyRoomInventory> inventories = inventoryRepository.findForStay(roomTypeId, period);
        validateCoverage(inventories, period);
        inventories.forEach(inventory -> writeAbsolute(inventory, inventory.getAvailableCount() + 1));
    }

    /** version 검사 없이 잔여를 절대값으로 덮어쓴다 (무방비 동작 재현). */
    private void writeAbsolute(DailyRoomInventory inventory, int newAvailable) {
        entityManager.createQuery("""
                update DailyRoomInventory i set i.availableCount = :value
                where i.id = :id
                """)
            .setParameter("value", newAvailable)
            .setParameter("id", inventory.getId())
            .executeUpdate();
    }
}
