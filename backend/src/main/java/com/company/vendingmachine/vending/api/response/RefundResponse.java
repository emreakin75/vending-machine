package com.company.vendingmachine.vending.api.response;

import com.company.vendingmachine.vending.domain.model.RefundResult;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RefundResponse(
        UUID transactionId,
        MoneyResponse total,
        List<Integer> returnedDenominations,
        Instant refundedAt) {

    public static RefundResponse from(RefundResult result) {
        return new RefundResponse(
                result.transactionId().value(),
                MoneyResponse.from(result.returnedMoney().total()),
                result.returnedMoney().denominations().stream()
                        .map(denomination -> denomination.value())
                        .toList(),
                result.refundedAt());
    }
}
