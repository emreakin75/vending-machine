package com.company.vendingmachine.vending.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.Objects;
import java.util.UUID;

@Embeddable
class SlotJpaEmbeddable {

    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "slot_code", nullable = false, length = 20)
    private String slotCode;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    protected SlotJpaEmbeddable() {
    }

    SlotJpaEmbeddable(UUID id, String slotCode, UUID productId, int quantity) {
        this.id = id;
        this.slotCode = slotCode;
        this.productId = productId;
        this.quantity = quantity;
    }

    UUID id() {
        return id;
    }

    String slotCode() {
        return slotCode;
    }

    UUID productId() {
        return productId;
    }

    int quantity() {
        return quantity;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof SlotJpaEmbeddable slot && Objects.equals(id, slot.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
