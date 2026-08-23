package com.company.vendingmachine.shared.infrastructure.outbox;

import com.company.vendingmachine.shared.application.outbox.OutboxBatchPublisher;
import com.company.vendingmachine.shared.application.outbox.OutboxBatchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * Polls and publishes committed outbox events independently from customer requests.
 */
@Component
@ConditionalOnProperty(
        name = "outbox.publisher.enabled",
        havingValue = "true",
        matchIfMissing = true)
public class OutboxPublishingWorker {

    private static final Logger LOGGER = LoggerFactory.getLogger(OutboxPublishingWorker.class);

    private final OutboxBatchPublisher publisher;
    private final Clock clock;
    private final int batchSize;
    private final int maximumRetries;

    public OutboxPublishingWorker(
            OutboxBatchPublisher publisher,
            Clock clock,
            @Value("${outbox.publisher.batch-size:50}") int batchSize,
            @Value("${outbox.publisher.maximum-retries:5}") int maximumRetries) {
        if (batchSize <= 0) {
            throw new IllegalArgumentException("Outbox batch size must be positive");
        }
        if (maximumRetries <= 0) {
            throw new IllegalArgumentException("Outbox maximum retries must be positive");
        }
        this.publisher = publisher;
        this.clock = clock;
        this.batchSize = batchSize;
        this.maximumRetries = maximumRetries;
    }

    @Scheduled(
            fixedDelayString = "${outbox.publisher.fixed-delay-ms:1000}",
            initialDelayString = "${outbox.publisher.initial-delay-ms:1000}")
    @Transactional
    public void publishPendingEvents() {
        OutboxBatchResult result = publisher.publishNextBatch(
                batchSize, maximumRetries, clock.instant());
        if (result.attempted() > 0) {
            LOGGER.info(
                    "outbox_batch_processed attempted={} published={} failed={}",
                    result.attempted(),
                    result.published(),
                    result.failed());
        }
    }
}
