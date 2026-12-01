package dev.srihari.iot;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class StaleTelemetryException extends ResponseStatusException {
    public StaleTelemetryException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
