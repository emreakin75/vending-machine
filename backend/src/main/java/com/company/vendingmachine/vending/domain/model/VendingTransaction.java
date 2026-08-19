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
    private final List<Money> insertedMoney = new ArrayList<>();
    private Money balance = Money.of(0);
    private TransactionStatus status = TransactionStatus.ACTIVE;

    VendingTransaction(TransactionId id, Instant startedAt) {
        this.id = Objects.requireNonNull(id, "Transaction id cannot be null");
        this.startedAt = Objects.requireNonNull(startedAt, "Transaction start time cannot be null");
    }

    void insertMoney(Money money) {
        requireActive();
        Objects.requireNonNull(money, "Inserted money cannot be null");
        if (!money.isPositive()) {
            throw new IllegalArgumentException("Inserted money must be positive");
        }

        Money newBalance = balance.add(money);
        insertedMoney.add(money);
        balance = newBalance;
    }

    void requireActive() {
        if (status != TransactionStatus.ACTIVE) {
            throw new IllegalStateException("Transaction is not active: " + id);
        }
    }

    public TransactionId id() {
        return id;
    }

    public Instant startedAt() {
        return startedAt;
    }

    public List<Money> insertedMoney() {
        return List.copyOf(insertedMoney);
    }

    public Money balance() {
        return balance;
    }

    public TransactionStatus status() {
        return status;
    }
}
