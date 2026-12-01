package dev.srihari.iot;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TelemetryIngestServiceTest {
    @Test
    void acceptsNewDispenseEventAndReturnsRecordedInventoryMovement() {
        AtomicInteger writes = new AtomicInteger();
        TelemetryIngestService service = new TelemetryIngestService(event -> {
            writes.incrementAndGet();
            return new TelemetryIngestService.IngestResult(UUID.fromString("00000000-0000-0000-0000-000000000001"),
                    event.eventId(), "RECORDED", 7, false);
        });

        var result = service.ingest(validEvent());

        assertEquals("RECORDED", result.outcome());
        assertEquals(7, result.remainingStock());
        assertEquals(1, writes.get());
    }

    @Test
    void rejectsNegativeDispenseCountBeforePersistence() {
        AtomicInteger writes = new AtomicInteger();
        TelemetryIngestService service = new TelemetryIngestService(event -> {
            writes.incrementAndGet();
            throw new AssertionError("invalid telemetry must not be persisted");
        });
        var event = new DeviceEvent("device-01", "event-02", 2, -1, "item-01");

        assertThrows(IllegalArgumentException.class, () -> service.ingest(event));
        assertEquals(0, writes.get());
    }

    @Test
    void rejectsInvalidSequenceBeforePersistence() {
        AtomicInteger writes = new AtomicInteger();
        TelemetryIngestService service = new TelemetryIngestService(event -> {
            writes.incrementAndGet();
            throw new AssertionError("invalid sequence must not be persisted");
        });
        var event = new DeviceEvent("device-01", "event-03", 0, 1, "item-01");

        assertThrows(IllegalArgumentException.class, () -> service.ingest(event));
        assertEquals(0, writes.get());
    }

    private static DeviceEvent validEvent() {
        return new DeviceEvent("device-01", "event-01", 1, 3, "item-01");
    }
}
