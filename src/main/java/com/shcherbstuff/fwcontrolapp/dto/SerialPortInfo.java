package com.shcherbstuff.fwcontrolapp.dto;

public record SerialPortInfo(
        String portName,
        String description,
        boolean isOpen
) {
}

