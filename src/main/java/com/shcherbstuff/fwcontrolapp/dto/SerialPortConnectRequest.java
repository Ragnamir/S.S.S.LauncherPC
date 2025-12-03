package com.shcherbstuff.fwcontrolapp.dto;

import jakarta.validation.constraints.NotBlank;

public record SerialPortConnectRequest(
        @NotBlank(message = "Имя порта обязательно")
        String portName,
        Integer baudRate
) {
}

