package com.stay.domain.inventory;

/** 재고 차감 동시성 제어 전략 식별자 — 한 전략 = 한 InventoryWriter 구현. */
public enum InventoryConcurrencyStrategy {
    PESSIMISTIC,
    OPTIMISTIC,
    ATOMIC
}
