package dev.srihari.iot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class InventoryApplication {
    public static void main(String[] args) {
        SpringApplication.run(InventoryApplication.class, args);
    }

    @Bean
    TelemetryIngestService telemetryIngestService(TelemetryIngestService.TelemetryStore store) {
        return new TelemetryIngestService(store);
    }
}
