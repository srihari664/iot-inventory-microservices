package dev.srihari.iot;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/device-events")
public class TelemetryController {
    private final TelemetryIngestService service;

    public TelemetryController(TelemetryIngestService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<TelemetryIngestService.IngestResult> ingest(@Valid @RequestBody DeviceEvent event) {
        var result = service.ingest(event);
        var status = result.outcome().equals("DUPLICATE") ? HttpStatus.OK : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status)
                .location(URI.create("/api/v1/device-events/" + result.eventId()))
                .body(result);
    }
}
