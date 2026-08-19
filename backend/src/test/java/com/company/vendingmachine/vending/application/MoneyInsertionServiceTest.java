package com.company.vendingmachine.vending.application;

import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.MachineSerialNumber;
import com.company.vendingmachine.vending.domain.model.TransactionId;
import com.company.vendingmachine.vending.domain.model.VendingMachine;
import com.company.vendingmachine.vending.infrastructure.money.SupportedDenominationMoneyValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyInsertionServiceTest {

    private final TransactionId transactionId = TransactionId.generate();
    private final MoneyInsertionService service =
            new MoneyInsertionService(new SupportedDenominationMoneyValidator());
    private VendingMachine machine;

    @BeforeEach
    void setUp() {
        machine = VendingMachine.create(MachineId.generate(), MachineSerialNumber.of("VM-001"));
        machine.startTransaction(transactionId, Instant.parse("2026-08-19T12:00:00Z"));
    }

    @Test
    void validatesAndInsertsSupportedMoney() {
        Money balance = service.insert(machine, transactionId, 20, Instant.parse("2026-08-19T12:00:01Z"));

        assertThat(balance).isEqualTo(Money.of(20));
    }

    @Test
    void invalidValueDoesNotAffectBalanceOrEscrow() {
        assertThatThrownBy(() -> service.insert(
                machine, transactionId, 13, Instant.parse("2026-08-19T12:00:01Z")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unsupported denomination: 13");
        assertThat(machine.currentTransaction().orElseThrow().balance()).isEqualTo(Money.of(0));
        assertThat(machine.currentTransaction().orElseThrow().insertedMoney()).isEmpty();
    }
}
