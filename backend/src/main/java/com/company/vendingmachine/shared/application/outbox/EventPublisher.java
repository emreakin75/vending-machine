package com.company.vendingmachine.shared.application.outbox;

public interface EventPublisher {

    void publish(OutboxMessage message);
}
