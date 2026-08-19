package com.company.vendingmachine.vending.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record TransactionSnapshot(
        TransactionId id,
        TransactionStatus status,
        List<Denomination> insertedMoney,
        Instant startedAt,
        Instant completedAt,
        Instant refundedAt,
        Instant expiredAt) {

    public TransactionSnapshot {
        Objects.requireNonNull(id, "Transaction id cannot be null");
        Objects.requireNonNull(status, "Transaction status cannot be null");
        Objects.requireNonNull(insertedMoney, "Inserted money cannot be null");
        insertedMoney = List.copyOf(insertedMoney);
        Objects.requireNonNull(startedAt, "Transaction start time cannot be null");
    }
}
