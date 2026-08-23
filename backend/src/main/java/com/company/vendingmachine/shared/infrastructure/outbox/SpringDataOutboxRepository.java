package com.company.vendingmachine.shared.infrastructure.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

interface SpringDataOutboxRepository extends JpaRepository<OutboxJpaEntity, UUID> {

    @Query(value = """
            SELECT *
            FROM outbox_event
            WHERE status IN ('PENDING', 'FAILED')
              AND retry_count < :maximumRetries
            ORDER BY created_at ASC
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxJpaEntity> findReadyForPublish(
            @Param("batchSize") int batchSize,
            @Param("maximumRetries") int maximumRetries);
}
