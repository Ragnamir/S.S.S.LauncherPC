package com.shcherbstuff.fwcontrolapp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "serial.port")
public class SerialPortProperties {

    /**
     * Имя COM-порта (например, COM5 или /dev/ttyACM0).
     */
    private String portName = "";

    /**
     * Скорость обмена.
     */
    private int baudRate = 115_200;

    /**
     * Таймаут ожидания ответа от Arduino, мс.
     */
    private int requestTimeoutMs = 80;

    /**
     * Количество повторов при отсутствии ответа.
     */
    private int maxRetries = 3;

    /**
     * Пауза между повторами, мс.
     */
    private int retryPauseMs = 5;

    /**
     * Размер очереди команд.
     */
    private int queueSize = 16;

    public String getPortName() {
        return portName;
    }

    public void setPortName(String portName) {
        this.portName = portName;
    }

    public int getBaudRate() {
        return baudRate;
    }

    public void setBaudRate(int baudRate) {
        this.baudRate = baudRate;
    }

    public int getRequestTimeoutMs() {
        return requestTimeoutMs;
    }

    public void setRequestTimeoutMs(int requestTimeoutMs) {
        this.requestTimeoutMs = requestTimeoutMs;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public int getRetryPauseMs() {
        return retryPauseMs;
    }

    public void setRetryPauseMs(int retryPauseMs) {
        this.retryPauseMs = retryPauseMs;
    }

    public int getQueueSize() {
        return queueSize;
    }

    public void setQueueSize(int queueSize) {
        this.queueSize = queueSize;
    }
}







