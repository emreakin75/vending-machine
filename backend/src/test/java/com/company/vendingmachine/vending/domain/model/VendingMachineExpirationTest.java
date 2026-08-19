package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.service.TransactionExpirationPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VendingMachineExpirationTest {

    private static final TransactionId TRANSACTION_ID = TransactionId.generate();
    private static final Instant STARTED_AT = Instant.parse("2026-08-19T12:00:00Z");

    private final TransactionExpirationPolicy policy = new TransactionExpirationPolicy(Duration.ofMinutes(5));
    private VendingMachine machine;

    @BeforeEach
    void setUp() {
        machine = VendingMachine.create(MachineId.generate(), MachineSerialNumber.of("VM-001"));
        machine.startTransaction(TRANSACTION_ID, STARTED_AT);
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, STARTED_AT.plusSeconds(1));
    }

    @Test
    void doesNotExpireBeforeTimeout() {
        Optional<ExpirationResult> result = machine.expireTransaction(
                TRANSACTION_ID, STARTED_AT.plus(Duration.ofMinutes(4)), policy);

        assertThat(result).isEmpty();
        assertThat(machine.currentTransaction().orElseThrow().status()).isEqualTo(TransactionStatus.ACTIVE);
        assertThat(machine.currentTransaction().orElseThrow().balance()).isEqualTo(Money.of(20));
    }

    @Test
    void expiresAtTimeoutAndReleasesMachineForNewTransaction() {
        Instant expiredAt = STARTED_AT.plus(Duration.ofMinutes(5));

        ExpirationResult result = machine.expireTransaction(TRANSACTION_ID, expiredAt, policy).orElseThrow();

        assertThat(result.returnedMoney().denominations()).containsExactly(Denomination.TWENTY);
        assertThat(result.returnedMoney().total()).isEqualTo(Money.of(20));
        assertThat(machine.currentTransaction().orElseThrow().status()).isEqualTo(TransactionStatus.EXPIRED);
        assertThat(machine.currentTransaction().orElseThrow().balance()).isEqualTo(Money.of(0));

        TransactionId newTransactionId = TransactionId.generate();
        assertThat(machine.startTransaction(newTransactionId, expiredAt.plusSeconds(1)).id())
                .isEqualTo(newTransactionId);
    }

    @Test
    void expiredTransactionCannotBeReused() {
        machine.expireTransaction(TRANSACTION_ID, STARTED_AT.plus(Duration.ofMinutes(5)), policy);

        assertThatThrownBy(() -> machine.insertMoney(
                TRANSACTION_ID, Denomination.FIVE, STARTED_AT.plus(Duration.ofMinutes(6))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Transaction is not active: " + TRANSACTION_ID);
    }

    @Test
    void rejectsNonPositiveTimeout() {
        assertThatThrownBy(() -> new TransactionExpirationPolicy(Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Transaction timeout must be positive");
    }
}
