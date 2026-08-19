package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.shared.domain.model.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VendingMachineRefundTest {

    private static final TransactionId TRANSACTION_ID = TransactionId.generate();
    private static final Instant STARTED_AT = Instant.parse("2026-08-19T12:00:00Z");
    private static final Instant REFUNDED_AT = Instant.parse("2026-08-19T12:01:00Z");

    private VendingMachine machine;

    @BeforeEach
    void setUp() {
        machine = VendingMachine.create(MachineId.generate(), MachineSerialNumber.of("VM-001"));
        machine.startTransaction(TRANSACTION_ID, STARTED_AT);
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, STARTED_AT.plusSeconds(1));
        machine.insertMoney(TRANSACTION_ID, Denomination.TEN, STARTED_AT.plusSeconds(2));
        machine.insertMoney(TRANSACTION_ID, Denomination.FIVE, STARTED_AT.plusSeconds(3));
    }

    @Test
    void returnsExactEscrowAndMarksTransactionRefunded() {
        RefundResult result = machine.refund(TRANSACTION_ID, REFUNDED_AT);

        assertThat(result.returnedMoney().denominations())
                .containsExactly(Denomination.TWENTY, Denomination.TEN, Denomination.FIVE);
        assertThat(result.returnedMoney().total()).isEqualTo(Money.of(35));
        assertThat(machine.currentTransaction().orElseThrow().status()).isEqualTo(TransactionStatus.REFUNDED);
        assertThat(machine.currentTransaction().orElseThrow().balance()).isEqualTo(Money.of(0));
        assertThat(machine.cashInventory().total()).isEqualTo(Money.of(0));
    }

    @Test
    void duplicateRefundReturnsOriginalResultWithoutDoubleRefund() {
        RefundResult first = machine.refund(TRANSACTION_ID, REFUNDED_AT);
        RefundResult duplicate = machine.refund(TRANSACTION_ID, REFUNDED_AT.plusSeconds(30));

        assertThat(duplicate).isEqualTo(first);
        assertThat(duplicate.refundedAt()).isEqualTo(REFUNDED_AT);
        assertThat(machine.cashInventory().total()).isEqualTo(Money.of(0));
    }

    @Test
    void refundedTransactionCannotAcceptMoreMoney() {
        machine.refund(TRANSACTION_ID, REFUNDED_AT);

        assertThatThrownBy(() -> machine.insertMoney(
                TRANSACTION_ID, Denomination.FIVE, REFUNDED_AT.plusSeconds(1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Transaction is not active: " + TRANSACTION_ID);
    }
}
