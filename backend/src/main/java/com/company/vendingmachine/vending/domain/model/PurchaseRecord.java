package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.shared.domain.model.Money;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record PurchaseRecord(
        UUID id,
        TransactionId transactionId,
        MachineId machineId,
        ProductId productId,
        String productNameSnapshot,
        Money unitPrice,
        Money changeAmount,
        Instant createdAt) {

    public PurchaseRecord {
        Objects.requireNonNull(id, "Purchase id cannot be null");
        Objects.requireNonNull(transactionId, "Transaction id cannot be null");
        Objects.requireNonNull(machineId, "Machine id cannot be null");
        Objects.requireNonNull(productId, "Product id cannot be null");
        if (productNameSnapshot == null || productNameSnapshot.isBlank()) {
            throw new IllegalArgumentException("Product name snapshot cannot be blank");
        }
        Objects.requireNonNull(unitPrice, "Unit price cannot be null");
        Objects.requireNonNull(changeAmount, "Change amount cannot be null");
        Objects.requireNonNull(createdAt, "Purchase creation time cannot be null");
    }

    public static PurchaseRecord from(UUID purchaseId, MachineId machineId, PurchaseResult result) {
        return new PurchaseRecord(
                purchaseId,
                result.transactionId(),
                machineId,
                result.productId(),
                result.productName(),
                result.unitPrice(),
                result.change().total(),
                result.completedAt());
    }
}
