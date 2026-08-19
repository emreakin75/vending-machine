package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.product.domain.model.ProductId;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class VendingMachineSnapshotTest {

    @Test
    void restoresAggregateStateWithoutCreatingDomainEvents() {
        MachineId machineId = MachineId.generate();
        ProductId productId = ProductId.generate();
        TransactionId transactionId = TransactionId.generate();
        VendingMachine original = VendingMachine.create(machineId, MachineSerialNumber.of("VM-001"));
        original.addSlot(SlotId.generate(), SlotCode.of("A1"), productId, 7);
        original.refillCash(Denomination.FIVE, 4);
        original.startTransaction(transactionId, Instant.parse("2026-08-19T12:00:00Z"));
        original.insertMoney(
                transactionId, Denomination.TWENTY, Instant.parse("2026-08-19T12:00:01Z"));

        VendingMachine restored = VendingMachine.restore(original.snapshot());

        assertThat(restored.snapshot()).isEqualTo(original.snapshot());
        assertThat(restored.pullDomainEvents()).isEmpty();
    }
}
