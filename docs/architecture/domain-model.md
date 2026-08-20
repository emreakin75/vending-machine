# Domain Model

## Aggregate boundaries

```mermaid
classDiagram
    class VendingMachine {
      MachineId id
      MachineSerialNumber serialNumber
      MachineStatus status
      long version
      startTransaction()
      insertMoney()
      selectProduct()
      refund()
      expireTransaction()
      refillSlot()
      refillCash()
    }
    class Slot {
      SlotCode code
      ProductId productId (optional)
      int quantity
      int capacity
    }
    class VendingTransaction {
      TransactionId id
      TransactionStatus status
      denominations escrow
      Instant expiresAt
    }
    class CashInventory {
      denominationCounts
    }
    class Product {
      ProductId id
      String name
      Money price
    }
    class PurchaseRecord {
      productNameSnapshot
      priceSnapshot
      insertedAmount
      changeAmount
    }

    VendingMachine *-- Slot
    VendingMachine *-- VendingTransaction
    VendingMachine *-- CashInventory
    Slot --> Product : references by id
    PurchaseRecord --> Product : immutable snapshot of sale
```

`VendingMachine` is the consistency boundary for slots, cash, and the active transaction. `Product` is a separate catalog aggregate. `PurchaseRecord` is append-only sale history and snapshots mutable catalog data.

A catalog product becomes purchasable only after an operator assigns it to a machine slot. Slots may be empty, assigned/reassigned with an explicit stock quantity, cleared, or removed through aggregate behavior; empty slots are excluded from the customer product list.

## Value objects and services

- `Money` carries amount and generic `UNIT` currency, rejects negative values, and protects arithmetic from overflow.
- `Denomination` restricts physical inputs to `5`, `10`, `20`, `50`, and `100`.
- Typed IDs and `SlotCode` prevent accidental identifier interchange.
- `MoneyValidator` is a port. The current adapter verifies supported logical denominations; real counterfeit/authenticity checking belongs to a hardware adapter.
- `BoundedChangeCalculator` searches the available denomination counts for exact change. It does not assume an unlimited cash supply or rely only on greedy selection.
- `TransactionExpirationPolicy` isolates the configurable timeout decision.

## Transaction state machine

```mermaid
stateDiagram-v2
    [*] --> ACTIVE: start
    ACTIVE --> ACTIVE: insert supported money
    ACTIVE --> COMPLETED: valid selection
    ACTIVE --> REFUNDED: refund
    ACTIVE --> EXPIRED: timeout evaluation
    COMPLETED --> [*]
    REFUNDED --> [*]
    EXPIRED --> [*]
```

Terminal transactions cannot accept money, select products, or be refunded again. Starting a transaction expires a stale active transaction first; otherwise a machine may have at most one active transaction.

## Purchase invariant sequence

For a selection to succeed, all checks and mutations occur through the aggregate:

1. Machine must be operational and transaction must be active.
2. Slot and referenced product must exist.
3. Slot stock must be positive.
4. Escrow balance must cover the product snapshot price.
5. Existing cash plus escrow must be able to produce exact change.
6. Exactly one stock item is removed.
7. Escrow is incorporated into cash and returned change is removed.
8. Transaction becomes `COMPLETED`, a purchase snapshot is produced, and domain events are raised.

If any precondition fails, no stock, cash, or escrow mutation survives.

## Escrow and refund

Inserted denominations stay on `VendingTransaction` while it is active. They are not freely available to another transaction. A refund returns the original denomination multiset, which avoids inventing a different change combination. Expiration follows the same integrity principle and raises an explicit event.

## Domain events

The aggregate raises `TransactionStarted`, `MoneyAccepted`, `ProductSelected`, `ProductDispensed`, `PurchaseCompleted`, `ChangeReturned`, `MoneyRefunded`, `TransactionExpired`, and `StockDepleted`. Events describe committed business facts; application code drains and persists them through the outbox in the same transaction as state changes.
