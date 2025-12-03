package com.shcherbstuff.fwcontrolapp.repository;

import com.shcherbstuff.fwcontrolapp.domain.LaunchEvent;
import com.shcherbstuff.fwcontrolapp.domain.LaunchEventType;
import com.shcherbstuff.fwcontrolapp.domain.Launcher;
import com.shcherbstuff.fwcontrolapp.domain.Program;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface LaunchEventRepository extends JpaRepository<LaunchEvent, Long> {

    List<LaunchEvent> findByProgramAndOccurredAtAfterOrderByOccurredAtAsc(Program program, Instant since);

    List<LaunchEvent> findByProgramOrderByOccurredAtAsc(Program program);

    List<LaunchEvent> findByLauncherOrderByOccurredAtAsc(Launcher launcher);

    List<LaunchEvent> findByProgramAndLauncherOrderByOccurredAtAsc(Program program, Launcher launcher);

    long countByProgramAndEventType(Program program, LaunchEventType type);
}


