package com.shcherbstuff.fwcontrolapp.service;

import com.shcherbstuff.fwcontrolapp.domain.Launcher;
import com.shcherbstuff.fwcontrolapp.domain.Program;
import com.shcherbstuff.fwcontrolapp.domain.ProgramStep;
import com.shcherbstuff.fwcontrolapp.repository.LauncherRepository;
import com.shcherbstuff.fwcontrolapp.repository.ProgramRepository;
import com.shcherbstuff.fwcontrolapp.repository.ProgramStepRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ProgramService {

    private final ProgramRepository programRepository;
    private final ProgramStepRepository programStepRepository;
    private final LauncherRepository launcherRepository;

    public ProgramService(ProgramRepository programRepository,
                          ProgramStepRepository programStepRepository,
                          LauncherRepository launcherRepository) {
        this.programRepository = programRepository;
        this.programStepRepository = programStepRepository;
        this.launcherRepository = launcherRepository;
    }

    public List<Program> findAll() {
        return programRepository.findAll();
    }

    public Program getById(Long id) {
        return programRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Программа не найдена: " + id));
    }

    public List<ProgramStep> getProgramSteps(Long programId) {
        Program program = getById(programId);
        return programStepRepository.findByProgramOrderByOffsetMillisAsc(program);
    }

    public Program createProgram(Program program, List<ProgramStep> steps) {
        Program saved = programRepository.save(program);
        applySteps(saved, steps);
        return saved;
    }

    public Program updateProgram(Long id, Program payload, List<ProgramStep> steps) {
        Program existing = getById(id);
        existing.setName(payload.getName());
        existing.setDescription(payload.getDescription());
        existing.setCreatedBy(payload.getCreatedBy());
        Program updated = programRepository.save(existing);
        programStepRepository.findByProgramOrderByOffsetMillisAsc(updated)
                .forEach(programStepRepository::delete);
        applySteps(updated, steps);
        return updated;
    }

    public Program updateAudio(Long id, String filename, String contentType, byte[] data) {
        Program program = getById(id);
        program.setAudioFilename(filename);
        program.setAudioContentType(contentType);
        program.setAudioData(data);
        return programRepository.save(program);
    }

    public void deleteProgram(Long id) {
        Program program = getById(id);
        programStepRepository.findByProgramOrderByOffsetMillisAsc(program)
                .forEach(programStepRepository::delete);
        programRepository.delete(program);
    }

    private void applySteps(Program program, List<ProgramStep> steps) {
        for (ProgramStep step : steps) {
            Launcher launcher = launcherRepository.findById(step.getLauncher().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Пускалка не найдена: " + step.getLauncher().getId()));
            ProgramStep entity = new ProgramStep();
            entity.setProgram(program);
            entity.setLauncher(launcher);
            entity.setChannelIndex(step.getChannelIndex());
            entity.setOffsetMillis(step.getOffsetMillis());
            entity.setLabel(step.getLabel());
            programStepRepository.save(entity);
        }
    }
}







