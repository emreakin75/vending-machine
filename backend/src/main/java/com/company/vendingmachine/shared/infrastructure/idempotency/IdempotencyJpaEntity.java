package com.company.vendingmachine.shared.infrastructure.idempotency;

import com.company.vendingmachine.shared.application.idempotency.IdempotencyOperation;
import com.company.vendingmachine.shared.application.idempotency.IdempotencyRecord;
import com.company.vendingmachine.shared.application.idempotency.IdempotencyScope;
import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.TransactionId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "idempotency_request",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_idempotency_scope",
                columnNames = {"idempotency_key", "machine_id", "transaction_id", "operation"}))
class IdempotencyJpaEntity {

    @Id
    private UUID id;

    @Column(name = "idempotency_key", nullable = false)
    private UUID idempotencyKey;

    @Column(name = "machine_id", nullable = false)
    private UUID machineId;

    @Column(name = "transaction_id")
    private UUID transactionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private IdempotencyOperation operation;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Column(name = "response_status", nullable = false)
    private int responseStatus;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "response_body", nullable = false, columnDefinition = "jsonb")
    private String responseBody;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IdempotencyJpaEntity() {
    }

    static IdempotencyJpaEntity from(IdempotencyRecord record) {
        IdempotencyJpaEntity entity = new IdempotencyJpaEntity();
        entity.id = record.id();
        entity.idempotencyKey = record.scope().key();
        entity.machineId = record.scope().machineId().value();
        entity.transactionId = record.scope().transactionId() == null
                ? null
                : record.scope().transactionId().value();
        entity.operation = record.scope().operation();
        entity.requestHash = record.requestHash();
        entity.responseStatus = record.responseStatus();
        entity.responseBody = record.responseBody();
        entity.createdAt = record.createdAt();
        return entity;
    }

    IdempotencyRecord toDomain() {
        return new IdempotencyRecord(
                id,
                new IdempotencyScope(
                        idempotencyKey,
                        new MachineId(machineId),
                        transactionId == null ? null : new TransactionId(transactionId),
                        operation),
                requestHash,
                responseStatus,
                responseBody,
                createdAt);
    }
}
