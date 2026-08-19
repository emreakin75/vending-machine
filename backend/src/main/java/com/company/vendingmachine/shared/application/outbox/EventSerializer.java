package com.company.vendingmachine.shared.application.outbox;

import com.company.vendingmachine.shared.domain.event.DomainEvent;

public interface EventSerializer {

    String serialize(DomainEvent event);
}
