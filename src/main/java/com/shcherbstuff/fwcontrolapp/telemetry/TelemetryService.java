package com.shcherbstuff.fwcontrolapp.telemetry;

import com.shcherbstuff.fwcontrolapp.serial.TelemetryPacket;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

@Service
public class TelemetryService {

    private final ConcurrentHashMap<Integer, TelemetrySnapshot> telemetryByLauncher = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<Consumer<TelemetrySnapshot>> listeners = new CopyOnWriteArrayList<>();

    public void updateFromPacket(TelemetryPacket packet) {
        TelemetrySnapshot snapshot = new TelemetrySnapshot(
                packet.getLauncherId(),
                packet.getTimestamp(),
                packet.getBankDepth(),
                packet.getStatusFlags(),
                packet.isConnectionOk(),
                packet.getChannels()
        );
        telemetryByLauncher.put(packet.getLauncherId(), snapshot);
        listeners.forEach(listener -> listener.accept(snapshot));
    }

    public Optional<TelemetrySnapshot> findByLauncher(int launcherId) {
        return Optional.ofNullable(telemetryByLauncher.get(launcherId));
    }

    public List<TelemetrySnapshot> findAll() {
        return new ArrayList<>(telemetryByLauncher.values());
    }

    public AutoCloseable subscribe(Consumer<TelemetrySnapshot> listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }
}







