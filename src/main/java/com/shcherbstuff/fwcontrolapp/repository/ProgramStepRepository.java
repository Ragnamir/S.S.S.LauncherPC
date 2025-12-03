package com.shcherbstuff.fwcontrolapp.repository;

import com.shcherbstuff.fwcontrolapp.domain.Launcher;
import com.shcherbstuff.fwcontrolapp.domain.Program;
import com.shcherbstuff.fwcontrolapp.domain.ProgramStep;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProgramStepRepository extends JpaRepository<ProgramStep, Long> {
    List<ProgramStep> findByProgramOrderByOffsetMillisAsc(Program program);

    List<ProgramStep> findByLauncherOrderByOffsetMillisAsc(Launcher launcher);

    List<ProgramStep> findByProgramAndLauncherOrderByOffsetMillisAsc(Program program, Launcher launcher);
}


