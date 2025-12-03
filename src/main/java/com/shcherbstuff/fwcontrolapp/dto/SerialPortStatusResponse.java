package com.shcherbstuff.fwcontrolapp.dto;

public record SerialPortStatusResponse(
        boolean connected,
        String portName,
        int baudRate,
        boolean isRunning
) {
}

