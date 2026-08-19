package com.company.vendingmachine.shared.infrastructure.outbox;

import com.company.vendingmachine.shared.application.outbox.OutboxStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface SpringDataOutboxRepository extends JpaRepository<OutboxJpaEntity, UUID> {

    List<OutboxJpaEntity> findByStatusInAndRetryCountLessThanOrderByCreatedAtAsc(
            Collection<OutboxStatus> statuses,
            int maximumRetries,
            Pageable pageable);
}
