package com.company.vendingmachine.vending.domain.event;

import com.company.vendingmachine.product.domain.model.Product;
import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.shared.domain.event.DomainEvent;
import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.model.Denomination;
import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.MachineSerialNumber;
import com.company.vendingmachine.vending.domain.model.SlotCode;
import com.company.vendingmachine.vending.domain.model.SlotId;
import com.company.vendingmachine.vending.domain.model.TransactionId;
import com.company.vendingmachine.vending.domain.model.VendingDomainException;
import com.company.vendingmachine.vending.domain.model.VendingMachine;
import com.company.vendingmachine.vending.domain.service.BoundedChangeCalculator;
import com.company.vendingmachine.vending.domain.service.TransactionExpirationPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VendingMachineDomainEventTest {

    private static final MachineId MACHINE_ID = MachineId.of("c6263085-9ac5-4d90-a4a7-287f8ebbcaa3");
    private static final TransactionId TRANSACTION_ID =
            TransactionId.of("18851e1f-843c-47fb-aebb-1c22499371dc");
    private static final ProductId PRODUCT_ID = ProductId.of("c01d9a21-7f03-44bd-a20a-7900ce10c244");
    private static final SlotCode SLOT_CODE = SlotCode.of("A1");
    private static final Instant STARTED_AT = Instant.parse("2026-08-19T12:00:00Z");
    private static final Instant ACCEPTED_AT = Instant.parse("2026-08-19T12:00:10Z");
    private static final Instant COMPLETED_AT = Instant.parse("2026-08-19T12:01:00Z");

    private VendingMachine machine;

    @BeforeEach
    void setUp() {
        machine = VendingMachine.create(MACHINE_ID, MachineSerialNumber.of("VM-001"));
    }

    @Test
    void recordsTransactionStartedAndMoneyAcceptedWithMetadata() {
        machine.startTransaction(TRANSACTION_ID, STARTED_AT);
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, ACCEPTED_AT);

        List<DomainEvent> events = machine.pullDomainEvents();

        assertThat(events).hasSize(2);
        assertThat(events.get(0)).isInstanceOfSatisfying(TransactionStarted.class, event -> {
            assertThat(event.aggregateId()).isEqualTo(MACHINE_ID);
            assertThat(event.transactionId()).isEqualTo(TRANSACTION_ID);
            assertThat(event.occurredAt()).isEqualTo(STARTED_AT);
            assertThat(event.eventType()).isEqualTo("TransactionStarted");
        });
        assertThat(events.get(1)).isInstanceOfSatisfying(MoneyAccepted.class, event -> {
            assertThat(event.denomination()).isEqualTo(Denomination.TWENTY);
            assertThat(event.balance()).isEqualTo(Money.of(20));
            assertThat(event.occurredAt()).isEqualTo(ACCEPTED_AT);
        });
        assertThat(events).extracting(DomainEvent::eventId).doesNotHaveDuplicates();
        assertThat(machine.pullDomainEvents()).isEmpty();
    }

    @Test
    void successfulPurchaseRecordsOrderedFactsIncludingDepletedStock() {
        Product product = Product.create(PRODUCT_ID, "Coke", Money.of(35));
        machine.addSlot(SlotId.generate(), SLOT_CODE, PRODUCT_ID, 1);
        machine.refillCash(Denomination.FIVE, 1);
        machine.startTransaction(TRANSACTION_ID, STARTED_AT);
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, ACCEPTED_AT);
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, ACCEPTED_AT.plusSeconds(1));
        machine.pullDomainEvents();

        machine.selectProduct(
                TRANSACTION_ID, SLOT_CODE, product, new BoundedChangeCalculator(), COMPLETED_AT);

        assertThat(machine.pullDomainEvents())
                .extracting(DomainEvent::eventType)
                .containsExactly(
                        "ProductSelected",
                        "ProductDispensed",
                        "StockDepleted",
                        "ChangeReturned",
                        "PurchaseCompleted");
    }

    @Test
    void failedPurchaseDoesNotRecordEvents() {
        Product product = Product.create(PRODUCT_ID, "Coke", Money.of(35));
        machine.addSlot(SlotId.generate(), SLOT_CODE, PRODUCT_ID, 1);
        machine.startTransaction(TRANSACTION_ID, STARTED_AT);
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, ACCEPTED_AT);
        machine.pullDomainEvents();

        assertThatThrownBy(() -> machine.selectProduct(
                TRANSACTION_ID, SLOT_CODE, product, new BoundedChangeCalculator(), COMPLETED_AT))
                .isInstanceOf(VendingDomainException.class);
        assertThat(machine.pullDomainEvents()).isEmpty();
    }

    @Test
    void duplicateRefundRecordsSingleMoneyRefundedEvent() {
        machine.startTransaction(TRANSACTION_ID, STARTED_AT);
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, ACCEPTED_AT);
        machine.pullDomainEvents();

        machine.refund(TRANSACTION_ID, COMPLETED_AT);
        machine.refund(TRANSACTION_ID, COMPLETED_AT.plusSeconds(1));

        assertThat(machine.pullDomainEvents())
                .singleElement()
                .isInstanceOf(MoneyRefunded.class);
    }

    @Test
    void expirationRecordsReturnedMoney() {
        machine.startTransaction(TRANSACTION_ID, STARTED_AT);
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, ACCEPTED_AT);
        machine.pullDomainEvents();
        Instant expiredAt = STARTED_AT.plus(Duration.ofMinutes(5));

        machine.expireTransaction(
                TRANSACTION_ID,
                expiredAt,
                new TransactionExpirationPolicy(Duration.ofMinutes(5)));

        assertThat(machine.pullDomainEvents())
                .singleElement()
                .isInstanceOfSatisfying(TransactionExpired.class, event -> {
                    assertThat(event.returnedMoney().total()).isEqualTo(Money.of(20));
                    assertThat(event.occurredAt()).isEqualTo(expiredAt);
                });
    }
}
