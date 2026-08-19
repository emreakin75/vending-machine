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
    private Instant refundedAt;
    private Instant expiredAt;

    VendingTransaction(TransactionId id, Instant startedAt) {
        this.id = Objects.requireNonNull(id, "Transaction id cannot be null");
        this.startedAt = Objects.requireNonNull(startedAt, "Transaction start time cannot be null");
    }

    static VendingTransaction restore(TransactionSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "Transaction snapshot cannot be null");
        VendingTransaction transaction = new VendingTransaction(snapshot.id(), snapshot.startedAt());
        transaction.insertedMoney.addAll(snapshot.insertedMoney());
        transaction.status = snapshot.status();
        transaction.completedAt = snapshot.completedAt();
        transaction.refundedAt = snapshot.refundedAt();
        transaction.expiredAt = snapshot.expiredAt();
        transaction.balance = snapshot.status() == TransactionStatus.ACTIVE
                ? snapshot.insertedMoney().stream()
                        .map(Denomination::asMoney)
                        .reduce(Money.of(0), Money::add)
                : Money.of(0);
        return transaction;
    }

    TransactionSnapshot snapshot() {
        return new TransactionSnapshot(
                id, status, insertedMoney, startedAt, completedAt, refundedAt, expiredAt);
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
        balance = Money.of(0);
        status = TransactionStatus.COMPLETED;
    }

    RefundResult refund(Instant refundTime) {
        Objects.requireNonNull(refundTime, "Refund time cannot be null");
        if (status == TransactionStatus.REFUNDED) {
            return new RefundResult(id, ReturnedMoney.of(insertedMoney), refundedAt);
        }
        requireActive();
        refundedAt = refundTime;
        balance = Money.of(0);
        status = TransactionStatus.REFUNDED;
        return new RefundResult(id, ReturnedMoney.of(insertedMoney), refundedAt);
    }

    ExpirationResult expire(Instant expirationTime) {
        requireActive();
        expiredAt = Objects.requireNonNull(expirationTime, "Expiration time cannot be null");
        balance = Money.of(0);
        status = TransactionStatus.EXPIRED;
        return new ExpirationResult(id, ReturnedMoney.of(insertedMoney), expiredAt);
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

    public Instant refundedAt() {
        return refundedAt;
    }

    public Instant expiredAt() {
        return expiredAt;
    }
}
