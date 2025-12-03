package com.shcherbstuff.fwcontrolapp.controller;

import com.shcherbstuff.fwcontrolapp.domain.Launcher;
import com.shcherbstuff.fwcontrolapp.domain.Program;
import com.shcherbstuff.fwcontrolapp.domain.ProgramStep;
import com.shcherbstuff.fwcontrolapp.dto.ByteArrayUtils;
import com.shcherbstuff.fwcontrolapp.dto.ProgramAudioRequest;
import com.shcherbstuff.fwcontrolapp.dto.ProgramRequest;
import com.shcherbstuff.fwcontrolapp.dto.ProgramResponse;
import com.shcherbstuff.fwcontrolapp.dto.ProgramStepDto;
import com.shcherbstuff.fwcontrolapp.service.ProgramService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/programs")
@Validated
public class ProgramController {

    private final ProgramService programService;

    public ProgramController(ProgramService programService) {
        this.programService = programService;
    }

    @GetMapping
    public List<ProgramResponse> findPrograms() {
        return programService.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @GetMapping("/{id}")
    public ProgramResponse getProgram(@PathVariable Long id) {
        return toResponse(programService.getById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProgramResponse createProgram(@Valid @RequestBody ProgramRequest request) {
        Program program = toEntity(request);
        Program created = programService.createProgram(program, toSteps(request.getSteps()));
        return toResponse(created);
    }

    @PutMapping("/{id}")
    public ProgramResponse updateProgram(@PathVariable Long id,
                                         @Valid @RequestBody ProgramRequest request) {
        Program payload = toEntity(request);
        Program updated = programService.updateProgram(id, payload, toSteps(request.getSteps()));
        return toResponse(updated);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProgram(@PathVariable Long id) {
        programService.deleteProgram(id);
    }

    @PostMapping("/{id}/audio")
    public ProgramResponse uploadAudio(@PathVariable Long id,
                                       @Valid @RequestBody ProgramAudioRequest request) {
        byte[] data = ByteArrayUtils.fromBase64(request.getBase64Content());
        Program program = programService.updateAudio(id, request.getFilename(), request.getContentType(), data);
        return toResponse(program);
    }

    @GetMapping("/{id}/audio")
    public ResponseEntity<byte[]> downloadAudio(@PathVariable Long id) {
        Program program = programService.getById(id);
        if (program.getAudioData() == null || program.getAudioData().length == 0) {
            return ResponseEntity.notFound().build();
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(
                program.getAudioContentType() != null ? program.getAudioContentType() : MediaType.APPLICATION_OCTET_STREAM_VALUE));
        headers.setContentLength(program.getAudioData().length);
        headers.setContentDispositionFormData("attachment",
                program.getAudioFilename() != null ? program.getAudioFilename() : "program-audio.bin");
        return new ResponseEntity<>(program.getAudioData(), headers, HttpStatus.OK);
    }

    private Program toEntity(ProgramRequest request) {
        Program program = new Program();
        program.setName(request.getName());
        program.setDescription(request.getDescription());
        program.setCreatedBy(request.getCreatedBy());
        return program;
    }

    private List<ProgramStep> toSteps(List<ProgramStepDto> stepDtos) {
        return stepDtos.stream().map(dto -> {
            ProgramStep step = new ProgramStep();
            Launcher launcherRef = new Launcher();
            launcherRef.setId(dto.getLauncherId());
            step.setLauncher(launcherRef);
            step.setChannelIndex(dto.getChannelIndex());
            step.setOffsetMillis(dto.getOffsetMillis());
            step.setLabel(dto.getLabel());
            return step;
        }).toList();
    }

    private ProgramResponse toResponse(Program program) {
        List<ProgramStep> steps = programService.getProgramSteps(program.getId());
        List<ProgramResponse.ProgramStepView> stepViews = steps.stream()
                .map(step -> new ProgramResponse.ProgramStepView(
                        step.getId(),
                        step.getLauncher().getId(),
                        step.getChannelIndex(),
                        step.getOffsetMillis(),
                        step.getLabel()
                ))
                .toList();
        return new ProgramResponse(
                program.getId(),
                program.getName(),
                program.getDescription(),
                program.getCreatedBy(),
                program.getCreatedAt(),
                program.getAudioFilename(),
                program.getAudioContentType(),
                program.getAudioData() != null && program.getAudioData().length > 0,
                stepViews
        );
    }
}







