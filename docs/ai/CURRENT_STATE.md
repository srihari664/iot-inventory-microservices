# Current state

Updated: 2026-12-01

## Status

`iot-inventory-microservices` is in progress as the third portfolio project. It is a Java 21 / Spring Boot service with an allowlisted synthetic telemetry path and PostgreSQL transaction design. It remains a single-service local demonstration, not a deployed fleet service.

## Implemented

- Java API with `POST /api/v1/device-events`, request validation, synthetic identifiers, deterministic movement IDs, and duplicate/stale/conflicting sequence behavior.
- Flyway schema and JDBC transaction for event deduplication, per-device monotonic sequence, non-negative stock, movement audit, and low-stock result.
- Unit, API, and PostgreSQL Testcontainers tests for basic replay/order/rollback behavior.
- Added PostgreSQL concurrency tests for same-event retries and different events competing for one device sequence.
- ADR explaining the database transaction boundary and deferring Kafka until transactional behavior is verified.

## Not implemented

- Kafka event publication/consumer service, notifications, Docker/Kubernetes verification, Helm, OpenBao, flagd, Dubbo, and AKS.
- Device authentication/authorization; this is a local educational demo only.
- A passing concurrent PostgreSQL test run; tests are present but were not executable in the current environment.

## Validation

- Environment: Java 21.0.5, Maven 3.9.9, Docker CLI installed; Docker daemon unavailable.
- Existing environment check: `mvn -o test` cannot resolve the Spring Boot 3.4.1 parent from the local cache; Flyway/PostgreSQL/Testcontainers dependencies are also missing. No dependency download was attempted.
- Docker/Testcontainers integration tests have not run. Do not claim successful Java build or database verification until those checks actually pass.

## Next steps

1. In an approved dependency-enabled environment with Docker, run `mvn test`; fix compile/runtime issues and execute the PostgreSQL concurrency tests.
2. If the race tests show a failure, correct the transaction-level event and sequence claiming behavior and rerun them.
3. Implement a Kafka inventory-consumer milestone only after database concurrency correctness is verified.
4. Add CI and deployment checks only after they run successfully.
