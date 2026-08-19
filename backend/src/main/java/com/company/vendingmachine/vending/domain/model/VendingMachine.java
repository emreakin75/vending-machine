package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.product.domain.model.ProductId;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Aggregate root that owns machine slots and protects stock invariants.
 */
public final class VendingMachine {

    private final MachineId id;
    private final MachineSerialNumber serialNumber;
    private final Map<SlotCode, Slot> slots = new LinkedHashMap<>();
    private MachineStatus status;

    private VendingMachine(MachineId id, MachineSerialNumber serialNumber, MachineStatus status) {
        this.id = Objects.requireNonNull(id, "Machine id cannot be null");
        this.serialNumber = Objects.requireNonNull(serialNumber, "Machine serial number cannot be null");
        this.status = Objects.requireNonNull(status, "Machine status cannot be null");
    }

    public static VendingMachine create(MachineId id, MachineSerialNumber serialNumber) {
        return new VendingMachine(id, serialNumber, MachineStatus.ACTIVE);
    }

    public void addSlot(SlotId slotId, SlotCode slotCode, ProductId productId, int initialQuantity) {
        Objects.requireNonNull(slotId, "Slot id cannot be null");
        Objects.requireNonNull(slotCode, "Slot code cannot be null");
        if (slots.containsKey(slotCode)) {
            throw new IllegalArgumentException("Slot code already exists: " + slotCode);
        }
        boolean duplicateId = slots.values().stream().anyMatch(slot -> slot.id().equals(slotId));
        if (duplicateId) {
            throw new IllegalArgumentException("Slot id already exists: " + slotId);
        }
        slots.put(slotCode, new Slot(slotId, slotCode, productId, initialQuantity));
    }

    public void refillSlot(SlotCode slotCode, int amount) {
        requiredSlot(slotCode).refill(amount);
    }

    public void decreaseStock(SlotCode slotCode) {
        requiredSlot(slotCode).decreaseStock();
    }

    public Optional<Slot> slot(SlotCode slotCode) {
        Objects.requireNonNull(slotCode, "Slot code cannot be null");
        return Optional.ofNullable(slots.get(slotCode));
    }

    public Collection<Slot> slots() {
        return java.util.List.copyOf(slots.values());
    }

    public void activate() {
        status = MachineStatus.ACTIVE;
    }

    public void deactivate() {
        status = MachineStatus.INACTIVE;
    }

    public MachineId id() {
        return id;
    }

    public MachineSerialNumber serialNumber() {
        return serialNumber;
    }

    public MachineStatus status() {
        return status;
    }

    private Slot requiredSlot(SlotCode slotCode) {
        Objects.requireNonNull(slotCode, "Slot code cannot be null");
        Slot slot = slots.get(slotCode);
        if (slot == null) {
            throw new IllegalArgumentException("Slot does not exist: " + slotCode);
        }
        return slot;
    }
}
