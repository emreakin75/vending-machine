package com.company.vendingmachine.vending.application;

import com.company.vendingmachine.product.domain.model.Product;
import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.product.domain.repository.ProductRepository;
import com.company.vendingmachine.shared.application.outbox.OutboxRepository;
import com.company.vendingmachine.shared.application.outbox.OutboxWriter;
import com.company.vendingmachine.shared.domain.event.DomainEvent;
import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.event.PurchaseCompleted;
import com.company.vendingmachine.vending.domain.model.Denomination;
import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.MachineSerialNumber;
import com.company.vendingmachine.vending.domain.model.PurchaseRecord;
import com.company.vendingmachine.vending.domain.model.SlotCode;
import com.company.vendingmachine.vending.domain.model.SlotId;
import com.company.vendingmachine.vending.domain.model.TransactionId;
import com.company.vendingmachine.vending.domain.model.VendingMachine;
import com.company.vendingmachine.vending.domain.repository.PurchaseRepository;
import com.company.vendingmachine.vending.domain.repository.VendingMachineRepository;
import com.company.vendingmachine.vending.domain.service.BoundedChangeCalculator;
import com.company.vendingmachine.vending.domain.service.TransactionExpirationPolicy;
import com.company.vendingmachine.vending.infrastructure.money.SupportedDenominationMoneyValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VendingMachineApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-08-19T12:01:00Z");
    private static final ProductId PRODUCT_ID = ProductId.generate();
    private static final TransactionId TRANSACTION_ID = TransactionId.generate();

    @Mock
    private VendingMachineRepository machineRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private PurchaseRepository purchaseRepository;
    @Mock
    private OutboxRepository outboxRepository;
    @Mock
    private OutboxWriter outboxWriter;

    private VendingMachineApplicationService service;

    @BeforeEach
    void setUp() {
        service = new VendingMachineApplicationService(
                machineRepository,
                productRepository,
                purchaseRepository,
                outboxRepository,
                outboxWriter,
                new MoneyInsertionService(new SupportedDenominationMoneyValidator()),
                new BoundedChangeCalculator(),
                new TransactionExpirationPolicy(Duration.ofMinutes(5)),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void purchasePersistsAggregateSnapshotAndOutboxEvents() {
        VendingMachine machine = preparedMachine();
        Product product = Product.create(PRODUCT_ID, "Coke", Money.of(35));
        when(machineRepository.findBySerialNumber("VM-001")).thenReturn(Optional.of(machine));
        when(productRepository.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        when(machineRepository.save(machine)).thenReturn(machine);

        service.selectProduct("VM-001", TRANSACTION_ID, SlotCode.of("A2"));

        verify(machineRepository).save(machine);
        verify(purchaseRepository).save(any(PurchaseRecord.class));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DomainEvent>> eventsCaptor = ArgumentCaptor.forClass(List.class);
        verify(outboxWriter).write(eventsCaptor.capture());
        assertThat(eventsCaptor.getValue()).anyMatch(PurchaseCompleted.class::isInstance);
    }

    private VendingMachine preparedMachine() {
        VendingMachine machine = VendingMachine.create(MachineId.generate(), MachineSerialNumber.of("VM-001"));
        machine.addSlot(SlotId.generate(), SlotCode.of("A2"), PRODUCT_ID, 2);
        machine.refillCash(Denomination.FIVE, 1);
        machine.startTransaction(TRANSACTION_ID, NOW.minusSeconds(60));
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, NOW.minusSeconds(50));
        machine.insertMoney(TRANSACTION_ID, Denomination.TWENTY, NOW.minusSeconds(40));
        machine.pullDomainEvents();
        return machine;
    }
}
