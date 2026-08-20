package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.product.domain.model.ProductId;

import java.util.Objects;

/**
 * Machine-owned inventory for one product position.
 */
public final class Slot {

    private final SlotId id;
    private final SlotCode code;
    private ProductId productId;
    private int quantity;

    Slot(SlotId id, SlotCode code, ProductId productId, int quantity) {
        this.id = Objects.requireNonNull(id, "Slot id cannot be null");
        this.code = Objects.requireNonNull(code, "Slot code cannot be null");
        this.productId = productId;
        if (quantity < 0) {
            throw new IllegalArgumentException("Slot quantity cannot be negative");
        }
        if (productId == null && quantity != 0) {
            throw new IllegalArgumentException("Empty slot quantity must be zero");
        }
        this.quantity = quantity;
    }

    void refill(int amount) {
        if (productId == null) {
            throw new IllegalStateException("Cannot refill an empty slot: " + code);
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("Refill amount must be positive");
        }
        quantity = Math.addExact(quantity, amount);
    }

    void assignProduct(ProductId productId, int quantity) {
        ProductId assignedProductId = Objects.requireNonNull(productId, "Product id cannot be null");
        if (quantity < 0) {
            throw new IllegalArgumentException("Slot quantity cannot be negative");
        }
        this.productId = assignedProductId;
        this.quantity = quantity;
    }

    void clearProduct() {
        productId = null;
        quantity = 0;
    }

    void decreaseStock() {
        if (!isAvailable()) {
            throw new IllegalStateException("Slot is out of stock: " + code);
        }
        quantity--;
    }

    public boolean isAvailable() {
        return productId != null && quantity > 0;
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

    public boolean hasProduct() {
        return productId != null;
    }

    public int quantity() {
        return quantity;
    }
}
