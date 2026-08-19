package com.company.vendingmachine.shared.infrastructure.outbox;

import com.company.vendingmachine.shared.domain.event.EventMetadata;
import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.event.PurchaseCompleted;
import com.company.vendingmachine.vending.domain.model.Change;
import com.company.vendingmachine.vending.domain.model.Denomination;
import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.TransactionId;
import com.company.vendingmachine.product.domain.model.ProductId;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JacksonEventSerializerTest {

    @Test
    void serializesMetadataAndNestedDomainValueObjects() {
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        JacksonEventSerializer serializer = new JacksonEventSerializer(objectMapper);
        PurchaseCompleted event = new PurchaseCompleted(
                new EventMetadata(
                        UUID.fromString("4fed4004-4dba-490b-91f9-f1266bf23d52"),
                        MachineId.of("c6263085-9ac5-4d90-a4a7-287f8ebbcaa3"),
                        Instant.parse("2026-08-19T12:00:00Z")),
                TransactionId.of("18851e1f-843c-47fb-aebb-1c22499371dc"),
                ProductId.of("c01d9a21-7f03-44bd-a20a-7900ce10c244"),
                "Coke",
                Money.of(35),
                Change.of(Map.of(Denomination.FIVE, 1)));

        String payload = serializer.serialize(event);

        assertThat(payload)
                .contains("4fed4004-4dba-490b-91f9-f1266bf23d52")
                .contains("c6263085-9ac5-4d90-a4a7-287f8ebbcaa3")
                .contains("Coke")
                .contains("FIVE")
                .contains("35");
    }
}
