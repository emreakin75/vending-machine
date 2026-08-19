package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.shared.domain.model.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VendingMachineTransactionTest {

    private static final MachineId MACHINE_ID = MachineId.of("c6263085-9ac5-4d90-a4a7-287f8ebbcaa3");
    private static final TransactionId TRANSACTION_ID =
            TransactionId.of("18851e1f-843c-47fb-aebb-1c22499371dc");
    private static final Instant STARTED_AT = Instant.parse("2026-08-19T12:00:00Z");

    private VendingMachine machine;

    @BeforeEach
    void setUp() {
        machine = VendingMachine.create(MACHINE_ID, MachineSerialNumber.of("VM-001"));
    }

    @Test
    void startsTransactionThroughAggregate() {
        VendingTransaction transaction = machine.startTransaction(TRANSACTION_ID, STARTED_AT);

        assertThat(transaction.status()).isEqualTo(TransactionStatus.ACTIVE);
        assertThat(machine.currentTransaction()).containsSame(transaction);
    }

    @Test
    void rejectsSecondActiveTransaction() {
        machine.startTransaction(TRANSACTION_ID, STARTED_AT);

        assertThatThrownBy(() -> machine.startTransaction(TransactionId.generate(), STARTED_AT.plusSeconds(1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Machine already has an active transaction");
        assertThat(machine.currentTransaction().orElseThrow().id()).isEqualTo(TRANSACTION_ID);
    }

    @Test
    void insertsMoneyIntoMatchingTransaction() {
        machine.startTransaction(TRANSACTION_ID, STARTED_AT);

        Money balance = machine.insertMoney(
                TRANSACTION_ID, Denomination.TWENTY, STARTED_AT.plusSeconds(1));

        assertThat(balance).isEqualTo(Money.of(20));
        assertThat(machine.currentTransaction().orElseThrow().insertedMoney()).containsExactly(Denomination.TWENTY);
    }

    @Test
    void rejectsMoneyForDifferentTransactionWithoutChangingBalance() {
        machine.startTransaction(TRANSACTION_ID, STARTED_AT);
        TransactionId otherId = TransactionId.generate();

        assertThatThrownBy(() -> machine.insertMoney(
                otherId, Denomination.TWENTY, STARTED_AT.plusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Transaction does not belong to this machine: " + otherId);
        assertThat(machine.currentTransaction().orElseThrow().balance()).isEqualTo(Money.of(0));
    }

    @Test
    void rejectsTransactionOperationsWhenMachineIsInactive() {
        machine.deactivate();

        assertThatThrownBy(() -> machine.startTransaction(TRANSACTION_ID, STARTED_AT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Vending machine is not active: VM-001");
        assertThat(machine.currentTransaction()).isEmpty();
    }
}
