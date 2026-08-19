package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.product.domain.model.ProductId;

import java.util.Objects;

public record SlotSnapshot(SlotId id, SlotCode code, ProductId productId, int quantity) {

    public SlotSnapshot {
        Objects.requireNonNull(id, "Slot id cannot be null");
        Objects.requireNonNull(code, "Slot code cannot be null");
        Objects.requireNonNull(productId, "Product id cannot be null");
        if (quantity < 0) {
            throw new IllegalArgumentException("Slot quantity cannot be negative");
        }
    }
}
