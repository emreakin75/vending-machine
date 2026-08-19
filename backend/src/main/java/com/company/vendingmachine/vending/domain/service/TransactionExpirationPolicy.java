package com.company.vendingmachine.vending.domain.service;

import com.company.vendingmachine.vending.domain.model.VendingTransaction;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public final class TransactionExpirationPolicy {

    private final Duration timeout;

    public TransactionExpirationPolicy(Duration timeout) {
        Objects.requireNonNull(timeout, "Transaction timeout cannot be null");
        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("Transaction timeout must be positive");
        }
        this.timeout = timeout;
    }

    public boolean isExpired(VendingTransaction transaction, Instant now) {
        Objects.requireNonNull(transaction, "Transaction cannot be null");
        Objects.requireNonNull(now, "Current time cannot be null");
        return !now.isBefore(transaction.startedAt().plus(timeout));
    }

    public Duration timeout() {
        return timeout;
    }
}
