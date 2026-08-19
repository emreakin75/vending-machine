package com.company.vendingmachine.vending.domain.model;

import java.time.Instant;
import java.util.Objects;

public record ExpirationResult(TransactionId transactionId, ReturnedMoney returnedMoney, Instant expiredAt) {

    public ExpirationResult {
        Objects.requireNonNull(transactionId, "Transaction id cannot be null");
        Objects.requireNonNull(returnedMoney, "Returned money cannot be null");
        Objects.requireNonNull(expiredAt, "Expiration time cannot be null");
    }
}
