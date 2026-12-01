# ADR 0001: Apply a device event and stock movement in one PostgreSQL transaction

- Status: Accepted for the first milestone
- Date: 2026-12-01

## Context

Vending devices communicate over networks that can time out and retry. Duplicate deliveries can decrement stock more than once. Reports may arrive out of order, and blind state replacement can hide a newer inventory condition. A device event, inventory mutation, and movement audit record must not be partially committed.

## Decision

For the first milestone, use PostgreSQL as the transactional source of truth. Claim a strictly increasing sequence per device in a row update, persist the unique `(device_id, event_id)` event, decrement stock conditionally, and persist the stock movement in one transaction. Replays with matching content return the deterministic movement ID without another decrement. Reuse of an event ID with different content and stale/duplicate sequence claims return a conflict. The low-stock threshold is stored per item and evaluated from the resulting stock.

## Consequences

The first correctness boundary is visible and testable without an external broker. PostgreSQL uniqueness and row updates serialize event claims; rollback keeps the event, sequence cursor, movement, and inventory consistent when the stock decrement fails. Kafka is deferred until a separate consumer/service boundary is implemented and its replay guarantees are tested. This first API does not authenticate devices and is not suitable for real vending machines or untrusted networks.

## Alternatives considered

- Decrement stock directly for every HTTP message: rejected because duplicate deliveries double-count.
- Trust device sequence by overwriting inventory with the newest report: rejected because older messages may arrive late and counts may not be authoritative snapshots.
- Add Kafka before proving database consumer idempotency: deferred; the broker alone does not prevent duplicate stock movements.
- Add a standalone notification service for low-stock immediately: deferred; the first milestone exposes the threshold state in the response.

## Revisit when

The API and inventory write path are stable and independently deployable. Then add Kafka with consumer-side event deduplication and one stock movement per source event, and measure whether service/schema separation provides a justified operational benefit.
