package com.shcherbstuff.fwcontrolapp.arduino;

import java.util.Arrays;
import java.util.Objects;

public final class LauncherCommand {

    private final int launcherId;
    private final int bankDepth;
    private final int rfChannel;
    private final byte[] txAddress;
    private final byte[] rxAddress;
    private final byte[] cryptKey1;
    private final byte[] cryptKey2;
    private final byte[] channelMask;

    private LauncherCommand(Builder builder) {
        this.launcherId = builder.launcherId;
        this.bankDepth = builder.bankDepth;
        this.rfChannel = builder.rfChannel;
        this.txAddress = copy(builder.txAddress, 5, "txAddress");
        this.rxAddress = copy(builder.rxAddress, 5, "rxAddress");
        this.cryptKey1 = copy(builder.cryptKey1, 4, "cryptKey1");
        this.cryptKey2 = copy(builder.cryptKey2, 4, "cryptKey2");
        this.channelMask = builder.channelMask == null ? new byte[0] : Arrays.copyOf(builder.channelMask, builder.channelMask.length);
    }

    private static byte[] copy(byte[] value, int expected, String name) {
        Objects.requireNonNull(value, name + " is null");
        if (value.length != expected) {
            throw new IllegalArgumentException("Поле " + name + " должно иметь длину " + expected);
        }
        return Arrays.copyOf(value, value.length);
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

    public byte[] getChannelMask() {
        return Arrays.copyOf(channelMask, channelMask.length);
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
        private byte[] channelMask;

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

        public Builder channelMask(byte[] channelMask) {
            this.channelMask = channelMask;
            return this;
        }

        public LauncherCommand build() {
            if (bankDepth <= 0 || bankDepth > 8) {
                throw new IllegalArgumentException("bankDepth должен быть в диапазоне 1..8");
            }
            if (rfChannel < 0 || rfChannel > 125) {
                throw new IllegalArgumentException("rfChannel должен быть в диапазоне 0..125");
            }
            if (channelMask != null && channelMask.length != 0 && channelMask.length != bankDepth) {
                throw new IllegalArgumentException("Длина channelMask должна быть 0 либо равна bankDepth");
            }
            return new LauncherCommand(this);
        }
    }
}


