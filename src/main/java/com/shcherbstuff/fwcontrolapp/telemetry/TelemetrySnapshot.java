package com.shcherbstuff.fwcontrolapp.telemetry;

import java.time.Instant;
import java.util.Arrays;

public final class TelemetrySnapshot {

    private final int launcherId;
    private final Instant timestamp;
    private final int bankDepth;
    private final int statusFlags;
    private final boolean connectionOk;
    private final byte[] channels;

    public TelemetrySnapshot(int launcherId,
                             Instant timestamp,
                             int bankDepth,
                             int statusFlags,
                             boolean connectionOk,
                             byte[] channels) {
        this.launcherId = launcherId;
        this.timestamp = timestamp;
        this.bankDepth = bankDepth;
        this.statusFlags = statusFlags;
        this.connectionOk = connectionOk;
        this.channels = Arrays.copyOf(channels, channels.length);
    }

    public int getLauncherId() {
        return launcherId;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public int getBankDepth() {
        return bankDepth;
    }

    public int getStatusFlags() {
        return statusFlags;
    }

    public boolean isConnectionOk() {
        return connectionOk;
    }

    public byte[] getChannels() {
        return Arrays.copyOf(channels, channels.length);
    }
}







