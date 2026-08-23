# System Architecture

## Context

This repository models a central management backend that can serve multiple vending machines. The physical actions are simulated inside the domain. In a production device, safety-critical operations would normally execute on an edge controller so sales can continue during a network outage; the central system would synchronize catalog, inventory, telemetry, and completed operations.

## System context

```mermaid
flowchart LR
    Customer[Customer] --> CustomerUI[Customer web UI]
    Operator[Operator] --> AdminUI[Admin web UI]
    CustomerUI --> Backend[Central vending backend]
    AdminUI --> Backend
    Backend --> Database[(PostgreSQL)]
    Backend -. future .-> Edge[Machine edge controller]
    Edge -. hardware ports .-> Hardware[Validator / dispenser]
```

All customer operations are machine-scoped under `/api/v1/machines/{machineId}`. This keeps the contract compatible with a fleet even though the seed data contains one machine.

## Container view

```mermaid
flowchart TB
    subgraph Browser
        CustomerPages[Next.js customer routes]
        AdminPages[Next.js admin route]
    end
    subgraph Application[Spring Boot modular monolith]
        API[REST adapters]
        UseCases[Application services]
        Domain[Domain model]
        Persistence[JPA adapters]
        Outbox[Outbox publisher boundary]
    end
    DB[(PostgreSQL 16)]

    CustomerPages -->|JSON /backend proxy| API
    AdminPages -->|JSON /backend proxy| API
    API --> UseCases
    UseCases --> Domain
    UseCases --> Persistence
    UseCases --> Outbox
    Persistence --> DB
    Outbox --> DB
```

Docker Compose runs PostgreSQL, the Spring Boot image, and the standalone Next.js image. Health checks gate startup order.

## Module and dependency boundaries

```mermaid
flowchart LR
    ProductAPI[product.api] --> ProductApp[product.application]
    ProductApp --> ProductDomain[product.domain]
    ProductInfra[product.infrastructure] --> ProductDomain

    VendingAPI[vending.api] --> VendingApp[vending.application]
    VendingApp --> VendingDomain[vending.domain]
    VendingApp --> ProductDomain
    VendingInfra[vending.infrastructure] --> VendingDomain

    ProductDomain --> SharedDomain[shared.domain]
    VendingDomain --> SharedDomain
    VendingApp --> SharedApp[shared.application]
    SharedInfra[shared.infrastructure] --> SharedApp
```

- Domain packages own behavior, value objects, events, and repository ports.
- Application services define use-case transaction boundaries and orchestration.
- REST DTOs and controllers remain in API adapters.
- JPA entities, Spring Data repositories, validators, OpenAPI, idempotency, and outbox storage are infrastructure adapters.
- Domain types do not depend on Spring, JPA, HTTP, or JSON.

## Synchronous core, asynchronous side effects

```mermaid
sequenceDiagram
    actor Customer
    participant API
    participant App as Application service
    participant Aggregate as VendingMachine
    participant DB as PostgreSQL
    participant Publisher as Outbox publisher

    Customer->>API: select product
    API->>App: use case
    App->>Aggregate: selectProduct(...)
    Aggregate-->>App: purchase + domain events
    App->>DB: state + purchase + outbox (one transaction)
    DB-->>Customer: committed response
    Publisher->>DB: poll pending events
    Publisher-->>Publisher: structured event log / future broker
```

The customer receives an immediate purchase result. Events separate non-critical side effects without making the sale itself eventually consistent. A broker is deliberately absent; the outbox is the stable integration seam.

## Deployment and scaling

Optimistic locking, database-backed idempotency, and `SKIP LOCKED` outbox claiming make correctness independent of a single JVM. Multiple backend replicas can share PostgreSQL, although production operation would also require secrets management, TLS, observability, admin authorization, and a clear edge synchronization protocol.
