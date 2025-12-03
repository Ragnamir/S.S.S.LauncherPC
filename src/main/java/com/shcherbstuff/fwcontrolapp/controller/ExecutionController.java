package com.shcherbstuff.fwcontrolapp.controller;

import com.shcherbstuff.fwcontrolapp.dto.ByteArrayUtils;
import com.shcherbstuff.fwcontrolapp.dto.ChannelDropEventResponse;
import com.shcherbstuff.fwcontrolapp.dto.ChannelDropRequest;
import com.shcherbstuff.fwcontrolapp.dto.FireRequest;
import com.shcherbstuff.fwcontrolapp.dto.TelemetryResponse;
import com.shcherbstuff.fwcontrolapp.serial.TelemetryPacket;
import com.shcherbstuff.fwcontrolapp.service.ExecutionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.web.bind.annotation.GetMapping;

import java.util.Set;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/execution")
@Validated
public class ExecutionController {

    private final ExecutionService executionService;

    public ExecutionController(ExecutionService executionService) {
        this.executionService = executionService;
    }

    @PostMapping("/launchers/{id}/telemetry")
    public CompletableFuture<TelemetryResponse> requestTelemetry(@PathVariable Long id) {
        return executionService.requestTelemetry(id)
                .thenApply(ExecutionController::toResponse);
    }

    @PostMapping("/launchers/{id}/fire")
    public CompletableFuture<TelemetryResponse> fire(@PathVariable Long id,
                                                     @Valid @RequestBody FireRequest request) {
        return executionService.fireChannels(
                        id,
                        ByteArrayUtils.fromIntList(request.getChannelMask()),
                        request.getOperatorId(),
                        request.getProgramId())
                .thenApply(ExecutionController::toResponse);
    }

    @PostMapping("/programs/{programId}/start")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void startProgram(@PathVariable Long programId,
                             @RequestBody(required = false) String operatorId) {
        executionService.registerProgramStart(programId, operatorId);
    }

    @PostMapping("/programs/{programId}/stop")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void stopProgram(@PathVariable Long programId,
                            @RequestBody(required = false) String operatorId) {
        executionService.registerProgramStop(programId, false, operatorId);
    }

    @PostMapping("/programs/{programId}/stop/emergency")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void emergencyStop(@PathVariable Long programId,
                              @RequestBody(required = false) String operatorId) {
        executionService.registerProgramStop(programId, true, operatorId);
    }

    @PostMapping("/programs/{programId}/telemetry/start")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void startTelemetryPolling(@PathVariable Long programId) {
        executionService.startTelemetryPolling(programId);
    }

    @PostMapping("/programs/{programId}/telemetry/stop")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void stopTelemetryPolling(@PathVariable Long programId) {
        executionService.stopTelemetryPolling(programId);
    }

    @GetMapping("/programs/{programId}/launchers")
    public Set<Long> getProgramLaunchers(@PathVariable Long programId) {
        return executionService.getProgramLauncherIds(programId);
    }

    @PostMapping("/programs/{programId}/channel-drop")
    public ChannelDropEventResponse registerChannelDrop(@PathVariable Long programId,
                                                        @Valid @RequestBody ChannelDropRequest request) {
        return toResponse(executionService.registerChannelDrop(programId, request.getLauncherId(), request.getChannelIndex()));
    }

    @PostMapping("/channel-drop/{eventId}/resolve")
    public ChannelDropEventResponse resolveChannelDrop(@PathVariable Long eventId) {
        return toResponse(executionService.resolveChannelDrop(eventId));
    }

    /**
     * Очистка всех активных операций (для логаута пиротехника).
     * Останавливает все опросы телеметрии.
     */
    @PostMapping("/cleanup")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void cleanup() {
        executionService.stopAllTelemetryPolling();
    }

    private static TelemetryResponse toResponse(TelemetryPacket packet) {
        return new TelemetryResponse(
                packet.getLauncherId(),
                packet.getTimestamp(),
                packet.getBankDepth(),
                packet.getStatusFlags(),
                packet.isConnectionOk(),
                ByteArrayUtils.toIntList(packet.getChannels())
        );
    }

    private static ChannelDropEventResponse toResponse(com.shcherbstuff.fwcontrolapp.domain.ChannelDropEvent event) {
        return new ChannelDropEventResponse(
                event.getId(),
                event.getProgram() != null ? event.getProgram().getId() : null,
                event.getLauncher() != null ? event.getLauncher().getId() : null,
                event.getChannelIndex(),
                event.getDetectedAt(),
                event.isFirstOccurrence(),
                event.isResolved(),
                event.getResolvedAt()
        );
    }
}


