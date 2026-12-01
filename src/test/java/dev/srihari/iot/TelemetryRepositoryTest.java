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
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentReplayOfSameEventCreatesOneMovement() throws Exception {
        var executor = Executors.newFixedThreadPool(2);
        var gate = new CountDownLatch(1);
        try {
            Future<TelemetryIngestService.IngestResult> first = executor.submit(() -> {
                gate.await();
                return repository.record(event("evt-race", 1, 3));
            });
            Future<TelemetryIngestService.IngestResult> second = executor.submit(() -> {
                gate.await();
                return repository.record(event("evt-race", 1, 3));
            });
            gate.countDown();
            var results = List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));

            assertNotNull(results.getFirst().movementId());
            assertEquals(results.getFirst().movementId(), results.getLast().movementId());
            assertEquals(1, results.stream().filter(result -> result.outcome().equals("RECORDED")).count());
            assertEquals(1, results.stream().filter(result -> result.outcome().equals("DUPLICATE")).count());
            assertEquals(7, jdbc.queryForObject("SELECT stock_count FROM inventory_items WHERE item_id='item-01'", Integer.class));
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM stock_movements", Integer.class));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentEventsWithSameDeviceSequenceAllowOnlyOneMovement() throws Exception {
        var executor = Executors.newFixedThreadPool(2);
        var gate = new CountDownLatch(1);
        try {
            Future<String> first = executor.submit(() -> recordOutcome(gate, event("evt-seq-a", 1, 2)));
            Future<String> second = executor.submit(() -> recordOutcome(gate, event("evt-seq-b", 1, 2)));
            gate.countDown();
            var outcomes = List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));

            assertEquals(1, outcomes.stream().filter("RECORDED"::equals).count());
            assertEquals(1, outcomes.stream().filter("CONFLICT"::equals).count());
            assertEquals(8, jdbc.queryForObject("SELECT stock_count FROM inventory_items WHERE item_id='item-01'", Integer.class));
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM stock_movements", Integer.class));
        } finally {
            executor.shutdownNow();
        }
    }

    private String recordOutcome(CountDownLatch gate, DeviceEvent event) throws Exception {
        gate.await();
        try {
            repository.record(event);
            return "RECORDED";
        } catch (ResponseStatusException conflict) {
            return "CONFLICT";
        }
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
