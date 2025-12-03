package com.shcherbstuff.fwcontrolapp.telemetry;

import com.shcherbstuff.fwcontrolapp.serial.TelemetryPacket;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TelemetryServiceTest {

    @Test
    void updatesStateAndNotifiesListeners() {
        TelemetryService service = new TelemetryService();
        AtomicInteger notifications = new AtomicInteger();
        service.subscribe(snapshot -> notifications.incrementAndGet());

        TelemetryPacket packet = TelemetryPacket.builder()
                .launcherId(1)
                .timestamp(Instant.now())
                .statusFlags(3)
                .connectionOk(true)
                .channels(new byte[]{0x01, 0x02})
                .cryptKey1(new byte[]{0, 0, 0, 0})
                .cryptKey2(new byte[]{0, 0, 0, 0})
                .build();

        service.updateFromPacket(packet);

        assertEquals(1, notifications.get());
        assertTrue(service.findByLauncher(1).isPresent());
        TelemetrySnapshot snapshot = service.findByLauncher(1).orElseThrow();
        assertEquals(1, snapshot.getLauncherId());
        assertEquals(2, snapshot.getChannels().length);
        assertEquals(0x01, snapshot.getChannels()[0]);
    }
}


