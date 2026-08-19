package com.company.vendingmachine.vending.api.response;

import com.company.vendingmachine.vending.domain.model.PurchaseRecord;

import java.time.Instant;
import java.util.UUID;

public record PurchaseRecordResponse(
        UUID id,
        UUID transactionId,
        UUID machineId,
        UUID productId,
        String productName,
        MoneyResponse unitPrice,
        MoneyResponse changeAmount,
        Instant createdAt) {

    public static PurchaseRecordResponse from(PurchaseRecord purchase) {
        return new PurchaseRecordResponse(
                purchase.id(),
                purchase.transactionId().value(),
                purchase.machineId().value(),
                purchase.productId().value(),
                purchase.productNameSnapshot(),
                MoneyResponse.from(purchase.unitPrice()),
                MoneyResponse.from(purchase.changeAmount()),
                purchase.createdAt());
    }
}
