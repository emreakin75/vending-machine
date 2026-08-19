package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.shared.domain.model.Money;

import java.time.Instant;
import java.util.Objects;

public record PurchaseResult(
        TransactionId transactionId,
        ProductId productId,
        String productName,
        SlotCode slotCode,
        Money unitPrice,
        Change change,
        Instant completedAt) {

    public PurchaseResult {
        Objects.requireNonNull(transactionId, "Transaction id cannot be null");
        Objects.requireNonNull(productId, "Product id cannot be null");
        if (productName == null || productName.isBlank()) {
            throw new IllegalArgumentException("Product name cannot be blank");
        }
        Objects.requireNonNull(slotCode, "Slot code cannot be null");
        Objects.requireNonNull(unitPrice, "Unit price cannot be null");
        Objects.requireNonNull(change, "Change cannot be null");
        Objects.requireNonNull(completedAt, "Completion time cannot be null");
    }
}
