package com.shcherbstuff.fwcontrolapp.controller;

import com.shcherbstuff.fwcontrolapp.dto.ByteArrayUtils;
import com.shcherbstuff.fwcontrolapp.dto.TelemetryResponse;
import com.shcherbstuff.fwcontrolapp.telemetry.TelemetryService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/api/telemetry")
public class TelemetryController {

    private final TelemetryService telemetryService;

    public TelemetryController(TelemetryService telemetryService) {
        this.telemetryService = telemetryService;
    }

    @GetMapping
    public List<TelemetryResponse> getAll() {
        return telemetryService.findAll().stream()
                .map(TelemetryController::toResponse)
                .toList();
    }

    @GetMapping("/{launcherId}")
    public TelemetryResponse getOne(@PathVariable int launcherId) {
        return telemetryService.findByLauncher(launcherId)
                .map(TelemetryController::toResponse)
                .orElseThrow(() -> new IllegalArgumentException("Телеметрия для пускалки " + launcherId + " не найдена"));
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribe(HttpServletResponse response) {
        SseEmitter emitter = new SseEmitter(Duration.ofMinutes(5).toMillis());
        emitter.onTimeout(emitter::complete);
        emitter.onCompletion(() -> {});
        AutoCloseable subscription = telemetryService.subscribe(snapshot -> {
            try {
                emitter.send(SseEmitter.event()
                        .name("telemetry")
                        .data(toResponse(snapshot)));
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        });
        emitter.onCompletion(() -> closeQuietly(subscription));
        emitter.onTimeout(() -> closeQuietly(subscription));
        response.addHeader("Cache-Control", "no-store");
        return emitter;
    }

    private static TelemetryResponse toResponse(com.shcherbstuff.fwcontrolapp.telemetry.TelemetrySnapshot snapshot) {
        return new TelemetryResponse(
                snapshot.getLauncherId(),
                snapshot.getTimestamp(),
                snapshot.getBankDepth(),
                snapshot.getStatusFlags(),
                snapshot.isConnectionOk(),
                ByteArrayUtils.toIntList(snapshot.getChannels())
        );
    }

    private static void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (Exception ignored) {
        }
    }
}







