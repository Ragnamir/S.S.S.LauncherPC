package com.shcherbstuff.fwcontrolapp.service;

import com.shcherbstuff.fwcontrolapp.arduino.ArduinoAdapter;
import com.shcherbstuff.fwcontrolapp.arduino.LauncherCommand;
import com.shcherbstuff.fwcontrolapp.domain.ChannelDropEvent;
import com.shcherbstuff.fwcontrolapp.domain.LaunchEvent;
import com.shcherbstuff.fwcontrolapp.domain.LaunchEventType;
import com.shcherbstuff.fwcontrolapp.domain.Launcher;
import com.shcherbstuff.fwcontrolapp.domain.Program;
import com.shcherbstuff.fwcontrolapp.domain.ProgramStep;
import com.shcherbstuff.fwcontrolapp.repository.ChannelDropEventRepository;
import com.shcherbstuff.fwcontrolapp.repository.LaunchEventRepository;
import com.shcherbstuff.fwcontrolapp.repository.ProgramRepository;
import com.shcherbstuff.fwcontrolapp.repository.ProgramStepRepository;
import com.shcherbstuff.fwcontrolapp.serial.TelemetryPacket;
import jakarta.annotation.PreDestroy;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
@Transactional
public class ExecutionService {

    private static final long TELEMETRY_POLL_INTERVAL_MS = 500; // Интервал опроса телеметрии в миллисекундах
    private static final Logger log = LoggerFactory.getLogger(ExecutionService.class);

    private final LauncherService launcherService;
    private final ArduinoAdapter arduinoAdapter;
    private final LaunchEventRepository launchEventRepository;
    private final ProgramRepository programRepository;
    private final ChannelDropEventRepository channelDropEventRepository;
    private final ProgramStepRepository programStepRepository;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    private final ConcurrentHashMap<Long, ScheduledFuture<?>> activePollingTasks = new ConcurrentHashMap<>();
    // Хранилище среднего времени опроса телеметрии по программам (в миллисекундах)
    private final ConcurrentHashMap<Long, Long> averagePollingTimeMs = new ConcurrentHashMap<>();
    // Хранилище активных задач запуска программы (список ScheduledFuture для каждого шага)
    private final ConcurrentHashMap<Long, List<ScheduledFuture<?>>> activeProgramTasks = new ConcurrentHashMap<>();

    public ExecutionService(LauncherService launcherService,
                            ArduinoAdapter arduinoAdapter,
                            LaunchEventRepository launchEventRepository,
                            ProgramRepository programRepository,
                            ChannelDropEventRepository channelDropEventRepository,
                            ProgramStepRepository programStepRepository) {
        this.launcherService = launcherService;
        this.arduinoAdapter = arduinoAdapter;
        this.launchEventRepository = launchEventRepository;
        this.programRepository = programRepository;
        this.channelDropEventRepository = channelDropEventRepository;
        this.programStepRepository = programStepRepository;
    }

    @PreDestroy
    public void shutdown() {
        stopAllTelemetryPolling();
        // Отменяем все активные задачи запуска программ
        for (Long programId : new ArrayList<>(activeProgramTasks.keySet())) {
            cancelProgramTasks(programId);
        }
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public CompletableFuture<TelemetryPacket> requestTelemetry(Long launcherId) {
        Launcher launcher = launcherService.getById(launcherId);
        LauncherCommand command = toCommand(launcher, new byte[launcher.getBankDepth()]);
        // Конфигурируем пускалку перед запросом телеметрии
        return arduinoAdapter.configureLauncher(command)
                .thenCompose(v -> arduinoAdapter.requestTelemetry(command));
    }

    public CompletableFuture<TelemetryPacket> fireChannels(Long launcherId,
                                                           byte[] mask,
                                                           String operatorId,
                                                           Long programId) {
        Launcher launcher = launcherService.getById(launcherId);
        byte[] channelMask = mask != null ? mask : new byte[launcher.getBankDepth()];
        LauncherCommand command = toCommand(launcher, channelMask);
        if (programId != null) {
            Program program = programRepository.findById(programId)
                    .orElseThrow(() -> new EntityNotFoundException("Программа не найдена: " + programId));
            logEvent(program, launcher, LaunchEventType.START, operatorId);
        }
        // Конфигурируем пускалку перед запросом на пуск
        return arduinoAdapter.configureLauncher(command)
                .thenCompose(v -> arduinoAdapter.fireChannels(command));
    }

    /**
     * Регистрирует запуск программы и планирует выполнение всех шагов программы.
     * Для каждого шага создается запланированная задача, которая:
     * 1. Останавливает опрос телеметрии за среднее время опроса * 2 до момента пуска
     * 2. Выполняет пуск канала в заданное время
     * 3. Возобновляет опрос телеметрии после пуска
     * 
     * @param programId ID программы
     * @param operatorId ID оператора
     */
    public void registerProgramStart(Long programId, String operatorId) {
        Program program = getProgram(programId);
        logEvent(program, null, LaunchEventType.START, operatorId);
        
        // Останавливаем предыдущие задачи запуска программы, если они были
        cancelProgramTasks(programId);
        
        // Получаем все шаги программы, отсортированные по времени
        List<ProgramStep> steps = programStepRepository.findByProgramOrderByOffsetMillisAsc(program);
        if (steps.isEmpty()) {
            log.info("Программа {} не содержит шагов для выполнения", programId);
            return;
        }
        
        // Запоминаем время старта программы
        long programStartTime = System.currentTimeMillis();
        long currentTime = System.currentTimeMillis(); // Вычисляем один раз перед циклом
        List<ScheduledFuture<?>> programTasks = new ArrayList<>();
        
        // Получаем среднее время опроса телеметрии (по умолчанию 100 мс, если еще не измерено)
        long avgPollingTime = averagePollingTimeMs.getOrDefault(programId, 100L);
        long pollingStopOffset = avgPollingTime * 2; // Останавливаем опрос за среднее время * 2
        
        log.info("Запуск программы {}: шагов={}, среднее время опроса={} мс, остановка опроса за {} мс до пуска",
                programId, steps.size(), avgPollingTime, pollingStopOffset);
        
        // Планируем выполнение каждого шага
        for (ProgramStep step : steps) {
            // Инициализируем все лениво загруженные данные ДО планирования задач
            // чтобы избежать LazyInitializationException при выполнении в отдельном потоке
            Launcher launcher = step.getLauncher();
            Long launcherId = launcher.getId();
            int bankDepth = launcher.getBankDepth();
            int channelIndex = step.getChannelIndex();
            long stepOffsetMs = step.getOffsetMillis();
            String stepLabel = step.getLabel();
            Long stepId = step.getId();
            
            // Создаем маску каналов заранее
            byte[] channelMask = ChannelMaskUtils.createMaskForChannel(channelIndex, bankDepth);
            
            long fireTime = programStartTime + stepOffsetMs;
            long pollingStopTime = fireTime - pollingStopOffset;
            if (pollingStopTime <= currentTime) {
                // Останавливаем опрос немедленно, если до пуска осталось меньше времени
                stopTelemetryPolling(programId);
                log.debug("Опрос телеметрии остановлен немедленно для шага {} (offset={} мс)", 
                        stepId, stepOffsetMs);
            } else {
                // Планируем остановку опроса перед пуском
                ScheduledFuture<?> stopTask = scheduler.schedule(() -> {
                    stopTelemetryPolling(programId);
                    log.debug("Опрос телеметрии остановлен перед пуском шага {} (offset={} мс)", 
                            stepId, stepOffsetMs);
                }, pollingStopTime - currentTime, TimeUnit.MILLISECONDS);
                programTasks.add(stopTask);
            }
            
            // Планируем сам пуск канала
            long delayMs = Math.max(0, fireTime - currentTime);
            ScheduledFuture<?> fireTask = scheduler.schedule(() -> {
                try {
                    log.info("Выполнение шага программы: programId={}, stepId={}, launcherId={}, channelIndex={}, offset={} мс, label={}",
                            programId, stepId, launcherId, channelIndex, stepOffsetMs, stepLabel);
                    
                    // Выполняем пуск (используем уже извлеченные данные)
                    fireChannels(launcherId, channelMask, operatorId, programId)
                            .exceptionally(ex -> {
                                log.error("Ошибка при выполнении пуска для шага {}: {}", stepId, ex.getMessage());
                                return null;
                            });
                    
                    // Возобновляем опрос телеметрии после небольшой задержки (100 мс)
                    scheduler.schedule(() -> {
                        startTelemetryPolling(programId);
                        log.debug("Опрос телеметрии возобновлен после пуска шага {}", stepId);
                    }, 100, TimeUnit.MILLISECONDS);
                    
                } catch (Exception e) {
                    log.error("Ошибка при выполнении запланированного шага {}: {}", stepId, e.getMessage(), e);
                }
            }, delayMs, TimeUnit.MILLISECONDS);
            
            programTasks.add(fireTask);
        }
        
        // Сохраняем список задач для возможности отмены
        activeProgramTasks.put(programId, programTasks);
        
        log.info("Программа {} запланирована: {} задач создано", programId, programTasks.size());
    }
    
    /**
     * Отменяет все запланированные задачи для программы.
     * 
     * @param programId ID программы
     */
    private void cancelProgramTasks(Long programId) {
        List<ScheduledFuture<?>> tasks = activeProgramTasks.remove(programId);
        if (tasks != null) {
            int cancelled = 0;
            for (ScheduledFuture<?> task : tasks) {
                if (task != null && !task.isCancelled() && !task.isDone()) {
                    task.cancel(false);
                    cancelled++;
                }
            }
            log.info("Отменено {} задач для программы {}", cancelled, programId);
        }
    }

    public void registerProgramStop(Long programId, boolean emergency, String operatorId) {
        Program program = getProgram(programId);
        logEvent(program, null, emergency ? LaunchEventType.STOP_EMERGENCY : LaunchEventType.STOP_SUCCESS, operatorId);
        
        // Отменяем все запланированные задачи запуска программы
        cancelProgramTasks(programId);
        
        // При экстренной остановке также останавливаем опрос телеметрии
        if (emergency) {
            stopTelemetryPolling(programId);
        }
        // При обычной остановке опрос телеметрии продолжается
    }

    /**
     * Запускает периодический опрос телеметрии для всех пускалок, задействованных в программе.
     * Перед началом опроса конфигурирует все пускалки в USB-бридже.
     * 
     * @param programId ID программы
     */
    public void startTelemetryPolling(Long programId) {
        Program program = getProgram(programId);
        
        // Останавливаем предыдущий опрос, если он был запущен
        stopTelemetryPolling(programId);
        
        // Получаем список всех уникальных пускалок в программе
        List<ProgramStep> steps = programStepRepository.findByProgramOrderByOffsetMillisAsc(program);
        Set<Long> launcherIds = steps.stream()
                .map(step -> step.getLauncher().getId())
                .collect(Collectors.toSet());
        
        if (launcherIds.isEmpty()) {
            return; // Нет пускалок для опроса
        }
        
        // Конфигурируем все пускалки перед началом опроса
        List<CompletableFuture<Void>> configFutures = new java.util.ArrayList<>();
        for (Long launcherId : launcherIds) {
            try {
                Launcher launcher = launcherService.getById(launcherId);
                LauncherCommand configCommand = toCommand(launcher, new byte[launcher.getBankDepth()]);
                CompletableFuture<Void> configFuture = arduinoAdapter.configureLauncher(configCommand)
                        .exceptionally(ex -> {
                            log.warn("Ошибка конфигурации пускалки {}: {}", launcherId, ex.getMessage());
                            return null;
                        });
                configFutures.add(configFuture);
            } catch (Exception e) {
                log.warn("Ошибка при конфигурации пускалки {}: {}", launcherId, e.getMessage());
            }
        }
        
        // Ждем завершения всех конфигураций (с таймаутом), если есть что ждать
        if (!configFutures.isEmpty()) {
            CompletableFuture<Void> allConfigs = CompletableFuture.allOf(
                    configFutures.toArray(new CompletableFuture[0]));
            try {
                allConfigs.get(2, TimeUnit.SECONDS);
            } catch (java.util.concurrent.TimeoutException e) {
                log.warn("Таймаут при ожидании конфигурации пускалок (2 секунды)");
            } catch (Exception e) {
                log.warn("Ошибка при ожидании конфигурации пускалок: {}", e.getMessage());
            }
        }
        
        // Создаем задачу периодического опроса
        ScheduledFuture<?> task = scheduler.scheduleWithFixedDelay(() -> {
            try {
                long sweepStart = System.nanoTime();
                long accumulatedMs = 0;
                int processed = 0;

                for (Long launcherId : launcherIds) {
                    long singleStart = System.nanoTime();
                    try {
                        requestTelemetry(launcherId).join();
                        long singleDurationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - singleStart);
                        accumulatedMs += singleDurationMs;
                        processed++;
                    } catch (Exception e) {
                        Throwable cause = e.getCause() != null ? e.getCause() : e;
                        log.warn("Ошибка опроса телеметрии для пускалки {}: {}", launcherId, cause.getMessage());
                    }
                }

                long sweepDurationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - sweepStart);
                if (!launcherIds.isEmpty()) {
                    long averageMs = processed > 0 ? accumulatedMs / processed : sweepDurationMs;
                    // Сохраняем среднее время опроса для использования при планировании пусков
                    averagePollingTimeMs.put(programId, averageMs);
                    log.info("Опрос телеметрии завершён: устройств={}, успешно={}, суммарно={} мс, среднее={} мс",
                            launcherIds.size(), processed, sweepDurationMs, averageMs);
                }
            } catch (Exception e) {
                log.error("Ошибка в задаче опроса телеметрии", e);
            }
        }, 0, TELEMETRY_POLL_INTERVAL_MS, TimeUnit.MILLISECONDS);
        
        activePollingTasks.put(programId, task);
    }

    /**
     * Останавливает периодический опрос телеметрии для программы.
     * 
     * @param programId ID программы
     */
    public void stopTelemetryPolling(Long programId) {
        ScheduledFuture<?> task = activePollingTasks.remove(programId);
        if (task != null && !task.isCancelled()) {
            task.cancel(false);
        }
    }

    /**
     * Останавливает все активные задачи опроса телеметрии.
     */
    public void stopAllTelemetryPolling() {
        for (ScheduledFuture<?> task : activePollingTasks.values()) {
            if (task != null && !task.isCancelled()) {
                task.cancel(false);
            }
        }
        activePollingTasks.clear();
    }

    /**
     * Получает список ID пускалок, задействованных в программе.
     * 
     * @param programId ID программы
     * @return список ID пускалок
     */
    public Set<Long> getProgramLauncherIds(Long programId) {
        Program program = getProgram(programId);
        List<ProgramStep> steps = programStepRepository.findByProgramOrderByOffsetMillisAsc(program);
        return steps.stream()
                .map(step -> step.getLauncher().getId())
                .collect(Collectors.toSet());
    }

    public ChannelDropEvent registerChannelDrop(Long programId, Long launcherId, int channelIndex) {
        Program program = getProgram(programId);
        Launcher launcher = launcherService.getById(launcherId);
        Optional<ChannelDropEvent> existing = channelDropEventRepository
                .findFirstByProgramAndLauncherAndChannelIndexAndResolvedFalse(program, launcher, channelIndex);
        if (existing.isPresent()) {
            return existing.get();
        }
        ChannelDropEvent event = new ChannelDropEvent();
        event.setProgram(program);
        event.setLauncher(launcher);
        event.setChannelIndex(channelIndex);
        event.setDetectedAt(Instant.now());
        event.setFirstOccurrence(true);
        event.setResolved(false);
        return channelDropEventRepository.save(event);
    }

    public ChannelDropEvent resolveChannelDrop(Long eventId) {
        ChannelDropEvent event = channelDropEventRepository.findById(eventId)
                .orElseThrow(() -> new EntityNotFoundException("Событие ChannelDrop не найдено: " + eventId));
        event.setResolved(true);
        event.setResolvedAt(Instant.now());
        return channelDropEventRepository.save(event);
    }

    private void logEvent(Program program,
                          Launcher launcher,
                          LaunchEventType type,
                          String operatorId) {
        LaunchEvent event = new LaunchEvent();
        event.setProgram(program);
        event.setLauncher(launcher);
        event.setEventType(type);
        event.setOccurredAt(Instant.now());
        event.setOperatorId(operatorId);
        launchEventRepository.save(event);
    }

    private Program getProgram(Long programId) {
        return programRepository.findById(programId)
                .orElseThrow(() -> new EntityNotFoundException("Программа не найдена: " + programId));
    }

    private LauncherCommand toCommand(Launcher launcher, byte[] channelMask) {
        byte[] mask = channelMask != null ? channelMask : new byte[launcher.getBankDepth()];
        if (mask.length != launcher.getBankDepth()) {
            throw new IllegalArgumentException("Размер маски каналов должен совпадать с bankDepth");
        }
        return LauncherCommand.builder()
                .launcherId(launcher.getId().intValue())
                .bankDepth(launcher.getBankDepth())
                .rfChannel(launcher.getRfChannel())
                .txAddress(launcher.getTxAddress())
                .rxAddress(launcher.getRxAddress())
                .cryptKey1(launcher.getCryptKey1())
                .cryptKey2(launcher.getCryptKey2())
                .channelMask(mask)
                .build();
    }
}


