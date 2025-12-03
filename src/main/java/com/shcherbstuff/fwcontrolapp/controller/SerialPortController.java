package com.shcherbstuff.fwcontrolapp.controller;

import com.shcherbstuff.fwcontrolapp.dto.SerialPortConnectRequest;
import com.shcherbstuff.fwcontrolapp.dto.SerialPortInfo;
import com.shcherbstuff.fwcontrolapp.dto.SerialPortStatusResponse;
import com.shcherbstuff.fwcontrolapp.serial.SerialCommunicationException;
import com.shcherbstuff.fwcontrolapp.serial.SerialPortManager;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/serial")
public class SerialPortController {

    private static final Logger log = LoggerFactory.getLogger(SerialPortController.class);

    private final SerialPortManager serialPortManager;

    public SerialPortController(SerialPortManager serialPortManager) {
        this.serialPortManager = serialPortManager;
    }

    /**
     * Получить список доступных серийных портов.
     */
    @GetMapping("/ports")
    public ResponseEntity<List<SerialPortInfo>> getAvailablePorts() {
        try {
            List<SerialPortInfo> ports = serialPortManager.getAvailablePorts();
            return ResponseEntity.ok(ports);
        } catch (Exception e) {
            log.error("Ошибка при получении списка портов", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Получить статус соединения с серийным портом.
     */
    @GetMapping("/status")
    public ResponseEntity<SerialPortStatusResponse> getStatus() {
        try {
            SerialPortStatusResponse status = serialPortManager.getStatus();
            return ResponseEntity.ok(status);
        } catch (Exception e) {
            log.error("Ошибка при получении статуса порта", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Подключиться к указанному серийному порту.
     */
    @PostMapping("/connect")
    public ResponseEntity<?> connect(@Valid @RequestBody SerialPortConnectRequest request) {
        try {
            serialPortManager.reconnect(request.portName(), request.baudRate());
            SerialPortStatusResponse status = serialPortManager.getStatus();
            return ResponseEntity.ok(status);
        } catch (IllegalArgumentException e) {
            log.warn("Некорректный запрос подключения: {}", e.getMessage());
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (SerialCommunicationException e) {
            log.error("Ошибка связи при подключении к порту {}: {}", request.portName(), e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(e.getMessage());
        } catch (IOException e) {
            log.error("Ошибка ввода-вывода при подключении к порту {}", request.portName(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Ошибка подключения: " + e.getMessage());
        } catch (Exception e) {
            log.error("Неожиданная ошибка при подключении к порту {}", request.portName(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Неожиданная ошибка: " + e.getMessage());
        }
    }

    /**
     * Отключиться от текущего серийного порта.
     */
    @PostMapping("/disconnect")
    public ResponseEntity<?> disconnect() {
        try {
            serialPortManager.disconnect();
            SerialPortStatusResponse status = serialPortManager.getStatus();
            return ResponseEntity.ok(status);
        } catch (IOException e) {
            log.error("Ошибка ввода-вывода при отключении от порта", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Ошибка отключения: " + e.getMessage());
        } catch (Exception e) {
            log.error("Неожиданная ошибка при отключении от порта", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Неожиданная ошибка: " + e.getMessage());
        }
    }
}

