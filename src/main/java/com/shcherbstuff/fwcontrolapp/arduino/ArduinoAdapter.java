package com.shcherbstuff.fwcontrolapp.arduino;

import com.shcherbstuff.fwcontrolapp.serial.BridgeRequest;
import com.shcherbstuff.fwcontrolapp.serial.LauncherConfig;
import com.shcherbstuff.fwcontrolapp.serial.MessageType;
import com.shcherbstuff.fwcontrolapp.serial.SerialPortManager;
import com.shcherbstuff.fwcontrolapp.serial.TelemetryPacket;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Component
public class ArduinoAdapter {

    private final SerialPortManager serialPortManager;

    public ArduinoAdapter(SerialPortManager serialPortManager) {
        this.serialPortManager = serialPortManager;
    }

    /**
     * Конфигурирует пускалку в USB-бридже перед отправкой команд.
     * Должно быть вызвано перед requestTelemetry или fireChannels.
     */
    public CompletableFuture<Void> configureLauncher(LauncherCommand command) {
        LauncherConfig config = LauncherConfig.builder()
                .launcherId(command.getLauncherId())
                .bankDepth(command.getBankDepth())
                .rfChannel(command.getRfChannel())
                .txAddress(command.getTxAddress())
                .rxAddress(command.getRxAddress())
                .cryptKey1(command.getCryptKey1())
                .cryptKey2(command.getCryptKey2())
                .build();
        return serialPortManager.configureLauncher(config);
    }

    public CompletableFuture<TelemetryPacket> requestTelemetry(LauncherCommand command) {
        return serialPortManager.submit(fromCommand(command, MessageType.TEL_REQ));
    }

    public CompletableFuture<TelemetryPacket> fireChannels(LauncherCommand command) {
        return serialPortManager.submit(fromCommand(command, MessageType.FIRE_REQ));
    }

    private static BridgeRequest fromCommand(LauncherCommand command, MessageType type) {
        return BridgeRequest.builder()
                .type(type)
                .launcherId(command.getLauncherId())
                .channelMask(command.getChannelMask())
                .build();
    }
}


