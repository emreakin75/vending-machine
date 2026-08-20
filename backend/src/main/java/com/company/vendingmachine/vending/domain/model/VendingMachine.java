package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.product.domain.model.Product;
import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.shared.domain.event.DomainEvent;
import com.company.vendingmachine.shared.domain.event.EventMetadata;
import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.event.ChangeReturned;
import com.company.vendingmachine.vending.domain.event.MoneyAccepted;
import com.company.vendingmachine.vending.domain.event.MoneyRefunded;
import com.company.vendingmachine.vending.domain.event.ProductDispensed;
import com.company.vendingmachine.vending.domain.event.ProductSelected;
import com.company.vendingmachine.vending.domain.event.PurchaseCompleted;
import com.company.vendingmachine.vending.domain.event.StockDepleted;
import com.company.vendingmachine.vending.domain.event.TransactionExpired;
import com.company.vendingmachine.vending.domain.event.TransactionStarted;
import com.company.vendingmachine.vending.domain.service.ChangeCalculator;
import com.company.vendingmachine.vending.domain.service.TransactionExpirationPolicy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Aggregate root that owns machine slots and protects stock invariants.
 */
public final class VendingMachine {

    private final MachineId id;
    private final MachineSerialNumber serialNumber;
    private final Map<SlotCode, Slot> slots = new LinkedHashMap<>();
    private final CashInventory cashInventory = CashInventory.empty();
    private final List<DomainEvent> domainEvents = new ArrayList<>();
    private MachineStatus status;
    private VendingTransaction currentTransaction;
    private long version;

    private VendingMachine(MachineId id, MachineSerialNumber serialNumber, MachineStatus status, long version) {
        this.id = Objects.requireNonNull(id, "Machine id cannot be null");
        this.serialNumber = Objects.requireNonNull(serialNumber, "Machine serial number cannot be null");
        this.status = Objects.requireNonNull(status, "Machine status cannot be null");
        if (version < 0) {
            throw new IllegalArgumentException("Machine version cannot be negative");
        }
        this.version = version;
    }

    public static VendingMachine create(MachineId id, MachineSerialNumber serialNumber) {
        return new VendingMachine(id, serialNumber, MachineStatus.ACTIVE, 0);
    }

    public static VendingMachine restore(VendingMachineSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "Machine snapshot cannot be null");
        VendingMachine machine = new VendingMachine(
                snapshot.id(), snapshot.serialNumber(), snapshot.status(), snapshot.version());
        snapshot.slots().forEach(slot -> machine.addSlot(
                slot.id(), slot.code(), slot.productId(), slot.quantity()));
        snapshot.cashQuantities().forEach((denomination, quantity) -> {
            if (quantity > 0) {
                machine.refillCash(denomination, quantity);
            }
        });
        if (snapshot.currentTransaction() != null) {
            machine.currentTransaction = VendingTransaction.restore(snapshot.currentTransaction());
        }
        return machine;
    }

    public void addSlot(SlotId slotId, SlotCode slotCode, ProductId productId, int initialQuantity) {
        addSlotInternal(slotId, slotCode, productId, initialQuantity);
    }

    public void addEmptySlot(SlotId slotId, SlotCode slotCode) {
        addSlotInternal(slotId, slotCode, null, 0);
    }

    private void addSlotInternal(SlotId slotId, SlotCode slotCode, ProductId productId, int initialQuantity) {
        Objects.requireNonNull(slotId, "Slot id cannot be null");
        Objects.requireNonNull(slotCode, "Slot code cannot be null");
        if (slots.containsKey(slotCode)) {
            throw new IllegalArgumentException("Slot code already exists: " + slotCode);
        }
        boolean duplicateId = slots.values().stream().anyMatch(slot -> slot.id().equals(slotId));
        if (duplicateId) {
            throw new IllegalArgumentException("Slot id already exists: " + slotId);
        }
        slots.put(slotCode, new Slot(slotId, slotCode, productId, initialQuantity));
    }

    public void assignProductToSlot(SlotCode slotCode, ProductId productId, int quantity) {
        requiredSlot(slotCode).assignProduct(productId, quantity);
    }

    public void clearSlotProduct(SlotCode slotCode) {
        requiredSlot(slotCode).clearProduct();
    }

    public void removeSlot(SlotCode slotCode) {
        Objects.requireNonNull(slotCode, "Slot code cannot be null");
        if (slots.remove(slotCode) == null) {
            throw new IllegalArgumentException("Slot does not exist: " + slotCode);
        }
    }

    public void refillSlot(SlotCode slotCode, int amount) {
        requiredSlot(slotCode).refill(amount);
    }

    public void decreaseStock(SlotCode slotCode) {
        requiredSlot(slotCode).decreaseStock();
    }

    public void refillCash(Denomination denomination, int amount) {
        cashInventory.refill(denomination, amount);
    }

    public CashInventory cashInventory() {
        return cashInventory;
    }

    public PurchaseResult selectProduct(
            TransactionId transactionId,
            SlotCode slotCode,
            Product product,
            ChangeCalculator changeCalculator,
            Instant completedAt) {
        requireActiveMachine();
        Objects.requireNonNull(product, "Product cannot be null");
        Objects.requireNonNull(changeCalculator, "Change calculator cannot be null");
        Objects.requireNonNull(completedAt, "Completion time cannot be null");

        VendingTransaction transaction = requiredTransaction(transactionId);
        Slot slot = requiredSlot(slotCode);
        validateProductSelection(slot, product);
        if (!slot.isAvailable()) {
            throw new VendingDomainException(
                    VendingErrorCode.PRODUCT_OUT_OF_STOCK,
                    "Product is out of stock in slot: " + slotCode);
        }
        if (!transaction.balance().isGreaterThanOrEqualTo(product.price())) {
            throw new VendingDomainException(
                    VendingErrorCode.INSUFFICIENT_BALANCE,
                    "Insufficient balance for product: " + product.name());
        }

        Money requiredChange = transaction.balance().subtract(product.price());
        CashInventory settlementCash = cashInventory.copyWith(transaction.insertedMoney());
        Change change = changeCalculator.calculate(requiredChange, settlementCash)
                .orElseThrow(() -> new VendingDomainException(
                        VendingErrorCode.CHANGE_NOT_AVAILABLE,
                        "Exact change is not available: " + requiredChange));

        slot.decreaseStock();
        cashInventory.deposit(transaction.insertedMoney());
        cashInventory.withdraw(change);
        transaction.complete(completedAt);

        PurchaseResult result = new PurchaseResult(
                transaction.id(),
                product.id(),
                product.name(),
                slot.code(),
                product.price(),
                change,
                completedAt);
        domainEvents.add(new ProductSelected(
                eventMetadata(completedAt), transaction.id(), product.id(), slot.code()));
        domainEvents.add(new ProductDispensed(
                eventMetadata(completedAt), transaction.id(), product.id(), slot.code(), slot.quantity()));
        if (!slot.isAvailable()) {
            domainEvents.add(new StockDepleted(eventMetadata(completedAt), product.id(), slot.code()));
        }
        if (!change.isEmpty()) {
            domainEvents.add(new ChangeReturned(eventMetadata(completedAt), transaction.id(), change));
        }
        domainEvents.add(new PurchaseCompleted(
                eventMetadata(completedAt),
                transaction.id(),
                product.id(),
                product.name(),
                product.price(),
                change));
        return result;
    }

    public VendingTransaction startTransaction(TransactionId transactionId, Instant startedAt) {
        requireActiveMachine();
        Objects.requireNonNull(transactionId, "Transaction id cannot be null");
        if (currentTransaction != null && currentTransaction.status() == TransactionStatus.ACTIVE) {
            throw new IllegalStateException("Machine already has an active transaction");
        }
        currentTransaction = new VendingTransaction(transactionId, startedAt);
        domainEvents.add(new TransactionStarted(eventMetadata(startedAt), transactionId));
        return currentTransaction;
    }

    public Money insertMoney(TransactionId transactionId, Denomination denomination, Instant acceptedAt) {
        requireActiveMachine();
        Objects.requireNonNull(acceptedAt, "Money acceptance time cannot be null");
        VendingTransaction transaction = requiredTransaction(transactionId);
        transaction.insertMoney(denomination);
        domainEvents.add(new MoneyAccepted(
                eventMetadata(acceptedAt), transactionId, denomination, transaction.balance()));
        return transaction.balance();
    }

    public Optional<VendingTransaction> currentTransaction() {
        return Optional.ofNullable(currentTransaction);
    }

    public RefundResult refund(TransactionId transactionId, Instant refundedAt) {
        requireActiveMachine();
        VendingTransaction transaction = matchingTransaction(transactionId);
        boolean alreadyRefunded = transaction.status() == TransactionStatus.REFUNDED;
        RefundResult result = transaction.refund(refundedAt);
        if (!alreadyRefunded) {
            domainEvents.add(new MoneyRefunded(
                    eventMetadata(result.refundedAt()), transactionId, result.returnedMoney()));
        }
        return result;
    }

    public Optional<ExpirationResult> expireTransaction(
            TransactionId transactionId,
            Instant now,
            TransactionExpirationPolicy expirationPolicy) {
        Objects.requireNonNull(expirationPolicy, "Expiration policy cannot be null");
        VendingTransaction transaction = matchingTransaction(transactionId);
        transaction.requireActive();
        if (!expirationPolicy.isExpired(transaction, now)) {
            return Optional.empty();
        }
        ExpirationResult result = transaction.expire(now);
        domainEvents.add(new TransactionExpired(eventMetadata(now), transactionId, result.returnedMoney()));
        return Optional.of(result);
    }

    public List<DomainEvent> pullDomainEvents() {
        List<DomainEvent> pulledEvents = List.copyOf(domainEvents);
        domainEvents.clear();
        return pulledEvents;
    }

    public Optional<Slot> slot(SlotCode slotCode) {
        Objects.requireNonNull(slotCode, "Slot code cannot be null");
        return Optional.ofNullable(slots.get(slotCode));
    }

    public Collection<Slot> slots() {
        return java.util.List.copyOf(slots.values());
    }

    public void activate() {
        status = MachineStatus.ACTIVE;
    }

    public void deactivate() {
        status = MachineStatus.INACTIVE;
    }

    public MachineId id() {
        return id;
    }

    public MachineSerialNumber serialNumber() {
        return serialNumber;
    }

    public MachineStatus status() {
        return status;
    }

    public long version() {
        return version;
    }

    public VendingMachineSnapshot snapshot() {
        List<SlotSnapshot> slotSnapshots = slots.values().stream()
                .map(slot -> new SlotSnapshot(slot.id(), slot.code(), slot.productId(), slot.quantity()))
                .toList();
        TransactionSnapshot transactionSnapshot = currentTransaction == null
                ? null
                : currentTransaction.snapshot();
        return new VendingMachineSnapshot(
                id,
                serialNumber,
                status,
                version,
                slotSnapshots,
                cashInventory.quantities(),
                transactionSnapshot);
    }

    private Slot requiredSlot(SlotCode slotCode) {
        Objects.requireNonNull(slotCode, "Slot code cannot be null");
        Slot slot = slots.get(slotCode);
        if (slot == null) {
            throw new IllegalArgumentException("Slot does not exist: " + slotCode);
        }
        return slot;
    }

    private VendingTransaction requiredTransaction(TransactionId transactionId) {
        VendingTransaction transaction = matchingTransaction(transactionId);
        transaction.requireActive();
        return transaction;
    }

    private VendingTransaction matchingTransaction(TransactionId transactionId) {
        Objects.requireNonNull(transactionId, "Transaction id cannot be null");
        if (currentTransaction == null || !currentTransaction.id().equals(transactionId)) {
            throw new IllegalArgumentException("Transaction does not belong to this machine: " + transactionId);
        }
        return currentTransaction;
    }

    private void validateProductSelection(Slot slot, Product product) {
        if (!product.isActive()) {
            throw new VendingDomainException(
                    VendingErrorCode.PRODUCT_INACTIVE,
                    "Product is not active: " + product.id());
        }
        if (!slot.productId().equals(product.id())) {
            throw new VendingDomainException(
                    VendingErrorCode.PRODUCT_NOT_ASSIGNED_TO_SLOT,
                    "Product is not assigned to slot: " + slot.code());
        }
    }

    private void requireActiveMachine() {
        if (status != MachineStatus.ACTIVE) {
            throw new IllegalStateException("Vending machine is not active: " + serialNumber);
        }
    }

    private EventMetadata eventMetadata(Instant occurredAt) {
        return EventMetadata.create(id, occurredAt);
    }
}
