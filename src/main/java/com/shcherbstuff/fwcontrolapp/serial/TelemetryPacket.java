package com.shcherbstuff.fwcontrolapp.serial;

import java.time.Instant;
import java.util.Arrays;
import java.util.Objects;

public final class TelemetryPacket {

    private final int launcherId;
    private final Instant timestamp;
    private final int statusFlags;
    private final boolean connectionOk;
    private final byte[] channels;
    private final byte[] cryptKey1;
    private final byte[] cryptKey2;

    private TelemetryPacket(Builder builder) {
        this.launcherId = builder.launcherId;
        this.timestamp = Objects.requireNonNull(builder.timestamp, "timestamp");
        this.statusFlags = builder.statusFlags;
        this.connectionOk = builder.connectionOk;
        this.channels = Arrays.copyOf(builder.channels, builder.channels.length);
        this.cryptKey1 = Arrays.copyOf(builder.cryptKey1, builder.cryptKey1.length);
        this.cryptKey2 = Arrays.copyOf(builder.cryptKey2, builder.cryptKey2.length);
    }

    public int getLauncherId() {
        return launcherId;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public int getBankDepth() {
        return channels.length;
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

    public byte[] getCryptKey1() {
        return Arrays.copyOf(cryptKey1, cryptKey1.length);
    }

    public byte[] getCryptKey2() {
        return Arrays.copyOf(cryptKey2, cryptKey2.length);
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Парсит payload телеметрического ответа.
     * Формат: [launcherId:1][timestamp:4][statusFlags:1][connectionOk:1][channels:N][cryptKey1:4][cryptKey2:4]
     * Размер channels определяется из длины payload.
     */
    public static TelemetryPacket fromPayload(byte[] payload, int expectedBankDepth) {
        // Минимальный размер: launcherId(1) + timestamp(4) + statusFlags(1) + connectionOk(1) + keys(8) = 15
        if (payload.length < 15) {
            throw new IllegalArgumentException("Payload too short for TEL_RESP: " + payload.length);
        }
        
        int offset = 0;
        int launcherId = Byte.toUnsignedInt(payload[offset++]);

        long timestampMillis = (long) Byte.toUnsignedInt(payload[offset++]);
        timestampMillis |= ((long) Byte.toUnsignedInt(payload[offset++]) << 8);
        timestampMillis |= ((long) Byte.toUnsignedInt(payload[offset++]) << 16);
        timestampMillis |= ((long) Byte.toUnsignedInt(payload[offset++]) << 24);

        int statusFlags = Byte.toUnsignedInt(payload[offset++]);
        boolean connectionOk = payload[offset++] != 0;

        // Вычисляем размер channels из оставшейся длины payload
        int remainingBytes = payload.length - offset;
        int channelsSize = remainingBytes - 8; // минус 2 ключа по 4 байта
        
        if (channelsSize < 0 || channelsSize > 8) {
            throw new IllegalArgumentException("Invalid channels size: " + channelsSize + " (payload length: " + payload.length + ")");
        }
        
        // Если передан expectedBankDepth, проверяем соответствие
        if (expectedBankDepth > 0 && channelsSize != expectedBankDepth) {
            throw new IllegalArgumentException("Channels size mismatch: expected " + expectedBankDepth + ", got " + channelsSize);
        }

        byte[] channels = Arrays.copyOfRange(payload, offset, offset + channelsSize);
        offset += channelsSize;

        byte[] key1 = Arrays.copyOfRange(payload, offset, offset + 4);
        offset += 4;
        byte[] key2 = Arrays.copyOfRange(payload, offset, offset + 4);

        return TelemetryPacket.builder()
                .launcherId(launcherId)
                .timestamp(Instant.ofEpochMilli(timestampMillis))
                .statusFlags(statusFlags)
                .connectionOk(connectionOk)
                .channels(channels)
                .cryptKey1(key1)
                .cryptKey2(key2)
                .build();
    }
    
    /**
     * Парсит payload без указания ожидаемого размера (для обратной совместимости).
     */
    public static TelemetryPacket fromPayload(byte[] payload) {
        return fromPayload(payload, 0);
    }

    public static final class Builder {
        private int launcherId;
        private Instant timestamp;
        private int statusFlags;
        private boolean connectionOk;
        private byte[] channels = new byte[0];
        private byte[] cryptKey1 = new byte[4];
        private byte[] cryptKey2 = new byte[4];

        private Builder() {
        }

        public Builder launcherId(int launcherId) {
            this.launcherId = launcherId;
            return this;
        }

        public Builder timestamp(Instant timestamp) {
            this.timestamp = timestamp;
            return this;
        }

        public Builder statusFlags(int statusFlags) {
            this.statusFlags = statusFlags;
            return this;
        }

        public Builder connectionOk(boolean connectionOk) {
            this.connectionOk = connectionOk;
            return this;
        }

        public Builder channels(byte[] channels) {
            this.channels = Arrays.copyOf(channels, channels.length);
            return this;
        }

        public Builder cryptKey1(byte[] cryptKey1) {
            this.cryptKey1 = Arrays.copyOf(cryptKey1, cryptKey1.length);
            return this;
        }

        public Builder cryptKey2(byte[] cryptKey2) {
            this.cryptKey2 = Arrays.copyOf(cryptKey2, cryptKey2.length);
            return this;
        }

        public TelemetryPacket build() {
            if (timestamp == null) {
                throw new IllegalStateException("timestamp not set");
            }
            if (channels.length > 8) {
                throw new IllegalArgumentException("channels length must be <= 8, got " + channels.length);
            }
            return new TelemetryPacket(this);
        }
    }
}


