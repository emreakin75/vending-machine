package com.company.vendingmachine.vending.api.response;

import com.company.vendingmachine.vending.domain.model.PurchaseResult;

import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public record PurchaseResponse(
        UUID transactionId,
        UUID productId,
        String productName,
        String slotCode,
        MoneyResponse unitPrice,
        MoneyResponse changeTotal,
        Map<Integer, Integer> change,
        Instant completedAt) {

    public static PurchaseResponse from(PurchaseResult result) {
        TreeMap<Integer, Integer> change = new TreeMap<>();
        result.change().quantities().forEach((denomination, quantity) ->
                change.put(denomination.value(), quantity));
        return new PurchaseResponse(
                result.transactionId().value(),
                result.productId().value(),
                result.productName(),
                result.slotCode().value(),
                MoneyResponse.from(result.unitPrice()),
                MoneyResponse.from(result.change().total()),
                Map.copyOf(change),
                result.completedAt());
    }
}
