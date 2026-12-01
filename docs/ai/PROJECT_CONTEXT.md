# Project context

## Modeled issue

Vending-device telemetry can be retried or delayed. Applying duplicate dispense reports more than once corrupts inventory; allowing an old sequence to win can conceal the current stock state and a low-stock condition.

## Objective

Demonstrate a safe synthetic device-ingestion path: accept device ID, event ID, increasing sequence, item ID, and dispense count; apply a single stock movement per logical event; reject stale/conflicting reports; preserve non-negative inventory; report low-stock state.

## Stack and rationale

- Java 21 and Spring Boot 3 for a typed REST ingestion API.
- PostgreSQL/Flyway as the first transaction boundary and durable event/movement history.
- Spring JDBC for visible sequence and conditional inventory SQL.
- Maven for a reproducible build.
- Testcontainers/PostgreSQL for replay/order/rollback integration tests.
- Kafka is a follow-up when a separate inventory consumer/service is justified; it is not required for the initial transaction.
- Docker Compose provides a local PostgreSQL service when the daemon is running.

## First milestone acceptance criteria

- A valid synthetic dispense updates stock and creates exactly one stock movement.
- Replaying the same event returns a deterministic movement identifier and does not decrement stock again.
- Reusing an event ID with changed item/count returns a conflict.
- A stale device sequence cannot change inventory.
- A repeated sequence with a different event is rejected.
- Stock cannot become negative; failed mutation rolls back event and sequence state.
- Low-stock is computed from each item's configured threshold.

## Current limitations

No device authentication, Kafka, separately deployed inventory service, alert delivery, Kubernetes/Helm, OpenBao, flagd, Dubbo, or AKS deployment is part of the current slice. All seed inventory and device data are synthetic.
