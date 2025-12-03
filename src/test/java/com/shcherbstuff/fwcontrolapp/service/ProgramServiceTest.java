package com.shcherbstuff.fwcontrolapp.service;

import com.shcherbstuff.fwcontrolapp.domain.Launcher;
import com.shcherbstuff.fwcontrolapp.domain.Program;
import com.shcherbstuff.fwcontrolapp.repository.LauncherRepository;
import com.shcherbstuff.fwcontrolapp.repository.ProgramRepository;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@org.springframework.test.context.TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:test-fwcontrol;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.security.user.name=test",
        "spring.security.user.password=test"
})
@org.springframework.context.annotation.Import(com.shcherbstuff.fwcontrolapp.config.TestSecurityConfig.class)
@Transactional
class ProgramServiceTest {

    @Autowired
    private ProgramService programService;

    @Autowired
    private LauncherRepository launcherRepository;

    @Test
    void savesAndRetrievesAudio() {
        Program program = new Program();
        program.setName("Test Program");
        program.setDescription("Test Description");
        program = programService.createProgram(program, List.of());

        byte[] audioData = "test audio content".getBytes();
        String filename = "test-audio.mp3";
        String contentType = "audio/mpeg";

        Program updated = programService.updateAudio(program.getId(), filename, contentType, audioData);

        assertEquals(filename, updated.getAudioFilename());
        assertEquals(contentType, updated.getAudioContentType());
        assertNotNull(updated.getAudioData());
        assertArrayEquals(audioData, updated.getAudioData());

        Program retrieved = programService.getById(program.getId());
        assertNotNull(retrieved.getAudioData());
        assertArrayEquals(audioData, retrieved.getAudioData());
        assertEquals(filename, retrieved.getAudioFilename());
        assertEquals(contentType, retrieved.getAudioContentType());
    }

    @Test
    void updatesAudio() {
        Program program = new Program();
        program.setName("Test Program");
        program = programService.createProgram(program, List.of());

        byte[] firstAudio = "first audio".getBytes();
        programService.updateAudio(program.getId(), "first.mp3", "audio/mpeg", firstAudio);

        byte[] secondAudio = "second audio content".getBytes();
        Program updated = programService.updateAudio(program.getId(), "second.mp3", "audio/wav", secondAudio);

        assertArrayEquals(secondAudio, updated.getAudioData());
        assertEquals("second.mp3", updated.getAudioFilename());
        assertEquals("audio/wav", updated.getAudioContentType());
    }

    @Test
    void createsProgramWithSteps() {
        Launcher launcher = new Launcher();
        launcher.setName("Test Launcher");
        launcher.setDescription("desc");
        launcher.setBankDepth(1);
        launcher.setTxAddress(new byte[]{1, 2, 3, 4, 5});
        launcher.setRxAddress(new byte[]{5, 4, 3, 2, 1});
        launcher.setCryptKey1(new byte[]{1, 1, 1, 1});
        launcher.setCryptKey2(new byte[]{2, 2, 2, 2});
        launcher = launcherRepository.save(launcher);

        Program program = new Program();
        program.setName("Program with Steps");
        program.setDescription("desc");

        com.shcherbstuff.fwcontrolapp.domain.ProgramStep step1 = new com.shcherbstuff.fwcontrolapp.domain.ProgramStep();
        Launcher launcherRef1 = new Launcher();
        launcherRef1.setId(launcher.getId());
        step1.setLauncher(launcherRef1);
        step1.setChannelIndex(0);
        step1.setOffsetMillis(1000);
        step1.setLabel("Step 1");

        com.shcherbstuff.fwcontrolapp.domain.ProgramStep step2 = new com.shcherbstuff.fwcontrolapp.domain.ProgramStep();
        Launcher launcherRef2 = new Launcher();
        launcherRef2.setId(launcher.getId());
        step2.setLauncher(launcherRef2);
        step2.setChannelIndex(1);
        step2.setOffsetMillis(2000);
        step2.setLabel("Step 2");

        Program created = programService.createProgram(program, List.of(step1, step2));

        assertNotNull(created.getId());
        List<com.shcherbstuff.fwcontrolapp.domain.ProgramStep> steps = programService.getProgramSteps(created.getId());
        assertEquals(2, steps.size());
        assertEquals(0, steps.get(0).getChannelIndex());
        assertEquals(1000, steps.get(0).getOffsetMillis());
        assertEquals(1, steps.get(1).getChannelIndex());
        assertEquals(2000, steps.get(1).getOffsetMillis());
    }
}

