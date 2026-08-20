package com.company.vendingmachine.vending.infrastructure.persistence;

import com.company.vendingmachine.vending.domain.model.Denomination;
import com.company.vendingmachine.vending.domain.model.MachineStatus;
import com.company.vendingmachine.vending.domain.model.SlotSnapshot;
import com.company.vendingmachine.vending.domain.model.VendingMachineSnapshot;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "vending_machine")
class VendingMachineJpaEntity {

    @Id
    private UUID id;

    @Column(name = "serial_number", nullable = false, unique = true, length = 64)
    private String serialNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MachineStatus status;

    @Version
    @Column(nullable = false)
    private long version;

    @OneToOne(fetch = FetchType.EAGER, cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @JoinColumn(name = "current_transaction_id")
    private VendingTransactionJpaEntity currentTransaction;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "machine_slot", joinColumns = @JoinColumn(name = "machine_id"))
    private Set<SlotJpaEmbeddable> slots = new LinkedHashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "cash_inventory", joinColumns = @JoinColumn(name = "machine_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "denomination", length = 30)
    @Column(name = "quantity", nullable = false)
    private Map<Denomination, Integer> cashQuantities = new EnumMap<>(Denomination.class);

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected VendingMachineJpaEntity() {
    }

    static VendingMachineJpaEntity from(VendingMachineSnapshot snapshot, Instant createdAt, Instant updatedAt) {
        VendingMachineJpaEntity entity = new VendingMachineJpaEntity();
        entity.id = snapshot.id().value();
        entity.serialNumber = snapshot.serialNumber().value();
        entity.status = snapshot.status();
        entity.version = snapshot.version();
        entity.createdAt = createdAt;
        entity.updatedAt = updatedAt;
        snapshot.slots().forEach(slot -> entity.slots.add(new SlotJpaEmbeddable(
                slot.id().value(),
                slot.code().value(),
                slot.productId() == null ? null : slot.productId().value(),
                slot.quantity())));
        entity.cashQuantities.putAll(snapshot.cashQuantities());
        if (snapshot.currentTransaction() != null) {
            entity.currentTransaction = VendingTransactionJpaEntity.from(entity.id, snapshot.currentTransaction());
        }
        return entity;
    }

    VendingMachineSnapshot toSnapshot() {
        return new VendingMachineSnapshot(
                new com.company.vendingmachine.vending.domain.model.MachineId(id),
                com.company.vendingmachine.vending.domain.model.MachineSerialNumber.of(serialNumber),
                status,
                version,
                slots.stream().map(slot -> new SlotSnapshot(
                        new com.company.vendingmachine.vending.domain.model.SlotId(slot.id()),
                        com.company.vendingmachine.vending.domain.model.SlotCode.of(slot.slotCode()),
                        slot.productId() == null
                                ? null
                                : new com.company.vendingmachine.product.domain.model.ProductId(slot.productId()),
                        slot.quantity())).toList(),
                cashQuantities,
                currentTransaction == null ? null : currentTransaction.toSnapshot());
    }

    Instant createdAt() {
        return createdAt;
    }
}
