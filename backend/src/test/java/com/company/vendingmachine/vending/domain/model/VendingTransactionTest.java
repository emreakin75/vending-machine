package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.shared.domain.model.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VendingTransactionTest {

    private static final TransactionId TRANSACTION_ID =
            TransactionId.of("18851e1f-843c-47fb-aebb-1c22499371dc");
    private static final Instant STARTED_AT = Instant.parse("2026-08-19T12:00:00Z");

    @Test
    void startsActiveWithEmptyEscrow() {
        VendingTransaction transaction = new VendingTransaction(TRANSACTION_ID, STARTED_AT);

        assertThat(transaction.id()).isEqualTo(TRANSACTION_ID);
        assertThat(transaction.startedAt()).isEqualTo(STARTED_AT);
        assertThat(transaction.status()).isEqualTo(TransactionStatus.ACTIVE);
        assertThat(transaction.balance()).isEqualTo(Money.of(0));
        assertThat(transaction.insertedMoney()).isEmpty();
    }

    @Test
    void accumulatesInsertedMoneyInEscrow() {
        VendingTransaction transaction = new VendingTransaction(TRANSACTION_ID, STARTED_AT);

        transaction.insertMoney(Money.of(20));
        transaction.insertMoney(Money.of(20));

        assertThat(transaction.balance()).isEqualTo(Money.of(40));
        assertThat(transaction.insertedMoney()).containsExactly(Money.of(20), Money.of(20));
    }

    @Test
    void rejectsZeroMoneyWithoutChangingEscrow() {
        VendingTransaction transaction = new VendingTransaction(TRANSACTION_ID, STARTED_AT);

        assertThatThrownBy(() -> transaction.insertMoney(Money.of(0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Inserted money must be positive");
        assertThat(transaction.balance()).isEqualTo(Money.of(0));
        assertThat(transaction.insertedMoney()).isEmpty();
    }

    @Test
    void doesNotExposeMutableEscrowCollection() {
        VendingTransaction transaction = new VendingTransaction(TRANSACTION_ID, STARTED_AT);
        transaction.insertMoney(Money.of(20));

        assertThatThrownBy(() -> transaction.insertedMoney().clear())
                .isInstanceOf(UnsupportedOperationException.class);
        assertThat(transaction.insertedMoney()).containsExactly(Money.of(20));
    }
}
