# Contributing

Use synthetic device events and inventory only. Never commit device credentials, customer/fleet data, or employer-owned code.

Changes should explain which event-delivery or inventory failure they address. Preserve the invariants: one stock movement per device/event pair; stale sequence numbers cannot overwrite newer device state; stock never becomes negative; event, inventory update, and movement are committed atomically.

Run `mvn test` when dependencies are available. PostgreSQL integration tests require Docker. Update `docs/ai/CURRENT_STATE.md` only with checks actually run.

The initial version does not publish to Kafka or deploy to Kubernetes; do not claim those integrations work until implemented and tested.
