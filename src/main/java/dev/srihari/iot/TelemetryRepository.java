package dev.srihari.iot;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Repository
public class TelemetryRepository implements TelemetryIngestService.TelemetryStore {
    private final JdbcTemplate jdbc;

    public TelemetryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public TelemetryIngestService.IngestResult record(DeviceEvent event) {
        var existing = jdbc.query("""
                        SELECT item_id, dispense_count FROM telemetry_events
                        WHERE device_id = ? AND event_id = ?
                        """, (row, index) -> new ExistingEvent(row.getString("item_id"),
                row.getInt("dispense_count")), event.deviceId(), event.eventId());
        if (!existing.isEmpty()) {
            var prior = existing.getFirst();
            if (!prior.itemId().equals(event.itemId()) || prior.dispenseCount() != event.dispenseCount()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "event ID was replayed with different content");
            }
            int current = stockFor(event.itemId());
            UUID movementId = movementId(event.deviceId(), event.eventId());
            return new TelemetryIngestService.IngestResult(movementId, event.eventId(), "DUPLICATE",
                    current, lowStock(event.itemId(), current));
        }

        UUID movementId = movementId(event.deviceId(), event.eventId());
        jdbc.update("""
                INSERT INTO device_sequences (device_id, last_sequence)
                VALUES (?, 0)
                ON CONFLICT (device_id) DO NOTHING
                """, event.deviceId());
        int claimed = jdbc.update("""
                UPDATE device_sequences SET last_sequence = ?
                WHERE device_id = ? AND last_sequence < ?
                """, event.sequence(), event.deviceId(), event.sequence());
        if (claimed == 0) {
            return resolveReplayOrStaleEvent(event, movementId);
        }
        jdbc.update("""
                INSERT INTO telemetry_events (device_id, event_id, sequence_number, item_id, dispense_count)
                VALUES (?, ?, ?, ?, ?)
                """, event.deviceId(), event.eventId(), event.sequence(), event.itemId(), event.dispenseCount());

        var stock = jdbc.query("""
                UPDATE inventory_items SET stock_count = stock_count - ?
                WHERE item_id = ? AND stock_count >= ? RETURNING stock_count
                """, (row, index) -> row.getInt(1), event.dispenseCount(), event.itemId(), event.dispenseCount())
                .stream().findFirst().orElseThrow(() ->
                        new IllegalStateException("item is missing or inventory would fall below zero"));

        jdbc.update("""
                INSERT INTO stock_movements (id, device_id, event_id, item_id, delta, remaining_stock)
                VALUES (?, ?, ?, ?, ?, ?)
                """, movementId, event.deviceId(), event.eventId(), event.itemId(), -event.dispenseCount(), stock);

        return new TelemetryIngestService.IngestResult(movementId, event.eventId(), "RECORDED",
                stock, lowStock(event.itemId(), stock));
    }

    private TelemetryIngestService.IngestResult resolveReplayOrStaleEvent(DeviceEvent event, UUID movementId) {
        var priorEvents = jdbc.query("""
                        SELECT item_id, dispense_count FROM telemetry_events
                        WHERE device_id = ? AND event_id = ?
                        """, (row, index) -> new ExistingEvent(row.getString("item_id"),
                row.getInt("dispense_count")), event.deviceId(), event.eventId());
        if (!priorEvents.isEmpty()) {
            var prior = priorEvents.getFirst();
            if (!prior.itemId().equals(event.itemId()) || prior.dispenseCount() != event.dispenseCount()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "event ID was replayed with different content");
            }
            int current = stockFor(event.itemId());
            return new TelemetryIngestService.IngestResult(movementId, event.eventId(), "DUPLICATE",
                    current, lowStock(event.itemId(), current));
        }
        var conflictingSequence = jdbc.query("""
                        SELECT event_id FROM telemetry_events WHERE device_id = ? AND sequence_number = ?
                        """, (row, index) -> row.getString("event_id"), event.deviceId(), event.sequence());
        if (!conflictingSequence.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "device sequence is already used by another event");
        }
        throw new StaleTelemetryException("sequence must be greater than the latest device sequence");
    }

    private static UUID movementId(String deviceId, String eventId) {
        return UUID.nameUUIDFromBytes((deviceId + ":" + eventId).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private boolean lowStock(String itemId, int stock) {
        return stock <= jdbc.queryForObject("SELECT low_stock_threshold FROM inventory_items WHERE item_id = ?",
                Integer.class, itemId);
    }

    private int stockFor(String itemId) {
        return jdbc.queryForObject("SELECT stock_count FROM inventory_items WHERE item_id = ?", Integer.class, itemId);
    }

    private record ExistingEvent(String itemId, int dispenseCount) {}
}
