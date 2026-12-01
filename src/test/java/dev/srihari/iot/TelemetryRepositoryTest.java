package dev.srihari.iot;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Testcontainers(disabledWithoutDocker = true)
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TelemetryRepository.class)
class TelemetryRepositoryTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    TelemetryRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void replayingSameEventUpdatesInventoryOnlyOnce() {
        var first = repository.record(event("evt-001", 1, 3));
        var replay = repository.record(event("evt-001", 1, 3));

        assertEquals("RECORDED", first.outcome());
        assertEquals("DUPLICATE", replay.outcome());
        assertEquals(first.movementId(), replay.movementId());
        assertEquals(7, replay.remainingStock());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM stock_movements", Integer.class));
    }

    @Test
    void rejectsOlderSequenceWithoutChangingStock() {
        repository.record(event("evt-002", 2, 1));

        assertThrows(StaleTelemetryException.class, () -> repository.record(event("evt-003", 1, 1)));
        assertEquals(9, jdbc.queryForObject("SELECT stock_count FROM inventory_items WHERE item_id='item-01'", Integer.class));
    }

    @Test
    void reportsLowStockAfterThresholdIsCrossed() {
        var result = repository.record(event("evt-004", 1, 8));

        assertEquals(2, result.remainingStock());
        assertTrue(result.lowStock());
    }

    @Test
    void rejectsDispenseThatWouldMakeStockNegative() {
        assertThrows(IllegalStateException.class, () -> repository.record(event("evt-005", 1, 11)));
        assertEquals(10, jdbc.queryForObject("SELECT stock_count FROM inventory_items WHERE item_id='item-01'", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM stock_movements", Integer.class));
    }

    private static DeviceEvent event(String id, long sequence, int count) {
        return new DeviceEvent("device-01", id, sequence, count, "item-01");
    }
}
