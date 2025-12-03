package com.shcherbstuff.fwcontrolapp.serial;

import com.fazecast.jSerialComm.SerialPort;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Objects;

public class JSerialCommTransport implements SerialTransport {

    private final String portName;
    private final int baudRate;
    private SerialPort serialPort;

    public JSerialCommTransport(String portName, int baudRate) {
        this.portName = Objects.requireNonNull(portName, "portName");
        this.baudRate = baudRate;
    }

    @Override
    public void open() throws IOException {
        SerialPort port = SerialPort.getCommPort(portName);
        if (!port.openPort()) {
            throw new IOException("Не удалось открыть порт " + portName);
        }
        port.setComPortParameters(baudRate, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
        // Используем блокирующий режим с таймаутом 100 мс для чтения
        // Это предотвращает постоянные исключения при отсутствии данных
        port.setComPortTimeouts(SerialPort.TIMEOUT_READ_BLOCKING | SerialPort.TIMEOUT_WRITE_BLOCKING, 100, 0);
        this.serialPort = port;
    }

    @Override
    public boolean isOpen() {
        return serialPort != null && serialPort.isOpen();
    }

    @Override
    public InputStream getInputStream() throws IOException {
        ensureOpen();
        return serialPort.getInputStream();
    }

    @Override
    public OutputStream getOutputStream() throws IOException {
        ensureOpen();
        return serialPort.getOutputStream();
    }

    private void ensureOpen() throws IOException {
        if (!isOpen()) {
            throw new IOException("Серийный порт не открыт");
        }
    }

    @Override
    public void close() throws IOException {
        if (serialPort != null) {
            serialPort.closePort();
        }
    }
}


