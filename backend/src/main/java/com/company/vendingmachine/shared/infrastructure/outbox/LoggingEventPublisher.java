package com.company.vendingmachine.shared.infrastructure.outbox;

import com.company.vendingmachine.shared.application.outbox.EventPublisher;
import com.company.vendingmachine.shared.application.outbox.OutboxMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Current event delivery adapter. It can be replaced by a broker-backed adapter
 * without changing the domain or the transactional outbox writer.
 */
@Component
public class LoggingEventPublisher implements EventPublisher {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoggingEventPublisher.class);

    @Override
    public void publish(OutboxMessage message) {
        Objects.requireNonNull(message, "Outbox message cannot be null");
        LOGGER.info(
                "domain_event_published eventId={} eventType={} aggregateId={} payload={}",
                message.id(),
                message.eventType(),
                message.aggregateId(),
                message.payload());
    }
}
