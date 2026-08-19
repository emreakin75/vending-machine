package com.company.vendingmachine.vending.domain.model;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public record VendingMachineSnapshot(
        MachineId id,
        MachineSerialNumber serialNumber,
        MachineStatus status,
        long version,
        List<SlotSnapshot> slots,
        Map<Denomination, Integer> cashQuantities,
        TransactionSnapshot currentTransaction) {

    public VendingMachineSnapshot {
        Objects.requireNonNull(id, "Machine id cannot be null");
        Objects.requireNonNull(serialNumber, "Machine serial number cannot be null");
        Objects.requireNonNull(status, "Machine status cannot be null");
        if (version < 0) {
            throw new IllegalArgumentException("Machine version cannot be negative");
        }
        Objects.requireNonNull(slots, "Slots cannot be null");
        slots = List.copyOf(slots);
        Objects.requireNonNull(cashQuantities, "Cash quantities cannot be null");
        cashQuantities = Map.copyOf(cashQuantities);
    }
}
