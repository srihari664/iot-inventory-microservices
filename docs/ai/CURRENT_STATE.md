# Current state

Updated: 2026-12-01

## Status

`iot-inventory-microservices` is in progress as the third portfolio project. `billing-ledger-service` and `automation-control-plane` are also in progress; the final two projects remain pending.

## Implemented in this initial slice

- Public README explains the modeled duplicate/out-of-order vending telemetry problem and why the first milestone uses PostgreSQL transactions before Kafka.
- Java 21/Spring Boot 3 Maven project with `POST /api/v1/device-events`.
- Validated synthetic device, event, sequence, dispense count, and item fields.
- Flyway schema for per-item stock/threshold, device sequence cursor, event deduplication, and stock movement audit.
- Transactional JDBC adapter with idempotent replay, stale/conflicting sequence handling, conditional non-negative stock decrement, and low-stock result.
- Unit/API tests and PostgreSQL Testcontainers tests for duplicate handling, out-of-order sequences, low stock, and negative-stock rollback.
- ADR explaining the database transaction boundary and deferring Kafka to a measured later milestone.

## Not implemented

- Kafka event publication/consumer service, notifications, Docker/Kubernetes verification, Helm, OpenBao, flagd, Dubbo, and AKS.
- Device authentication/authorization; this is a local educational demo only.

## Validation

- Environment: Java 21.0.5, Maven 3.9.9, Docker CLI installed.
- `mvn -o test` cannot resolve Spring Boot 3.4.1 parent POM from the existing Maven cache. Offline mode prevents dependency downloads; Java tests are unverified.
- Docker daemon is unavailable, so PostgreSQL/Testcontainers tests have not run.
- No Java build or database integration test is claimed as passing.

## Next steps

1. With approval for dependency resolution and Docker available, run `mvn test` and the PostgreSQL Testcontainers suite; fix any compile/runtime failures.
2. Add a concurrent same-event and same-sequence race test against PostgreSQL.
3. Implement a Kafka inventory-consumer milestone only after local transactional correctness is verified.
4. Add CI and deployment checks only after they run successfully.
