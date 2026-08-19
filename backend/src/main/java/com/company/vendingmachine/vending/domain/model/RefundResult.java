package com.company.vendingmachine.vending.domain.model;

import java.time.Instant;
import java.util.Objects;

public record RefundResult(TransactionId transactionId, ReturnedMoney returnedMoney, Instant refundedAt) {

    public RefundResult {
        Objects.requireNonNull(transactionId, "Transaction id cannot be null");
        Objects.requireNonNull(returnedMoney, "Returned money cannot be null");
        Objects.requireNonNull(refundedAt, "Refund time cannot be null");
    }
}
