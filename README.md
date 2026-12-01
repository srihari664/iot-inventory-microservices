# IoT Inventory Microservices

A portfolio project modeling a vending-inventory reliability problem: devices report dispenses over an unreliable network, and messages may be delivered more than once or arrive out of order. If every report blindly decrements stock, inventory drifts. If an old report overwrites a newer device state, the operator can miss a low-stock condition and a product may appear available when it is not.

## Real-world scenario

A synthetic vending device dispenses three units of an item and sends an event. The network times out, so the device retries. A naive inventory consumer applies the same dispense twice. Separately, a delayed older report might arrive after newer telemetry and incorrectly move stock state backwards. This repository demonstrates event IDs for deduplication, monotonically increasing per-device sequence numbers, a transaction that stores the event and stock movement with the inventory decrement, and a low-stock signal derived from the configured threshold.

The demo uses fictional device IDs, item IDs, and inventory only. It is not connected to a real vending fleet, employer system, or customer data.

## First milestone: device ingestion and one inventory movement

The first milestone is a Java/Spring Boot API accepting synthetic device ID, event ID, sequence, item ID, and dispense count. `POST /api/v1/device-events` validates the request. New events update inventory and record one stock movement in a PostgreSQL transaction. Repeating the same event returns a deterministic duplicate response without another decrement. Reusing an event ID with different content or submitting an out-of-order sequence returns `409 Conflict`. Stock cannot go negative; the transaction rolls back if the dispense cannot be applied. The response indicates when stock is at or below the item’s low-stock threshold.

### Example request

```http
POST /api/v1/device-events
Content-Type: application/json

{
  "deviceId": "device-01",
  "eventId": "event-0001",
  "sequence": 1,
  "dispenseCount": 3,
  "itemId": "item-01"
}
```

A successful new event returns `202 Accepted` and a movement receipt. A replay returns `200 OK`, the same deterministic movement ID, and current remaining stock. `deviceId`, `eventId`, and `itemId` are restricted to safe ASCII identifiers; the API does not accept paths, commands, or payload-driven code.

## Technology choices

| Technology | Why it is used |
|---|---|
| Java 21 | Typed event and inventory domain with explicit validation rules. |
| Spring Boot 3 / Spring MVC | REST ingestion endpoint and request validation. |
| PostgreSQL | Durable event IDs, device sequence cursor, inventory state, and movement history in one local transaction. |
| Spring JDBC | Explicit SQL for atomic sequence claims and conditional stock decrement; the concurrency boundary stays visible. |
| Flyway | Versioned schema and synthetic seed inventory. |
| Maven | Reproducible Java build, as in the other portfolio service project. |
| Testcontainers | PostgreSQL integration tests for duplicate events, ordering, low stock, and rollback. |
| Docker Compose | Repeatable local PostgreSQL setup. |
| Kafka (later milestone) | Separate telemetry ingestion from inventory consumption after the single-database consistency path is proven. It is not needed to make the first database write atomic. |

The first implementation deliberately begins with a transactional PostgreSQL ingest path rather than adding Kafka before its delivery and consumer semantics are tested. The planned second milestone introduces Kafka and a separately owned inventory-service schema, including replay safety and stale-report protection at the consumer. Docker/Kubernetes deployment, a Dubbo adapter, and any AKS guide are later scope and will be described as verified only after they run.

## Run locally

Requirements: Java 21, Maven 3.9+, and Docker with its daemon running.

```shell
docker compose up -d postgres
mvn test
```

The database listens on host port `5433`; the application uses `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` environment variables. Compose values are dummy local-only credentials. Do not commit credentials or real fleet data.

## Current limitations and next steps

This first slice is a single service with a PostgreSQL transaction; it is not yet a multi-service Kafka architecture. Kafka publication/consumption, consumer-side deduplication, notifications, Helm/Kubernetes, OpenBao, flagd, Dubbo, and AKS are future milestones, not present capabilities. The low-stock result is an API field, not a notification delivery guarantee. See `docs/ai/CURRENT_STATE.md` for checks actually run.

## License

No license has been selected. Until one is added, standard copyright restrictions apply; do not assume the code is licensed for reuse.

## Concurrency verification status

PostgreSQL Testcontainers tests now include simultaneous retries of the same event and two different events contending for the same device sequence. They verify that only one stock movement is written and that the losing request receives the appropriate duplicate/conflict outcome. These tests require PostgreSQL and Docker and have not been run in the current environment. See `docs/ai/CURRENT_STATE.md`; do not treat test presence as a passing verification result.
