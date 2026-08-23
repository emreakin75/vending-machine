package com.company.vendingmachine.integration;

import com.company.vendingmachine.product.domain.model.Product;
import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.product.domain.repository.ProductRepository;
import com.company.vendingmachine.shared.application.outbox.OutboxMessage;
import com.company.vendingmachine.shared.application.outbox.OutboxBatchPublisher;
import com.company.vendingmachine.shared.application.outbox.OutboxRepository;
import com.company.vendingmachine.shared.application.outbox.OutboxStatus;
import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.shared.application.idempotency.IdempotencyOperation;
import com.company.vendingmachine.shared.application.idempotency.IdempotencyRecord;
import com.company.vendingmachine.shared.application.idempotency.IdempotencyRepository;
import com.company.vendingmachine.shared.application.idempotency.IdempotencyScope;
import com.company.vendingmachine.vending.domain.model.Denomination;
import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.MachineSerialNumber;
import com.company.vendingmachine.vending.domain.model.SlotCode;
import com.company.vendingmachine.vending.domain.model.SlotId;
import com.company.vendingmachine.vending.domain.model.TransactionId;
import com.company.vendingmachine.vending.domain.model.VendingMachine;
import com.company.vendingmachine.vending.domain.service.BoundedChangeCalculator;
import com.company.vendingmachine.vending.domain.repository.VendingMachineRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "outbox.publisher.enabled=false")
@Testcontainers(disabledWithoutDocker = true)
@Transactional
class PostgreSqlPersistenceIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("vending_machine")
                    .withUsername("vending")
                    .withPassword("vending");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private VendingMachineRepository machineRepository;

    @Autowired
    private OutboxRepository outboxRepository;

    @Autowired
    private OutboxBatchPublisher outboxBatchPublisher;

    @Autowired
    private IdempotencyRepository idempotencyRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void liquibaseLoadsReviewerReadySeedData() {
        Integer products = jdbcClient.sql("SELECT COUNT(*) FROM product").query(Integer.class).single();
        Integer seededMachines = jdbcClient.sql("""
                SELECT COUNT(*) FROM vending_machine
                WHERE id = '20000000-0000-0000-0000-000000000001'
                """).query(Integer.class).single();
        Integer seededSlots = jdbcClient.sql("""
                SELECT COUNT(*) FROM machine_slot
                WHERE machine_id = '20000000-0000-0000-0000-000000000001'
                """).query(Integer.class).single();

        assertThat(products).isEqualTo(10);
        assertThat(seededMachines).isEqualTo(1);
        assertThat(seededSlots).isEqualTo(10);
        assertThat(machineRepository.findBySerialNumber("vm-001")).isPresent();
    }

    @Test
    void productRepositoryRoundTripsDomainModel() {
        Product product = Product.create(ProductId.generate(), "Test Product", Money.of(75));

        productRepository.save(product);
        Product restored = productRepository.findById(product.id()).orElseThrow();

        assertThat(restored.id()).isEqualTo(product.id());
        assertThat(restored.name()).isEqualTo("Test Product");
        assertThat(restored.price()).isEqualTo(Money.of(75));
        assertThat(restored.isActive()).isTrue();
    }

    @Test
    void vendingMachineRepositoryRoundTripsAggregateState() {
        VendingMachine machine = VendingMachine.create(MachineId.generate(), MachineSerialNumber.of("VM-TEST"));
        machine.addSlot(
                SlotId.generate(),
                SlotCode.of("A1"),
                ProductId.of("10000000-0000-0000-0000-000000000001"),
                3);
        machine.refillCash(Denomination.FIVE, 4);
        VendingMachine persistedMachine = machineRepository.save(machine);
        TransactionId transactionId = TransactionId.generate();
        persistedMachine.startTransaction(transactionId, Instant.parse("2026-08-19T12:00:00Z"));
        persistedMachine.insertMoney(
                transactionId, Denomination.TWENTY, Instant.parse("2026-08-19T12:00:01Z"));

        VendingMachine saved = machineRepository.save(persistedMachine);
        VendingMachine restored = machineRepository.findById(saved.id()).orElseThrow();

        assertThat(restored.serialNumber()).isEqualTo(MachineSerialNumber.of("VM-TEST"));
        assertThat(restored.slot(SlotCode.of("A1")).orElseThrow().quantity()).isEqualTo(3);
        assertThat(restored.cashInventory().quantity(Denomination.FIVE)).isEqualTo(4);
        assertThat(restored.currentTransaction().orElseThrow().insertedMoney())
                .containsExactly(Denomination.TWENTY);
    }

    @Test
    void vendingMachineRepositoryPersistsEmptyAndReassignedSlots() {
        VendingMachine machine = VendingMachine.create(
                MachineId.generate(), MachineSerialNumber.of("VM-SLOT-ADMIN"));
        machine.addEmptySlot(SlotId.generate(), SlotCode.of("C1"));

        VendingMachine saved = machineRepository.save(machine);
        VendingMachine restoredEmpty = machineRepository.findById(saved.id()).orElseThrow();
        assertThat(restoredEmpty.slot(SlotCode.of("C1")).orElseThrow().hasProduct()).isFalse();

        restoredEmpty.assignProductToSlot(
                SlotCode.of("C1"),
                ProductId.of("10000000-0000-0000-0000-000000000001"),
                6);
        machineRepository.save(restoredEmpty);

        VendingMachine restoredAssigned = machineRepository.findById(saved.id()).orElseThrow();
        assertThat(restoredAssigned.slot(SlotCode.of("C1")).orElseThrow().productId())
                .isEqualTo(ProductId.of("10000000-0000-0000-0000-000000000001"));
        assertThat(restoredAssigned.slot(SlotCode.of("C1")).orElseThrow().quantity()).isEqualTo(6);
    }

    @Test
    void outboxRepositoryRoundTripsJsonPayloadAndStatus() {
        OutboxMessage message = OutboxMessage.pending(
                UUID.randomUUID(),
                UUID.randomUUID().toString(),
                "TestEvent",
                "{\"value\":20}",
                Instant.parse("2026-08-19T12:00:00Z"));

        outboxRepository.saveAll(List.of(message));
        OutboxMessage restored = outboxRepository.findReadyForPublish(10, 3).getFirst();

        assertThat(restored.id()).isEqualTo(message.id());
        assertThat(restored.payload()).isEqualTo("{\"value\":20}");
        assertThat(restored.status()).isEqualTo(OutboxStatus.PENDING);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void outboxPublisherLogsAndMarksCommittedEventPublished() {
        UUID eventId = UUID.randomUUID();
        OutboxMessage message = OutboxMessage.pending(
                eventId,
                UUID.randomUUID().toString(),
                "TestEvent",
                "{\"value\":20}",
                Instant.parse("2026-08-19T12:00:00Z"));
        outboxRepository.saveAll(List.of(message));

        Instant publishedAt = Instant.parse("2026-08-19T12:01:00Z");
        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                outboxBatchPublisher.publishNextBatch(50, 5, publishedAt));

        OutboxMessage published = outboxRepository.findAll().stream()
                .filter(candidate -> candidate.id().equals(eventId))
                .findFirst()
                .orElseThrow();
        assertThat(published.status()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(published.publishedAt()).isEqualTo(publishedAt);
        assertThat(published.retryCount()).isZero();
    }

    @Test
    void idempotencyRepositoryRoundTripsScopedResponse() {
        IdempotencyScope scope = new IdempotencyScope(
                UUID.randomUUID(),
                MachineId.of("20000000-0000-0000-0000-000000000001"),
                TransactionId.generate(),
                IdempotencyOperation.INSERT_MONEY);
        IdempotencyRecord record = new IdempotencyRecord(
                UUID.randomUUID(),
                scope,
                "a".repeat(64),
                200,
                "{\"balance\":20}",
                Instant.parse("2026-08-19T12:00:00Z"));

        idempotencyRepository.save(record);

        assertThat(idempotencyRepository.findByScope(scope)).contains(record);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void optimisticLockAllowsOnlyOneConcurrentPurchaseOfLastItem() throws Exception {
        ProductId productId = ProductId.of("10000000-0000-0000-0000-000000000001");
        MachineId machineId = MachineId.generate();
        TransactionId transactionId = TransactionId.generate();
        VendingMachine machine = VendingMachine.create(
                machineId,
                MachineSerialNumber.of("VM-CONCURRENT-" + machineId.value().toString().substring(0, 8)));
        machine.addSlot(SlotId.generate(), SlotCode.of("A1"), productId, 1);
        machine = machineRepository.save(machine);
        machine.startTransaction(transactionId, Instant.now());
        machine.insertMoney(transactionId, Denomination.TWENTY, Instant.now());
        machine.insertMoney(transactionId, Denomination.FIVE, Instant.now());
        machineRepository.save(machine);

        CyclicBarrier bothAggregatesLoaded = new CyclicBarrier(2);
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<String> purchaseLastItem = () -> {
                try {
                    return transaction.execute(status -> {
                        VendingMachine loaded = machineRepository.findById(machineId).orElseThrow();
                        Product product = productRepository.findById(productId).orElseThrow();
                        await(bothAggregatesLoaded);
                        loaded.selectProduct(
                                transactionId,
                                SlotCode.of("A1"),
                                product,
                                new BoundedChangeCalculator(),
                                Instant.now());
                        machineRepository.save(loaded);
                        return "PURCHASED";
                    });
                } catch (OptimisticLockingFailureException exception) {
                    return "CONFLICT";
                }
            };

            Future<String> first = executor.submit(purchaseLastItem);
            Future<String> second = executor.submit(purchaseLastItem);

            assertThat(List.of(first.get(), second.get()))
                    .containsExactlyInAnyOrder("PURCHASED", "CONFLICT");
        }

        VendingMachine persisted = machineRepository.findById(machineId).orElseThrow();
        assertThat(persisted.slot(SlotCode.of("A1")).orElseThrow().quantity()).isZero();
    }

    private static void await(CyclicBarrier barrier) {
        try {
            barrier.await();
        } catch (Exception exception) {
            throw new IllegalStateException("Concurrent purchase barrier failed", exception);
        }
    }
}
