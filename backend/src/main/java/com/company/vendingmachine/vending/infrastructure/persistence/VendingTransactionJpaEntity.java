package com.company.vendingmachine.vending.infrastructure.persistence;

import com.company.vendingmachine.vending.domain.model.Denomination;
import com.company.vendingmachine.vending.domain.model.TransactionSnapshot;
import com.company.vendingmachine.vending.domain.model.TransactionStatus;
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
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "purchase_transaction")
class VendingTransactionJpaEntity {

    @Id
    private UUID id;

    @Column(name = "machine_id", nullable = false)
    private UUID machineId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionStatus status;

    @Column(nullable = false)
    private long balance;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "refunded_at")
    private Instant refundedAt;

    @Column(name = "expired_at")
    private Instant expiredAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "transaction_money", joinColumns = @JoinColumn(name = "transaction_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "denomination", length = 30)
    @Column(name = "quantity", nullable = false)
    private Map<Denomination, Integer> insertedMoney = new EnumMap<>(Denomination.class);

    protected VendingTransactionJpaEntity() {
    }

    static VendingTransactionJpaEntity from(UUID machineId, TransactionSnapshot snapshot) {
        VendingTransactionJpaEntity entity = new VendingTransactionJpaEntity();
        entity.id = snapshot.id().value();
        entity.machineId = machineId;
        entity.status = snapshot.status();
        entity.balance = snapshot.status() == TransactionStatus.ACTIVE
                ? snapshot.insertedMoney().stream().mapToLong(Denomination::value).sum()
                : 0;
        entity.startedAt = snapshot.startedAt();
        entity.completedAt = snapshot.completedAt();
        entity.refundedAt = snapshot.refundedAt();
        entity.expiredAt = snapshot.expiredAt();
        snapshot.insertedMoney().forEach(denomination ->
                entity.insertedMoney.merge(denomination, 1, Integer::sum));
        return entity;
    }

    TransactionSnapshot toSnapshot() {
        ArrayList<Denomination> denominations = new ArrayList<>();
        insertedMoney.forEach((denomination, quantity) -> {
            for (int index = 0; index < quantity; index++) {
                denominations.add(denomination);
            }
        });
        return new TransactionSnapshot(
                new com.company.vendingmachine.vending.domain.model.TransactionId(id),
                status,
                denominations,
                startedAt,
                completedAt,
                refundedAt,
                expiredAt);
    }
}
