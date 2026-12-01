package dev.srihari.iot;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record DeviceEvent(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9_-]{1,64}$") String deviceId,
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9_-]{1,100}$") String eventId,
        @Min(1) long sequence,
        @Min(0) int dispenseCount,
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9_-]{1,64}$") String itemId) {
}
