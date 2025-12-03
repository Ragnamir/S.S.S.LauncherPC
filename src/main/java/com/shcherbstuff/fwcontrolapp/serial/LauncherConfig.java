package com.shcherbstuff.fwcontrolapp.serial;

import java.util.Arrays;
import java.util.Objects;

/**
 * Конфигурация пускалки для USB-бриджа.
 * Содержит параметры, которые передаются один раз при инициализации.
 */
public final class LauncherConfig {

    private final int launcherId;
    private final int bankDepth;
    private final int rfChannel;
    private final byte[] txAddress;
    private final byte[] rxAddress;
    private final byte[] cryptKey1;
    private final byte[] cryptKey2;

    private LauncherConfig(Builder builder) {
        this.launcherId = builder.launcherId;
        this.bankDepth = builder.bankDepth;
        this.rfChannel = builder.rfChannel;
        this.txAddress = safeCopy(builder.txAddress, 5, "txAddress");
        this.rxAddress = safeCopy(builder.rxAddress, 5, "rxAddress");
        this.cryptKey1 = safeCopy(builder.cryptKey1, 4, "cryptKey1");
        this.cryptKey2 = safeCopy(builder.cryptKey2, 4, "cryptKey2");
    }

    public int getLauncherId() {
        return launcherId;
    }

    public int getBankDepth() {
        return bankDepth;
    }

    public int getRfChannel() {
        return rfChannel;
    }

    public byte[] getTxAddress() {
        return Arrays.copyOf(txAddress, txAddress.length);
    }

    public byte[] getRxAddress() {
        return Arrays.copyOf(rxAddress, rxAddress.length);
    }

    public byte[] getCryptKey1() {
        return Arrays.copyOf(cryptKey1, cryptKey1.length);
    }

    public byte[] getCryptKey2() {
        return Arrays.copyOf(cryptKey2, cryptKey2.length);
    }

    /**
     * Создает payload для отправки конфигурации в бридж.
     * Формат: [launcherId:1][bankDepth:1][rfChannel:1][txAddress:5][rxAddress:5][cryptKey1:4][cryptKey2:4]
     */
    public byte[] toPayload() {
        byte[] payload = new byte[1 + 1 + 1 + 5 + 5 + 4 + 4];
        int offset = 0;
        payload[offset++] = (byte) launcherId;
        payload[offset++] = (byte) bankDepth;
        payload[offset++] = (byte) rfChannel;
        System.arraycopy(txAddress, 0, payload, offset, 5);
        offset += 5;
        System.arraycopy(rxAddress, 0, payload, offset, 5);
        offset += 5;
        System.arraycopy(cryptKey1, 0, payload, offset, 4);
        offset += 4;
        System.arraycopy(cryptKey2, 0, payload, offset, 4);
        return payload;
    }

    private static byte[] safeCopy(byte[] input, int expected, String field) {
        if (input == null) {
            throw new IllegalArgumentException(field + " is null");
        }
        if (input.length != expected) {
            throw new IllegalArgumentException(field + " length must be " + expected + ", actual " + input.length);
        }
        return Arrays.copyOf(input, input.length);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private int launcherId;
        private int bankDepth;
        private int rfChannel;
        private byte[] txAddress;
        private byte[] rxAddress;
        private byte[] cryptKey1;
        private byte[] cryptKey2;

        private Builder() {
        }

        public Builder launcherId(int launcherId) {
            this.launcherId = launcherId;
            return this;
        }

        public Builder bankDepth(int bankDepth) {
            this.bankDepth = bankDepth;
            return this;
        }

        public Builder rfChannel(int rfChannel) {
            this.rfChannel = rfChannel;
            return this;
        }

        public Builder txAddress(byte[] txAddress) {
            this.txAddress = txAddress;
            return this;
        }

        public Builder rxAddress(byte[] rxAddress) {
            this.rxAddress = rxAddress;
            return this;
        }

        public Builder cryptKey1(byte[] cryptKey1) {
            this.cryptKey1 = cryptKey1;
            return this;
        }

        public Builder cryptKey2(byte[] cryptKey2) {
            this.cryptKey2 = cryptKey2;
            return this;
        }

        public LauncherConfig build() {
            if (bankDepth <= 0 || bankDepth > 8) {
                throw new IllegalArgumentException("bankDepth must be between 1 and 8");
            }
            if (rfChannel < 0 || rfChannel > 125) {
                throw new IllegalArgumentException("rfChannel must be between 0 and 125");
            }
            Objects.requireNonNull(txAddress, "txAddress");
            Objects.requireNonNull(rxAddress, "rxAddress");
            Objects.requireNonNull(cryptKey1, "cryptKey1");
            Objects.requireNonNull(cryptKey2, "cryptKey2");
            return new LauncherConfig(this);
        }
    }
}

