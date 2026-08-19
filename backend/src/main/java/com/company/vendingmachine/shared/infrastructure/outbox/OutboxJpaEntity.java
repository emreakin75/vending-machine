package com.company.vendingmachine.shared.infrastructure.outbox;

import com.company.vendingmachine.shared.application.outbox.OutboxMessage;
import com.company.vendingmachine.shared.application.outbox.OutboxStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_event")
class OutboxJpaEntity {

    @Id
    private UUID id;

    @Column(name = "aggregate_id", nullable = false, length = 64)
    private String aggregateId;

    @Column(name = "event_type", nullable = false, length = 120)
    private String eventType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OutboxStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    protected OutboxJpaEntity() {
    }

    static OutboxJpaEntity from(OutboxMessage message) {
        OutboxJpaEntity entity = new OutboxJpaEntity();
        entity.id = message.id();
        entity.aggregateId = message.aggregateId();
        entity.eventType = message.eventType();
        entity.payload = message.payload();
        entity.status = message.status();
        entity.createdAt = message.createdAt();
        entity.publishedAt = message.publishedAt();
        entity.retryCount = message.retryCount();
        entity.lastError = message.lastError();
        return entity;
    }

    OutboxMessage toDomain() {
        return OutboxMessage.restore(
                id,
                aggregateId,
                eventType,
                payload,
                createdAt,
                status,
                publishedAt,
                retryCount,
                lastError);
    }
}
