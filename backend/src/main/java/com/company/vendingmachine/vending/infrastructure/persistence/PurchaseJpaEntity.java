package com.company.vendingmachine.vending.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "purchase")
class PurchaseJpaEntity {

    @Id
    private UUID id;

    @Column(name = "transaction_id", nullable = false, unique = true)
    private UUID transactionId;

    @Column(name = "machine_id", nullable = false)
    private UUID machineId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "product_name_snapshot", nullable = false, length = 120)
    private String productNameSnapshot;

    @Column(name = "unit_price", nullable = false)
    private long unitPrice;

    @Column(name = "change_amount", nullable = false)
    private long changeAmount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PurchaseJpaEntity() {
    }

    PurchaseJpaEntity(
            UUID id,
            UUID transactionId,
            UUID machineId,
            UUID productId,
            String productNameSnapshot,
            long unitPrice,
            long changeAmount,
            Instant createdAt) {
        this.id = id;
        this.transactionId = transactionId;
        this.machineId = machineId;
        this.productId = productId;
        this.productNameSnapshot = productNameSnapshot;
        this.unitPrice = unitPrice;
        this.changeAmount = changeAmount;
        this.createdAt = createdAt;
    }

    UUID id() {
        return id;
    }

    UUID transactionId() {
        return transactionId;
    }

    UUID machineId() {
        return machineId;
    }

    UUID productId() {
        return productId;
    }

    String productNameSnapshot() {
        return productNameSnapshot;
    }

    long unitPrice() {
        return unitPrice;
    }

    long changeAmount() {
        return changeAmount;
    }

    Instant createdAt() {
        return createdAt;
    }
}
