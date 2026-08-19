package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.product.domain.model.ProductId;

import java.util.Objects;

/**
 * Machine-owned inventory for one product position.
 */
public final class Slot {

    private final SlotId id;
    private final SlotCode code;
    private final ProductId productId;
    private int quantity;

    Slot(SlotId id, SlotCode code, ProductId productId, int quantity) {
        this.id = Objects.requireNonNull(id, "Slot id cannot be null");
        this.code = Objects.requireNonNull(code, "Slot code cannot be null");
        this.productId = Objects.requireNonNull(productId, "Product id cannot be null");
        if (quantity < 0) {
            throw new IllegalArgumentException("Slot quantity cannot be negative");
        }
        this.quantity = quantity;
    }

    void refill(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Refill amount must be positive");
        }
        quantity = Math.addExact(quantity, amount);
    }

    void decreaseStock() {
        if (!isAvailable()) {
            throw new IllegalStateException("Slot is out of stock: " + code);
        }
        quantity--;
    }

    public boolean isAvailable() {
        return quantity > 0;
    }

    public SlotId id() {
        return id;
    }

    public SlotCode code() {
        return code;
    }

    public ProductId productId() {
        return productId;
    }

    public int quantity() {
        return quantity;
    }
}
