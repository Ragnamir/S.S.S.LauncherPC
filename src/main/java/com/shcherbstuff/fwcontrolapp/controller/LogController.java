package com.shcherbstuff.fwcontrolapp.controller;

import com.shcherbstuff.fwcontrolapp.domain.ChannelDropEvent;
import com.shcherbstuff.fwcontrolapp.domain.LaunchEvent;
import com.shcherbstuff.fwcontrolapp.domain.Launcher;
import com.shcherbstuff.fwcontrolapp.domain.Program;
import com.shcherbstuff.fwcontrolapp.dto.ChannelDropEventResponse;
import com.shcherbstuff.fwcontrolapp.dto.LaunchEventResponse;
import com.shcherbstuff.fwcontrolapp.repository.ChannelDropEventRepository;
import com.shcherbstuff.fwcontrolapp.repository.LaunchEventRepository;
import com.shcherbstuff.fwcontrolapp.repository.LauncherRepository;
import com.shcherbstuff.fwcontrolapp.repository.ProgramRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/logs")
public class LogController {

    private final LaunchEventRepository launchEventRepository;
    private final ChannelDropEventRepository channelDropEventRepository;
    private final ProgramRepository programRepository;
    private final LauncherRepository launcherRepository;

    public LogController(LaunchEventRepository launchEventRepository,
                         ChannelDropEventRepository channelDropEventRepository,
                         ProgramRepository programRepository,
                         LauncherRepository launcherRepository) {
        this.launchEventRepository = launchEventRepository;
        this.channelDropEventRepository = channelDropEventRepository;
        this.programRepository = programRepository;
        this.launcherRepository = launcherRepository;
    }

    @GetMapping("/launch-events")
    public List<LaunchEventResponse> findLaunchEvents(@RequestParam(required = false) Long programId,
                                                       @RequestParam(required = false) Long launcherId,
                                                       @RequestParam(required = false)
                                                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                                                       Instant since) {
        List<LaunchEvent> events;
        if (programId != null && launcherId != null) {
            Program program = programRepository.findById(programId)
                    .orElseThrow(() -> new EntityNotFoundException("Программа не найдена: " + programId));
            Launcher launcher = launcherRepository.findById(launcherId)
                    .orElseThrow(() -> new EntityNotFoundException("Пускалка не найдена: " + launcherId));
            events = launchEventRepository.findByProgramAndLauncherOrderByOccurredAtAsc(program, launcher);
        } else if (programId != null) {
            Program program = programRepository.findById(programId)
                    .orElseThrow(() -> new EntityNotFoundException("Программа не найдена: " + programId));
            Instant start = since != null ? since : Instant.EPOCH;
            events = launchEventRepository.findByProgramAndOccurredAtAfterOrderByOccurredAtAsc(program, start);
        } else if (launcherId != null) {
            Launcher launcher = launcherRepository.findById(launcherId)
                    .orElseThrow(() -> new EntityNotFoundException("Пускалка не найдена: " + launcherId));
            events = launchEventRepository.findByLauncherOrderByOccurredAtAsc(launcher);
        } else {
            throw new IllegalArgumentException("Необходимо указать programId или launcherId");
        }
        return events.stream()
                .map(LogController::toResponse)
                .toList();
    }

    @GetMapping("/channel-drops")
    public List<ChannelDropEventResponse> findChannelDrops(@RequestParam(required = false) Long programId,
                                                            @RequestParam(required = false) Long launcherId,
                                                            @RequestParam(required = false, defaultValue = "false")
                                                            boolean includeResolved) {
        List<ChannelDropEvent> events;
        if (programId != null && launcherId != null) {
            Program program = programRepository.findById(programId)
                    .orElseThrow(() -> new EntityNotFoundException("Программа не найдена: " + programId));
            Launcher launcher = launcherRepository.findById(launcherId)
                    .orElseThrow(() -> new EntityNotFoundException("Пускалка не найдена: " + launcherId));
            events = channelDropEventRepository.findByProgramAndLauncher(program, launcher);
        } else if (programId != null) {
            Program program = programRepository.findById(programId)
                    .orElseThrow(() -> new EntityNotFoundException("Программа не найдена: " + programId));
            events = includeResolved
                    ? channelDropEventRepository.findByProgram(program)
                    : channelDropEventRepository.findByProgramAndResolved(program, false);
        } else if (launcherId != null) {
            Launcher launcher = launcherRepository.findById(launcherId)
                    .orElseThrow(() -> new EntityNotFoundException("Пускалка не найдена: " + launcherId));
            events = channelDropEventRepository.findByLauncher(launcher);
        } else {
            throw new IllegalArgumentException("Необходимо указать programId или launcherId");
        }
        return events.stream()
                .filter(event -> includeResolved || !event.isResolved())
                .map(LogController::toResponse)
                .toList();
    }

    private static LaunchEventResponse toResponse(LaunchEvent event) {
        return new LaunchEventResponse(
                event.getId(),
                event.getProgram() != null ? event.getProgram().getId() : null,
                event.getLauncher() != null ? event.getLauncher().getId() : null,
                event.getEventType(),
                event.getOccurredAt(),
                event.getOperatorId()
        );
    }

    private static ChannelDropEventResponse toResponse(ChannelDropEvent event) {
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


