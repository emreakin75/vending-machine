package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.shared.domain.model.Money;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Customer session whose inserted money remains in escrow while active.
 */
public final class VendingTransaction {

    private final TransactionId id;
    private final Instant startedAt;
    private final List<Denomination> insertedMoney = new ArrayList<>();
    private Money balance = Money.of(0);
    private TransactionStatus status = TransactionStatus.ACTIVE;
    private Instant completedAt;

    VendingTransaction(TransactionId id, Instant startedAt) {
        this.id = Objects.requireNonNull(id, "Transaction id cannot be null");
        this.startedAt = Objects.requireNonNull(startedAt, "Transaction start time cannot be null");
    }

    void insertMoney(Denomination denomination) {
        requireActive();
        Objects.requireNonNull(denomination, "Inserted denomination cannot be null");

        Money newBalance = balance.add(denomination.asMoney());
        insertedMoney.add(denomination);
        balance = newBalance;
    }

    void requireActive() {
        if (status != TransactionStatus.ACTIVE) {
            throw new IllegalStateException("Transaction is not active: " + id);
        }
    }

    void complete(Instant completionTime) {
        requireActive();
        completedAt = Objects.requireNonNull(completionTime, "Completion time cannot be null");
        status = TransactionStatus.COMPLETED;
    }

    public TransactionId id() {
        return id;
    }

    public Instant startedAt() {
        return startedAt;
    }

    public List<Denomination> insertedMoney() {
        return List.copyOf(insertedMoney);
    }

    public Money balance() {
        return balance;
    }

    public TransactionStatus status() {
        return status;
    }

    public Instant completedAt() {
        return completedAt;
    }
}
