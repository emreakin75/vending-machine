package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.product.domain.model.Product;
import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.service.BoundedChangeCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VendingMachinePurchaseTest {

    private static final ProductId PRODUCT_ID = ProductId.of("c01d9a21-7f03-44bd-a20a-7900ce10c244");
    private static final SlotCode SLOT_CODE = SlotCode.of("A2");
    private static final TransactionId TRANSACTION_ID =
            TransactionId.of("18851e1f-843c-47fb-aebb-1c22499371dc");
    private static final Instant STARTED_AT = Instant.parse("2026-08-19T12:00:00Z");
    private static final Instant COMPLETED_AT = Instant.parse("2026-08-19T12:01:00Z");

    private final BoundedChangeCalculator changeCalculator = new BoundedChangeCalculator();
    private final Product coke = Product.create(PRODUCT_ID, "Coke", Money.of(35));
    private VendingMachine machine;

    @BeforeEach
    void setUp() {
        machine = VendingMachine.create(MachineId.generate(), MachineSerialNumber.of("VM-001"));
        machine.addSlot(SlotId.generate(), SLOT_CODE, PRODUCT_ID, 2);
        machine.startTransaction(TRANSACTION_ID, STARTED_AT);
    }

    @Test
    void completesPurchaseAndSettlesStockCashAndChange() {
        machine.refillCash(Denomination.FIVE, 1);
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, STARTED_AT.plusSeconds(1));
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, STARTED_AT.plusSeconds(2));

        PurchaseResult result = machine.selectProduct(
                TRANSACTION_ID, SLOT_CODE, coke, changeCalculator, COMPLETED_AT);

        assertThat(result.productId()).isEqualTo(PRODUCT_ID);
        assertThat(result.productName()).isEqualTo("Coke");
        assertThat(result.unitPrice()).isEqualTo(Money.of(35));
        assertThat(result.change().total()).isEqualTo(Money.of(5));
        assertThat(result.change().quantity(Denomination.FIVE)).isEqualTo(1);
        assertThat(machine.slot(SLOT_CODE).orElseThrow().quantity()).isEqualTo(1);
        assertThat(machine.cashInventory().quantity(Denomination.FIVE)).isZero();
        assertThat(machine.cashInventory().quantity(Denomination.TWENTY)).isEqualTo(2);
        assertThat(machine.currentTransaction().orElseThrow().status()).isEqualTo(TransactionStatus.COMPLETED);
        assertThat(machine.currentTransaction().orElseThrow().balance()).isEqualTo(Money.of(0));
        assertThat(machine.currentTransaction().orElseThrow().completedAt()).isEqualTo(COMPLETED_AT);
    }

    @Test
    void exactPaymentCompletesWithoutChange() {
        Product gum = Product.create(PRODUCT_ID, "Gum", Money.of(20));
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, STARTED_AT.plusSeconds(1));

        PurchaseResult result = machine.selectProduct(
                TRANSACTION_ID, SLOT_CODE, gum, changeCalculator, COMPLETED_AT);

        assertThat(result.change().isEmpty()).isTrue();
        assertThat(machine.cashInventory().quantity(Denomination.TWENTY)).isEqualTo(1);
    }

    @Test
    void insufficientBalanceLeavesAllStateUntouched() {
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, STARTED_AT.plusSeconds(1));

        assertFailureLeavesStateUntouched(VendingErrorCode.INSUFFICIENT_BALANCE);
    }

    @Test
    void outOfStockLeavesAllStateUntouched() {
        VendingMachine emptyMachine = VendingMachine.create(MachineId.generate(), MachineSerialNumber.of("VM-002"));
        emptyMachine.addSlot(SlotId.generate(), SLOT_CODE, PRODUCT_ID, 0);
        emptyMachine.startTransaction(TRANSACTION_ID, STARTED_AT);
        emptyMachine.insertMoney(TRANSACTION_ID, Denomination.FIFTY, STARTED_AT.plusSeconds(1));
        machine = emptyMachine;

        assertFailureLeavesStateUntouched(VendingErrorCode.PRODUCT_OUT_OF_STOCK);
    }

    @Test
    void unavailableChangeLeavesAllStateUntouched() {
        machine.insertMoney(TRANSACTION_ID, Denomination.FIFTY, STARTED_AT.plusSeconds(1));

        assertFailureLeavesStateUntouched(VendingErrorCode.CHANGE_NOT_AVAILABLE);
    }

    @Test
    void inactiveProductLeavesAllStateUntouched() {
        machine.insertMoney(TRANSACTION_ID, Denomination.FIFTY, STARTED_AT.plusSeconds(1));
        coke.deactivate();

        assertFailureLeavesStateUntouched(VendingErrorCode.PRODUCT_INACTIVE);
    }

    @Test
    void productAssignedToAnotherSlotIsRejected() {
        machine.insertMoney(TRANSACTION_ID, Denomination.FIFTY, STARTED_AT.plusSeconds(1));
        Product other = Product.create(ProductId.generate(), "Water", Money.of(25));

        assertThatThrownBy(() -> machine.selectProduct(
                TRANSACTION_ID, SLOT_CODE, other, changeCalculator, COMPLETED_AT))
                .isInstanceOfSatisfying(VendingDomainException.class, exception ->
                        assertThat(exception.code()).isEqualTo(VendingErrorCode.PRODUCT_NOT_ASSIGNED_TO_SLOT));
        assertThat(machine.slot(SLOT_CODE).orElseThrow().quantity()).isEqualTo(2);
        assertThat(machine.currentTransaction().orElseThrow().balance()).isEqualTo(Money.of(50));
    }

    @Test
    void completedTransactionCannotBeReused() {
        Product gum = Product.create(PRODUCT_ID, "Gum", Money.of(20));
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, STARTED_AT.plusSeconds(1));
        machine.selectProduct(TRANSACTION_ID, SLOT_CODE, gum, changeCalculator, COMPLETED_AT);

        assertThatThrownBy(() -> machine.insertMoney(
                TRANSACTION_ID, Denomination.FIVE, COMPLETED_AT.plusSeconds(1)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Transaction is not active: " + TRANSACTION_ID);
    }

    private void assertFailureLeavesStateUntouched(VendingErrorCode expectedCode) {
        int initialStock = machine.slot(SLOT_CODE).orElseThrow().quantity();
        Money initialBalance = machine.currentTransaction().orElseThrow().balance();
        Money initialCash = machine.cashInventory().total();

        assertThatThrownBy(() -> machine.selectProduct(
                TRANSACTION_ID, SLOT_CODE, coke, changeCalculator, COMPLETED_AT))
                .isInstanceOfSatisfying(VendingDomainException.class, exception ->
                        assertThat(exception.code()).isEqualTo(expectedCode));

        assertThat(machine.slot(SLOT_CODE).orElseThrow().quantity()).isEqualTo(initialStock);
        assertThat(machine.currentTransaction().orElseThrow().balance()).isEqualTo(initialBalance);
        assertThat(machine.currentTransaction().orElseThrow().status()).isEqualTo(TransactionStatus.ACTIVE);
        assertThat(machine.cashInventory().total()).isEqualTo(initialCash);
    }
}
