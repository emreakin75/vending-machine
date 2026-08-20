package com.company.vendingmachine.vending.application;

import com.company.vendingmachine.product.domain.model.Product;
import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.product.domain.repository.ProductRepository;
import com.company.vendingmachine.shared.application.ResourceNotFoundException;
import com.company.vendingmachine.shared.application.outbox.OutboxMessage;
import com.company.vendingmachine.shared.application.outbox.OutboxRepository;
import com.company.vendingmachine.shared.application.outbox.OutboxWriter;
import com.company.vendingmachine.shared.domain.event.DomainEvent;
import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.model.Denomination;
import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.PurchaseRecord;
import com.company.vendingmachine.vending.domain.model.PurchaseResult;
import com.company.vendingmachine.vending.domain.model.RefundResult;
import com.company.vendingmachine.vending.domain.model.Slot;
import com.company.vendingmachine.vending.domain.model.SlotCode;
import com.company.vendingmachine.vending.domain.model.SlotId;
import com.company.vendingmachine.vending.domain.model.TransactionId;
import com.company.vendingmachine.vending.domain.model.TransactionStatus;
import com.company.vendingmachine.vending.domain.model.VendingMachine;
import com.company.vendingmachine.vending.domain.model.VendingDomainException;
import com.company.vendingmachine.vending.domain.model.VendingErrorCode;
import com.company.vendingmachine.vending.domain.model.VendingTransaction;
import com.company.vendingmachine.vending.domain.repository.PurchaseRepository;
import com.company.vendingmachine.vending.domain.repository.VendingMachineRepository;
import com.company.vendingmachine.vending.domain.service.ChangeCalculator;
import com.company.vendingmachine.vending.domain.service.TransactionExpirationPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class VendingMachineApplicationService {

    private final VendingMachineRepository machineRepository;
    private final ProductRepository productRepository;
    private final PurchaseRepository purchaseRepository;
    private final OutboxRepository outboxRepository;
    private final OutboxWriter outboxWriter;
    private final MoneyInsertionService moneyInsertionService;
    private final ChangeCalculator changeCalculator;
    private final TransactionExpirationPolicy expirationPolicy;
    private final Clock clock;

    public VendingMachineApplicationService(
            VendingMachineRepository machineRepository,
            ProductRepository productRepository,
            PurchaseRepository purchaseRepository,
            OutboxRepository outboxRepository,
            OutboxWriter outboxWriter,
            MoneyInsertionService moneyInsertionService,
            ChangeCalculator changeCalculator,
            TransactionExpirationPolicy expirationPolicy,
            Clock clock) {
        this.machineRepository = machineRepository;
        this.productRepository = productRepository;
        this.purchaseRepository = purchaseRepository;
        this.outboxRepository = outboxRepository;
        this.outboxWriter = outboxWriter;
        this.moneyInsertionService = moneyInsertionService;
        this.changeCalculator = changeCalculator;
        this.expirationPolicy = expirationPolicy;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public VendingMachine getMachine(String machineIdentifier) {
        return findMachine(machineIdentifier);
    }

    @Transactional(readOnly = true)
    public List<VendingMachine> getMachines() {
        return machineRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<AvailableProduct> getAvailableProducts(String machineIdentifier) {
        VendingMachine machine = findMachine(machineIdentifier);
        return machine.slots().stream()
                .filter(Slot::hasProduct)
                .map(slot -> new AvailableProduct(
                        slot.code(),
                        slot.quantity(),
                        findProduct(slot.productId())))
                .toList();
    }

    @Transactional
    public VendingTransaction startTransaction(String machineIdentifier) {
        VendingMachine machine = findMachine(machineIdentifier);
        Instant now = clock.instant();
        expireCurrentTransactionIfNecessary(machine, now);
        VendingTransaction transaction = machine.startTransaction(TransactionId.generate(), now);
        persistMachineAndEvents(machine);
        return transaction;
    }

    @Transactional(readOnly = true)
    public VendingTransaction getTransaction(String machineIdentifier, TransactionId transactionId) {
        VendingMachine machine = findMachine(machineIdentifier);
        VendingTransaction transaction = machine.currentTransaction()
                .filter(current -> current.id().equals(transactionId))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Transaction not found: " + transactionId));
        return transaction;
    }

    @Transactional
    public Money insertMoney(String machineIdentifier, TransactionId transactionId, int value) {
        VendingMachine machine = findMachine(machineIdentifier);
        Money balance = moneyInsertionService.insert(machine, transactionId, value, clock.instant());
        persistMachineAndEvents(machine);
        return balance;
    }

    @Transactional
    public PurchaseResult selectProduct(
            String machineIdentifier,
            TransactionId transactionId,
            SlotCode slotCode) {
        VendingMachine machine = findMachine(machineIdentifier);
        Slot slot = machine.slot(slotCode)
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found: " + slotCode));
        if (!slot.hasProduct()) {
            throw new VendingDomainException(
                    VendingErrorCode.PRODUCT_NOT_ASSIGNED_TO_SLOT,
                    "No product is assigned to slot: " + slotCode);
        }
        Product product = findProduct(slot.productId());
        PurchaseResult result = machine.selectProduct(
                transactionId, slotCode, product, changeCalculator, clock.instant());
        List<DomainEvent> events = machine.pullDomainEvents();
        machineRepository.save(machine);
        purchaseRepository.save(PurchaseRecord.from(UUID.randomUUID(), machine.id(), result));
        outboxWriter.write(events);
        return result;
    }

    @Transactional
    public RefundResult refund(String machineIdentifier, TransactionId transactionId) {
        VendingMachine machine = findMachine(machineIdentifier);
        RefundResult result = machine.refund(transactionId, clock.instant());
        persistMachineAndEvents(machine);
        return result;
    }

    @Transactional
    public VendingMachine refillSlot(String machineIdentifier, SlotCode slotCode, int amount) {
        VendingMachine machine = findMachine(machineIdentifier);
        machine.refillSlot(slotCode, amount);
        return machineRepository.save(machine);
    }

    @Transactional
    public VendingMachine createSlot(
            String machineIdentifier,
            SlotCode slotCode,
            ProductId productId,
            int quantity) {
        VendingMachine machine = findMachine(machineIdentifier);
        if (productId == null) {
            if (quantity != 0) {
                throw new IllegalArgumentException("An empty slot must have zero stock");
            }
            machine.addEmptySlot(SlotId.generate(), slotCode);
        } else {
            requireActiveProduct(productId);
            machine.addSlot(SlotId.generate(), slotCode, productId, quantity);
        }
        return machineRepository.save(machine);
    }

    @Transactional
    public VendingMachine assignProductToSlot(
            String machineIdentifier,
            SlotCode slotCode,
            ProductId productId,
            int quantity) {
        VendingMachine machine = findMachine(machineIdentifier);
        requireActiveProduct(productId);
        machine.assignProductToSlot(slotCode, productId, quantity);
        return machineRepository.save(machine);
    }

    @Transactional
    public VendingMachine clearSlotProduct(String machineIdentifier, SlotCode slotCode) {
        VendingMachine machine = findMachine(machineIdentifier);
        machine.clearSlotProduct(slotCode);
        return machineRepository.save(machine);
    }

    @Transactional
    public VendingMachine removeSlot(String machineIdentifier, SlotCode slotCode) {
        VendingMachine machine = findMachine(machineIdentifier);
        machine.removeSlot(slotCode);
        return machineRepository.save(machine);
    }

    @Transactional
    public VendingMachine refillCash(
            String machineIdentifier,
            Denomination denomination,
            int amount) {
        VendingMachine machine = findMachine(machineIdentifier);
        machine.refillCash(denomination, amount);
        return machineRepository.save(machine);
    }

    @Transactional(readOnly = true)
    public List<Product> getProducts() {
        return productRepository.findAll();
    }

    @Transactional
    public Product createProduct(String name, Money price) {
        return productRepository.save(Product.create(ProductId.generate(), name, price));
    }

    @Transactional(readOnly = true)
    public List<PurchaseRecord> getPurchases(String machineIdentifier) {
        return purchaseRepository.findByMachineId(findMachine(machineIdentifier).id());
    }

    @Transactional(readOnly = true)
    public List<OutboxMessage> getOutboxMessages() {
        return outboxRepository.findAll();
    }

    private void expireCurrentTransactionIfNecessary(VendingMachine machine, Instant now) {
        machine.currentTransaction()
                .filter(transaction -> transaction.status() == TransactionStatus.ACTIVE)
                .ifPresent(transaction -> machine.expireTransaction(
                        transaction.id(), now, expirationPolicy));
    }

    private VendingMachine persistMachineAndEvents(VendingMachine machine) {
        List<DomainEvent> events = machine.pullDomainEvents();
        VendingMachine saved = machineRepository.save(machine);
        outboxWriter.write(events);
        return saved;
    }

    private VendingMachine findMachine(String identifier) {
        try {
            return machineRepository.findById(MachineId.of(identifier))
                    .orElseThrow(() -> machineNotFound(identifier));
        } catch (IllegalArgumentException exception) {
            return machineRepository.findBySerialNumber(identifier)
                    .orElseThrow(() -> machineNotFound(identifier));
        }
    }

    private Product findProduct(ProductId id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
    }

    private Product requireActiveProduct(ProductId id) {
        Product product = findProduct(id);
        if (!product.isActive()) {
            throw new IllegalArgumentException("Inactive product cannot be assigned to a slot: " + id);
        }
        return product;
    }

    private ResourceNotFoundException machineNotFound(String identifier) {
        return new ResourceNotFoundException("Vending machine not found: " + identifier);
    }
}
