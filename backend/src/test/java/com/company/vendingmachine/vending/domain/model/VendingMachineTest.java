package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.product.domain.model.ProductId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VendingMachineTest {

    private static final MachineId MACHINE_ID = MachineId.of("c6263085-9ac5-4d90-a4a7-287f8ebbcaa3");
    private static final SlotId SLOT_ID = SlotId.of("fb062155-2e29-4f7c-8b5b-2891cb429afb");
    private static final ProductId PRODUCT_ID = ProductId.of("c01d9a21-7f03-44bd-a20a-7900ce10c244");
    private static final SlotCode SLOT_CODE = SlotCode.of("A1");

    private VendingMachine machine;

    @BeforeEach
    void setUp() {
        machine = VendingMachine.create(MACHINE_ID, MachineSerialNumber.of("vm-001"));
    }

    @Test
    void createsActiveMachineWithNormalizedSerialNumber() {
        assertThat(machine.id()).isEqualTo(MACHINE_ID);
        assertThat(machine.serialNumber()).isEqualTo(MachineSerialNumber.of("VM-001"));
        assertThat(machine.status()).isEqualTo(MachineStatus.ACTIVE);
        assertThat(machine.slots()).isEmpty();
    }

    @Test
    void addsMachineOwnedSlot() {
        machine.addSlot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 10);

        Slot slot = machine.slot(SLOT_CODE).orElseThrow();
        assertThat(slot.id()).isEqualTo(SLOT_ID);
        assertThat(slot.productId()).isEqualTo(PRODUCT_ID);
        assertThat(slot.quantity()).isEqualTo(10);
    }

    @Test
    void permitsSameProductInDifferentSlots() {
        machine.addSlot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 10);
        machine.addSlot(SlotId.generate(), SlotCode.of("B1"), PRODUCT_ID, 5);

        assertThat(machine.slots()).hasSize(2);
    }

    @Test
    void createsEmptySlotThenAssignsAndClearsProduct() {
        machine.addEmptySlot(SLOT_ID, SLOT_CODE);

        Slot empty = machine.slot(SLOT_CODE).orElseThrow();
        assertThat(empty.hasProduct()).isFalse();
        assertThat(empty.quantity()).isZero();
        assertThat(empty.isAvailable()).isFalse();

        machine.assignProductToSlot(SLOT_CODE, PRODUCT_ID, 7);

        Slot assigned = machine.slot(SLOT_CODE).orElseThrow();
        assertThat(assigned.productId()).isEqualTo(PRODUCT_ID);
        assertThat(assigned.quantity()).isEqualTo(7);
        assertThat(assigned.isAvailable()).isTrue();

        machine.clearSlotProduct(SLOT_CODE);

        Slot cleared = machine.slot(SLOT_CODE).orElseThrow();
        assertThat(cleared.hasProduct()).isFalse();
        assertThat(cleared.quantity()).isZero();
    }

    @Test
    void replacesProductAndStockTogether() {
        ProductId replacement = ProductId.generate();
        machine.addSlot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 10);

        machine.assignProductToSlot(SLOT_CODE, replacement, 2);

        Slot slot = machine.slot(SLOT_CODE).orElseThrow();
        assertThat(slot.productId()).isEqualTo(replacement);
        assertThat(slot.quantity()).isEqualTo(2);
    }

    @Test
    void invalidReplacementLeavesExistingProductAndStockUntouched() {
        ProductId replacement = ProductId.generate();
        machine.addSlot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 10);

        assertThatThrownBy(() -> machine.assignProductToSlot(SLOT_CODE, replacement, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Slot quantity cannot be negative");

        Slot slot = machine.slot(SLOT_CODE).orElseThrow();
        assertThat(slot.productId()).isEqualTo(PRODUCT_ID);
        assertThat(slot.quantity()).isEqualTo(10);
    }

    @Test
    void rejectsRefillForEmptySlot() {
        machine.addEmptySlot(SLOT_ID, SLOT_CODE);

        assertThatThrownBy(() -> machine.refillSlot(SLOT_CODE, 1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot refill an empty slot: A1");
    }

    @Test
    void removesSlot() {
        machine.addSlot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 10);

        machine.removeSlot(SLOT_CODE);

        assertThat(machine.slot(SLOT_CODE)).isEmpty();
    }

    @Test
    void rejectsDuplicateSlotCode() {
        machine.addSlot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 10);

        assertThatThrownBy(() -> machine.addSlot(SlotId.generate(), SlotCode.of("a1"), PRODUCT_ID, 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Slot code already exists: A1");
        assertThat(machine.slots()).hasSize(1);
    }

    @Test
    void rejectsDuplicateSlotId() {
        machine.addSlot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 10);

        assertThatThrownBy(() -> machine.addSlot(SLOT_ID, SlotCode.of("B1"), PRODUCT_ID, 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Slot id already exists: " + SLOT_ID);
        assertThat(machine.slots()).hasSize(1);
    }

    @Test
    void rejectsNegativeInitialStockWithoutAddingSlot() {
        assertThatThrownBy(() -> machine.addSlot(SLOT_ID, SLOT_CODE, PRODUCT_ID, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Slot quantity cannot be negative");
        assertThat(machine.slots()).isEmpty();
    }

    @Test
    void refillsSlotThroughAggregate() {
        machine.addSlot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 2);

        machine.refillSlot(SLOT_CODE, 3);

        assertThat(machine.slot(SLOT_CODE).orElseThrow().quantity()).isEqualTo(5);
    }

    @Test
    void decreasesStockThroughAggregateWithoutGoingNegative() {
        machine.addSlot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 1);

        machine.decreaseStock(SLOT_CODE);

        assertThat(machine.slot(SLOT_CODE).orElseThrow().quantity()).isZero();
        assertThatThrownBy(() -> machine.decreaseStock(SLOT_CODE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Slot is out of stock: A1");
        assertThat(machine.slot(SLOT_CODE).orElseThrow().quantity()).isZero();
    }

    @Test
    void rejectsOperationForUnknownSlot() {
        assertThatThrownBy(() -> machine.refillSlot(SLOT_CODE, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Slot does not exist: A1");
    }

    @Test
    void doesNotExposeMutableSlotCollection() {
        machine.addSlot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 1);
        Collection<Slot> slots = machine.slots();

        assertThatThrownBy(slots::clear).isInstanceOf(UnsupportedOperationException.class);
        assertThat(machine.slots()).hasSize(1);
    }

    @Test
    void controlsMachineStatus() {
        machine.deactivate();
        assertThat(machine.status()).isEqualTo(MachineStatus.INACTIVE);

        machine.activate();
        assertThat(machine.status()).isEqualTo(MachineStatus.ACTIVE);
    }

    @Test
    void refillsMachineCashInventory() {
        machine.refillCash(Denomination.FIVE, 4);

        assertThat(machine.cashInventory().quantity(Denomination.FIVE)).isEqualTo(4);
    }
}
