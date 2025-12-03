package com.shcherbstuff.fwcontrolapp.serial;

import com.shcherbstuff.fwcontrolapp.config.SerialPortProperties;
import com.shcherbstuff.fwcontrolapp.dto.SerialPortInfo;
import com.shcherbstuff.fwcontrolapp.dto.SerialPortStatusResponse;
import com.shcherbstuff.fwcontrolapp.telemetry.TelemetryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * Управляет последовательной (одна команда — один ответ) коммуникацией с USB-бриджем.
 * Весь обмен выполняется синхронно внутри критической секции {@code ioLock}, что исключает гонки
 * и гарантирует строгий порядок: ПК → бридж → пускалка → ответ.
 */
@Component
public class SerialPortManager implements SmartLifecycle, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(SerialPortManager.class);
    private static final int DEFAULT_BUFFER_CAPACITY = 8192;

    private final SerialPortProperties properties;
    private final SerialTransportFactory transportFactory;
    private final TelemetryService telemetryService;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Object ioLock = new Object();
    private final ConcurrentHashMap<Integer, LauncherConfig> launcherConfigs = new ConcurrentHashMap<>();

    private SerialTransport transport;
    private InputStream input;
    private OutputStream output;
    private ByteBuffer readBuffer = ByteBuffer.allocate(DEFAULT_BUFFER_CAPACITY);
    private final Deque<SerialFrame> frameQueue = new ArrayDeque<>();
    private String currentPortName;
    private boolean serialLoggingEnabled;

    public SerialPortManager(SerialPortProperties properties,
                             SerialTransportFactory transportFactory,
                             TelemetryService telemetryService) {
        this.properties = properties;
        this.transportFactory = transportFactory;
        this.telemetryService = telemetryService;
    }

    /**
     * Синхронно отправляет конфигурацию пускалки и ожидает подтверждение от бриджа.
     */
    public CompletableFuture<Void> configureLauncher(LauncherConfig config) {
        Objects.requireNonNull(config, "config");
        if (!isRunning()) {
            return CompletableFuture.failedFuture(new SerialCommunicationException("SerialPortManager не запущен"));
        }
        try {
            doConfigure(config);
            return CompletableFuture.completedFuture(null);
        } catch (SerialCommunicationException ex) {
            return CompletableFuture.failedFuture(ex);
        }
    }

    /**
     * Синхронно отправляет запрос телеметрии/пуска и возвращает ответ бриджа.
     */
    public CompletableFuture<TelemetryPacket> submit(BridgeRequest request) {
        Objects.requireNonNull(request, "request");
        if (!isRunning()) {
            return CompletableFuture.failedFuture(new SerialCommunicationException("SerialPortManager не запущен"));
        }
        try {
            TelemetryPacket packet = doSubmit(request);
            return CompletableFuture.completedFuture(packet);
        } catch (SerialCommunicationException ex) {
            return CompletableFuture.failedFuture(ex);
        }
    }

    private void doConfigure(LauncherConfig config) {
        ensureTransport();
        if (config.getBankDepth() <= 0) {
            throw new SerialCommunicationException("bankDepth должен быть больше нуля");
        }

        Duration timeout = getRequestTimeout();
        SerialFrame frame = new SerialFrame(MessageType.CONFIG, config.toPayload());

        synchronized (ioLock) {
            // Очищаем очередь и буфер перед началом новой операции
            clearPendingData();
            
            try {
                sendFrame(frame, "CONFIG launcherId=" + config.getLauncherId());
                SerialFrame response = awaitFrame(timeout, "CONFIG", MessageType.CONFIG);

                if (response.type() == MessageType.ERROR) {
                    throw buildError(response.payload());
                }
                if (response.type() != MessageType.CONFIG) {
                    throw new SerialCommunicationException("Ожидался ответ CONFIG, получен " + response.type());
                }
                validateConfigAck(config, response.payload());
                launcherConfigs.put(config.getLauncherId(), config);
            } catch (SerialCommunicationException e) {
                // После ошибки очищаем данные, чтобы они не мешали следующему запросу
                clearPendingData();
                throw e;
            }
        }
    }

    private TelemetryPacket doSubmit(BridgeRequest request) {
        LauncherConfig config = launcherConfigs.get(request.getLauncherId());
        if (config == null) {
            throw new SerialCommunicationException("Пускалка " + request.getLauncherId() + " не сконфигурирована");
        }
        if (request.getType() == MessageType.FIRE_REQ
                && request.getChannelMask().length != config.getBankDepth()) {
            throw new SerialCommunicationException("Размер mask(" + request.getChannelMask().length
                    + ") != bankDepth(" + config.getBankDepth() + ")");
        }

        Duration timeout = getRequestTimeout();
        SerialFrame frame = new SerialFrame(request.getType(), buildPayload(request));

        synchronized (ioLock) {
            // Очищаем очередь и буфер перед началом новой операции
            clearPendingData();
            boolean previousLoggingState = serialLoggingEnabled;
            serialLoggingEnabled = request.getType() == MessageType.FIRE_REQ;
            long startedAt = System.nanoTime();
            try {
                sendFrame(frame, "REQ " + request.getType() + " launcherId=" + request.getLauncherId());
                SerialFrame response = awaitFrame(timeout, request.getType().name(), MessageType.TEL_RESP);
                long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);

                if (response.type() == MessageType.ERROR) {
                    throw buildError(response.payload());
                }
                if (response.type() != MessageType.TEL_RESP) {
                    throw new SerialCommunicationException("Ожидался TEL_RESP, получен " + response.type());
                }

                TelemetryPacket packet = TelemetryPacket.fromPayload(response.payload(), config.getBankDepth());
                telemetryService.updateFromPacket(packet);
                if (serialLoggingEnabled) {
                    log.info("<<< [FIRE] launcherId={} ответ за {} мс, связь={}\n{}",
                            packet.getLauncherId(), durationMs, packet.isConnectionOk() ? "OK" : "NO",
                            formatChannelMatrix(packet));
                }
                return packet;
            } catch (SerialCommunicationException e) {
                // После ошибки очищаем данные, чтобы они не мешали следующему запросу
                clearPendingData();
                throw e;
            } finally {
                serialLoggingEnabled = previousLoggingState;
            }
        }
    }

    private void validateConfigAck(LauncherConfig config, byte[] payload) {
        if (payload == null || payload.length < 1) {
            throw new SerialCommunicationException("Ответ CONFIG пустой");
        }
        int ackId = Byte.toUnsignedInt(payload[0]);
        if (ackId != config.getLauncherId()) {
            throw new SerialCommunicationException(
                    "Ответ CONFIG для launcherId=" + ackId + " (ожидалось " + config.getLauncherId() + ")");
        }
    }

    private SerialCommunicationException buildError(byte[] payload) {
        int code = payload != null && payload.length > 0 ? Byte.toUnsignedInt(payload[0]) : 0;
        int detail = payload != null && payload.length > 1 ? Byte.toUnsignedInt(payload[1]) : 0;
        return new SerialCommunicationException("Бридж вернул ошибку: code=" + code + " detail=" + detail);
    }

    private Duration getRequestTimeout() {
        long timeout = Math.max(properties.getRequestTimeoutMs(), 10);
        return Duration.ofMillis(timeout);
    }

    private void ensureTransport() {
        SerialTransport current = transport;
        if (current == null || !current.isOpen()) {
            throw new SerialCommunicationException("Серийный порт недоступен");
        }
    }

    private void sendFrame(SerialFrame frame, String label) {
        if (output == null) {
            throw new SerialCommunicationException("Выходной поток порта не готов");
        }
        try {
            byte[] encoded = SerialFrameCodec.encode(frame);
            if (serialLoggingEnabled) {
                log.debug(">>> [{}] {} байт\n{}", label, encoded.length, formatHexDump(encoded));
            }
            output.write(encoded);
            output.flush();
        } catch (IOException e) {
            throw new SerialCommunicationException("Ошибка отправки кадра: " + e.getMessage(), e);
        }
    }

    private SerialFrame awaitFrame(Duration timeout, String context, MessageType expectedType) {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (true) {
            // Проверяем очередь на наличие нужного типа фрейма
            if (!frameQueue.isEmpty()) {
                if (expectedType == null) {
                    // Если тип не указан, возвращаем первый фрейм
                    return frameQueue.pollFirst();
                }
                // Ищем фрейм нужного типа, пропуская неправильные
                SerialFrame found = null;
                Deque<SerialFrame> toDiscard = new ArrayDeque<>();
                for (SerialFrame frame : frameQueue) {
                    if (frame.type() == expectedType) {
                        found = frame;
                        break;
                    } else {
                        toDiscard.add(frame);
                    }
                }
                if (found != null) {
                    frameQueue.remove(found);
                    // Удаляем пропущенные фреймы и логируем их
                    while (!toDiscard.isEmpty()) {
                        SerialFrame discarded = toDiscard.pollFirst();
                        frameQueue.remove(discarded);
                        log.warn("Пропущен неожиданный фрейм типа {} при ожидании {} для {}", 
                                discarded.type(), expectedType, context);
                    }
                    return found;
                }
                // Если в очереди нет нужного типа, но есть другие фреймы - удаляем их
                while (!frameQueue.isEmpty()) {
                    SerialFrame discarded = frameQueue.pollFirst();
                    log.warn("Пропущен неожиданный фрейм типа {} при ожидании {} для {}", 
                            discarded.type(), expectedType, context);
                }
            }
            long remainingNanos = deadline - System.nanoTime();
            if (remainingNanos <= 0) {
                throw new SerialCommunicationException(
                        "Таймаут ожидания ответа (" + timeout.toMillis() + " мс) для " + context);
            }
            int read = readChunk();
            if (read < 0) {
                throw new SerialCommunicationException("Порт закрыт удалённой стороной");
            }
        }
    }

    private int readChunk() {
        if (input == null) {
            throw new SerialCommunicationException("Входной поток порта не готов");
        }
        try {
            byte[] chunk = new byte[256];
            int read = input.read(chunk);
            if (read > 0) {
                ensureBufferCapacity(read);
                readBuffer.put(chunk, 0, read);
                List<SerialFrame> frames = SerialFrameCodec.decode(readBuffer);
                if (!frames.isEmpty()) {
                    frames.forEach(frameQueue::offer);
                }
                if (serialLoggingEnabled) {
                    log.debug("<<< [RX] {} байт\n{}", read, formatHexDump(Arrays.copyOf(chunk, read)));
                }
            }
            return read;
        } catch (IOException e) {
            throw new SerialCommunicationException("Ошибка чтения из порта: " + e.getMessage(), e);
        }
    }

    /**
     * Очищает очередь фреймов и буфер чтения от старых данных.
     * Вызывается перед началом новой операции и после ошибок.
     */
    private void clearPendingData() {
        int discardedFrames = frameQueue.size();
        frameQueue.clear();
        readBuffer.clear();
        if (discardedFrames > 0 && serialLoggingEnabled) {
            log.debug("Очищено {} отложенных фреймов и буфер чтения", discardedFrames);
        }
    }

    private void ensureBufferCapacity(int bytesToAdd) {
        if (readBuffer.remaining() >= bytesToAdd) {
            return;
        }
        int newCapacity = readBuffer.capacity();
        int required = readBuffer.position() + bytesToAdd;
        while (newCapacity < required) {
            newCapacity *= 2;
        }
        ByteBuffer expanded = ByteBuffer.allocate(newCapacity);
        readBuffer.flip();
        expanded.put(readBuffer);
        readBuffer = expanded;
    }

    private static byte[] buildPayload(BridgeRequest request) {
        byte[] mask = request.getChannelMask();
        byte[] payload = new byte[1 + mask.length];
        payload[0] = (byte) request.getLauncherId();
        if (mask.length > 0) {
            System.arraycopy(mask, 0, payload, 1, mask.length);
        }
        return payload;
    }

    @Override
    public void start() {
        if (running.compareAndSet(false, true)) {
            openPort();
        }
    }

    private void openPort() {
        String portName = properties.getPortName();
        if (portName == null || portName.isBlank()) {
            log.warn("COM-порт не настроен. Менеджер работает в оффлайн-режиме.");
            return;
        }
        int baudRate = properties.getBaudRate();
        try {
            SerialTransport newTransport = transportFactory.create(portName, baudRate);
            newTransport.open();
            input = newTransport.getInputStream();
            output = newTransport.getOutputStream();
            readBuffer = ByteBuffer.allocate(DEFAULT_BUFFER_CAPACITY);
            frameQueue.clear();

            SerialTransport oldTransport = transport;
            transport = newTransport;
            currentPortName = portName;

            if (oldTransport != null) {
                try {
                    oldTransport.close();
                } catch (IOException e) {
                    log.warn("Ошибка закрытия предыдущего порта", e);
                }
            }
            log.info("Серийный порт {} открыт со скоростью {}", portName, baudRate);
        } catch (IOException e) {
            throw new SerialCommunicationException("Не удалось открыть порт " + portName, e);
        }
    }

    @Override
    public void stop() {
        if (running.compareAndSet(true, false)) {
            closeTransport();
        }
    }

    private void closeTransport() {
        SerialTransport current = transport;
        transport = null;
        input = null;
        output = null;
        if (current != null) {
            try {
                current.close();
            } catch (IOException e) {
                log.warn("Ошибка закрытия порта", e);
            }
        }
    }

    @Override
    public boolean isRunning() {
        return running.get();
    }

    @Override
    public void destroy() {
        stop();
    }

    public List<SerialPortInfo> getAvailablePorts() {
        return Arrays.stream(com.fazecast.jSerialComm.SerialPort.getCommPorts())
                .map(port -> new SerialPortInfo(
                        port.getSystemPortName(),
                        port.getDescriptivePortName(),
                        port.isOpen()))
                .collect(Collectors.toList());
    }

    public SerialPortStatusResponse getStatus() {
        boolean connected = transport != null && transport.isOpen();
        String portName = connected ? currentPortName : (properties.getPortName() != null ? properties.getPortName() : "");
        return new SerialPortStatusResponse(
                connected,
                portName,
                properties.getBaudRate(),
                isRunning()
        );
    }

    public synchronized void reconnect(String portName, Integer baudRate) throws IOException {
        if (portName == null || portName.isBlank()) {
            throw new IllegalArgumentException("Имя порта не может быть пустым");
        }
        int baud = baudRate != null ? baudRate : properties.getBaudRate();
        properties.setPortName(portName);
        if (baudRate != null) {
            properties.setBaudRate(baud);
        }
        if (running.get()) {
            closeTransport();
            openPort();
        } else {
            currentPortName = portName;
        }
    }

    public synchronized void disconnect() throws IOException {
        properties.setPortName("");
        currentPortName = null;
        closeTransport();
    }

    private static String formatHexDump(byte[] data) {
        if (data == null || data.length == 0) {
            return "<пусто>";
        }

        StringBuilder sb = new StringBuilder();
        int bytesPerLine = 16;

        for (int i = 0; i < data.length; i += bytesPerLine) {
            sb.append(String.format("%04X:  ", i));

            for (int j = 0; j < bytesPerLine; j++) {
                int idx = i + j;
                if (idx < data.length) {
                    sb.append(String.format("%02X", data[idx] & 0xFF));
                } else {
                    sb.append("  ");
                }

                if (j < bytesPerLine - 1) {
                    sb.append((j + 1) % 8 == 0 ? "  " : " ");
                }
            }

            sb.append("  | ");
            for (int j = 0; j < bytesPerLine && (i + j) < data.length; j++) {
                byte b = data[i + j];
                sb.append((b >= 32 && b < 127) ? (char) b : '.');
            }

            if (i + bytesPerLine < data.length) {
                sb.append('\n');
            }
        }

        return sb.toString();
    }

    /**
     * Форматирует таблицу состояния каналов прозвонки.
     * Таблица имеет размер 8xN, где 8 - количество каналов на плате, N - количество плат (bankDepth).
     * 0 означает отсутствие прозвонки, 1 - наличие прозвонки.
     */
    private static String formatChannelMatrix(TelemetryPacket packet) {
        byte[] channels = packet.getChannels();
        int bankDepth = channels.length;
        if (bankDepth == 0) {
            return "Таблица каналов: пусто";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Таблица состояния каналов (0=нет, 1=есть):\n");
        
        // Заголовок: номер канала и номера плат
        sb.append("Канал\\Плата |");
        for (int bank = 0; bank < bankDepth; bank++) {
            sb.append(String.format(" %2d |", bank));
        }
        sb.append("\n");
        
        // Разделительная линия
        sb.append("------------|");
        for (int bank = 0; bank < bankDepth; bank++) {
            sb.append("-----|");
        }
        sb.append("\n");
        
        // Строки для каждого канала (0-7)
        for (int channel = 0; channel < 8; channel++) {
            sb.append(String.format("   Канал %2d |", channel));
            for (int bank = 0; bank < bankDepth; bank++) {
                byte bankData = channels[bank];
                int bit = (bankData >> channel) & 1;
                sb.append(String.format("  %d  |", bit));
            }
            sb.append("\n");
        }

        return sb.toString();
    }
}

