package dev.srihari.iot;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TelemetryController.class)
class TelemetryControllerTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    TelemetryIngestService.TelemetryStore store;

    @Test
    void acceptsSyntheticDispenseEventAndReportsStockMovement() throws Exception {
        when(store.record(any())).thenReturn(new TelemetryIngestService.IngestResult(
                UUID.fromString("00000000-0000-0000-0000-000000000001"), "event-01", "RECORDED", 7, false));

        mvc.perform(post("/api/v1/device-events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deviceId":"device-01","eventId":"event-01","sequence":1,
                                 "dispenseCount":3,"itemId":"item-01"}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", "/api/v1/device-events/event-01"))
                .andExpect(jsonPath("$.remainingStock").value(7))
                .andExpect(jsonPath("$.lowStock").value(false));
    }
}
