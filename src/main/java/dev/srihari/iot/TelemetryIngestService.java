package dev.srihari.iot;

import java.util.Objects;
import java.util.UUID;

public final class TelemetryIngestService {
    private final TelemetryStore store;

    public TelemetryIngestService(TelemetryStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    public IngestResult ingest(DeviceEvent event) {
        Objects.requireNonNull(event, "event");
        requireSafeIdentifier(event.deviceId(), "deviceId", 64);
        requireSafeIdentifier(event.eventId(), "eventId", 100);
        requireSafeIdentifier(event.itemId(), "itemId", 64);
        if (event.sequence() < 1) {
            throw new IllegalArgumentException("sequence must be positive");
        }
        if (event.dispenseCount() < 0) {
            throw new IllegalArgumentException("dispenseCount must not be negative");
        }
        return store.record(event);
    }

    private static void requireSafeIdentifier(String value, String field, int maxLength) {
        if (value == null || !value.matches("^[A-Za-z0-9_-]{1," + maxLength + "}$")) {
            throw new IllegalArgumentException(field + " has an invalid format");
        }
    }

    public interface TelemetryStore {
        IngestResult record(DeviceEvent event);
    }

    public record IngestResult(UUID movementId, String eventId, String outcome, int remainingStock, boolean lowStock) {
        public IngestResult {
            Objects.requireNonNull(movementId, "movementId");
            Objects.requireNonNull(eventId, "eventId");
            Objects.requireNonNull(outcome, "outcome");
        }
    }
}
