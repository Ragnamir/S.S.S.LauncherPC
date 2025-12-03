package com.shcherbstuff.fwcontrolapp.repository;

import com.shcherbstuff.fwcontrolapp.domain.ChannelDropEvent;
import com.shcherbstuff.fwcontrolapp.domain.Launcher;
import com.shcherbstuff.fwcontrolapp.domain.Program;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ChannelDropEventRepository extends JpaRepository<ChannelDropEvent, Long> {

    Optional<ChannelDropEvent> findFirstByProgramAndLauncherAndChannelIndexAndResolvedFalse(
            Program program,
            Launcher launcher,
            int channelIndex
    );

    List<ChannelDropEvent> findByProgram(Program program);

    List<ChannelDropEvent> findByProgramAndResolved(Program program, boolean resolved);

    List<ChannelDropEvent> findByLauncher(Launcher launcher);

    List<ChannelDropEvent> findByProgramAndLauncher(Program program, Launcher launcher);
}


