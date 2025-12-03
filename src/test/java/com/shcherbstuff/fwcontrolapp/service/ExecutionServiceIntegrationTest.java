package com.shcherbstuff.fwcontrolapp.service;

import com.shcherbstuff.fwcontrolapp.domain.ChannelDropEvent;
import com.shcherbstuff.fwcontrolapp.domain.LaunchEvent;
import com.shcherbstuff.fwcontrolapp.domain.LaunchEventType;
import com.shcherbstuff.fwcontrolapp.domain.Launcher;
import com.shcherbstuff.fwcontrolapp.domain.Program;
import com.shcherbstuff.fwcontrolapp.repository.ChannelDropEventRepository;
import com.shcherbstuff.fwcontrolapp.repository.LaunchEventRepository;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Instant;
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
class ExecutionServiceIntegrationTest {

    @Autowired
    private LauncherService launcherService;

    @Autowired
    private ProgramService programService;

    @Autowired
    private ExecutionService executionService;

    @Autowired
    private LaunchEventRepository launchEventRepository;

    @Autowired
    private ChannelDropEventRepository channelDropEventRepository;

    @Test
    void logsEventsAndChannelDrops() {
        Launcher launcher = new Launcher();
        launcher.setName("Test Launcher");
        launcher.setDescription("desc");
        launcher.setBankDepth(1);
        launcher.setRfChannel(1);
        launcher.setTxAddress(new byte[]{1, 2, 3, 4, 5});
        launcher.setRxAddress(new byte[]{5, 4, 3, 2, 1});
        launcher.setCryptKey1(new byte[]{1, 1, 1, 1});
        launcher.setCryptKey2(new byte[]{2, 2, 2, 2});
        launcherService.create(launcher);

        Program program = new Program();
        program.setName("Program");
        program.setDescription("desc");
        program = programService.createProgram(program, List.of());

        executionService.registerProgramStart(program.getId(), "operator");
        executionService.registerProgramStop(program.getId(), false, "operator");

        assertEquals(2, launchEventRepository.count());
        assertEquals(1,
                launchEventRepository.countByProgramAndEventType(program, LaunchEventType.START));

        ChannelDropEvent event = executionService.registerChannelDrop(program.getId(), launcher.getId(), 0);
        assertFalse(event.isResolved());

        executionService.resolveChannelDrop(event.getId());
        ChannelDropEvent updated = channelDropEventRepository.findById(event.getId()).orElseThrow();
        assertEquals(true, updated.isResolved());
    }

    @Test
    void registersOnlyFirstChannelDropOccurrence() {
        Launcher launcher = new Launcher();
        launcher.setName("Test Launcher 2");
        launcher.setDescription("desc");
        launcher.setBankDepth(1);
        launcher.setRfChannel(1);
        launcher.setTxAddress(new byte[]{1, 2, 3, 4, 5});
        launcher.setRxAddress(new byte[]{5, 4, 3, 2, 1});
        launcher.setCryptKey1(new byte[]{1, 1, 1, 1});
        launcher.setCryptKey2(new byte[]{2, 2, 2, 2});
        launcherService.create(launcher);

        Program program = new Program();
        program.setName("Program 2");
        program.setDescription("desc");
        program = programService.createProgram(program, List.of());

        // Первое обнаружение обрыва канала
        ChannelDropEvent firstEvent = executionService.registerChannelDrop(program.getId(), launcher.getId(), 5);
        assertNotNull(firstEvent.getId());
        assertTrue(firstEvent.isFirstOccurrence());
        assertFalse(firstEvent.isResolved());
        assertNotNull(firstEvent.getDetectedAt());

        // Повторное обнаружение того же канала - должно вернуть существующее событие
        ChannelDropEvent secondEvent = executionService.registerChannelDrop(program.getId(), launcher.getId(), 5);
        assertEquals(firstEvent.getId(), secondEvent.getId());
        assertTrue(secondEvent.isFirstOccurrence());

        // Проверяем, что в БД только одно событие для этого канала
        List<ChannelDropEvent> allEvents = channelDropEventRepository.findByProgramAndLauncher(program, launcher);
        long unresolvedCount = allEvents.stream()
                .filter(e -> e.getChannelIndex() == 5 && !e.isResolved())
                .count();
        assertEquals(1, unresolvedCount);
    }

    @Test
    void registersDifferentChannelDropsSeparately() {
        Launcher launcher = new Launcher();
        launcher.setName("Test Launcher 3");
        launcher.setDescription("desc");
        launcher.setBankDepth(1);
        launcher.setRfChannel(1);
        launcher.setTxAddress(new byte[]{1, 2, 3, 4, 5});
        launcher.setRxAddress(new byte[]{5, 4, 3, 2, 1});
        launcher.setCryptKey1(new byte[]{1, 1, 1, 1});
        launcher.setCryptKey2(new byte[]{2, 2, 2, 2});
        launcherService.create(launcher);

        Program program = new Program();
        program.setName("Program 3");
        program.setDescription("desc");
        program = programService.createProgram(program, List.of());

        ChannelDropEvent event1 = executionService.registerChannelDrop(program.getId(), launcher.getId(), 3);
        ChannelDropEvent event2 = executionService.registerChannelDrop(program.getId(), launcher.getId(), 7);

        assertNotEquals(event1.getId(), event2.getId());
        assertEquals(3, event1.getChannelIndex());
        assertEquals(7, event2.getChannelIndex());
    }

    @Test
    void logsAllEventTypes() {
        Launcher launcher = new Launcher();
        launcher.setName("Test Launcher 4");
        launcher.setDescription("desc");
        launcher.setBankDepth(1);
        launcher.setRfChannel(1);
        launcher.setTxAddress(new byte[]{1, 2, 3, 4, 5});
        launcher.setRxAddress(new byte[]{5, 4, 3, 2, 1});
        launcher.setCryptKey1(new byte[]{1, 1, 1, 1});
        launcher.setCryptKey2(new byte[]{2, 2, 2, 2});
        launcherService.create(launcher);

        Program program = new Program();
        program.setName("Program 4");
        program.setDescription("desc");
        program = programService.createProgram(program, List.of());

        executionService.registerProgramStart(program.getId(), "operator1");
        executionService.registerProgramStop(program.getId(), false, "operator2");
        executionService.registerProgramStop(program.getId(), true, "operator3");

        List<LaunchEvent> events = launchEventRepository.findByProgramOrderByOccurredAtAsc(program);
        assertEquals(3, events.size());
        assertEquals(LaunchEventType.START, events.get(0).getEventType());
        assertEquals(LaunchEventType.STOP_SUCCESS, events.get(1).getEventType());
        assertEquals(LaunchEventType.STOP_EMERGENCY, events.get(2).getEventType());
        assertEquals("operator1", events.get(0).getOperatorId());
        assertEquals("operator2", events.get(1).getOperatorId());
        assertEquals("operator3", events.get(2).getOperatorId());
    }

    @Test
    void resolvesChannelDropEvent() {
        Launcher launcher = new Launcher();
        launcher.setName("Test Launcher 5");
        launcher.setDescription("desc");
        launcher.setBankDepth(1);
        launcher.setRfChannel(1);
        launcher.setTxAddress(new byte[]{1, 2, 3, 4, 5});
        launcher.setRxAddress(new byte[]{5, 4, 3, 2, 1});
        launcher.setCryptKey1(new byte[]{1, 1, 1, 1});
        launcher.setCryptKey2(new byte[]{2, 2, 2, 2});
        launcherService.create(launcher);

        Program program = new Program();
        program.setName("Program 5");
        program.setDescription("desc");
        program = programService.createProgram(program, List.of());

        ChannelDropEvent event = executionService.registerChannelDrop(program.getId(), launcher.getId(), 2);
        assertFalse(event.isResolved());
        assertNull(event.getResolvedAt());

        Instant beforeResolve = Instant.now();
        ChannelDropEvent resolved = executionService.resolveChannelDrop(event.getId());
        assertTrue(resolved.isResolved());
        assertNotNull(resolved.getResolvedAt());
        assertTrue(resolved.getResolvedAt().isAfter(beforeResolve) || resolved.getResolvedAt().equals(beforeResolve));

        ChannelDropEvent fromDb = channelDropEventRepository.findById(event.getId()).orElseThrow();
        assertTrue(fromDb.isResolved());
        assertNotNull(fromDb.getResolvedAt());
    }
}


