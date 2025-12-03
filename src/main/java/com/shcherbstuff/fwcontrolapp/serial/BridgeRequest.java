package com.shcherbstuff.fwcontrolapp.serial;

import java.util.Arrays;
import java.util.Objects;

public final class BridgeRequest {

    private final MessageType type;
    private final int launcherId;
    private final byte[] channelMask;

    private BridgeRequest(Builder builder) {
        this.type = Objects.requireNonNull(builder.type, "type");
        this.launcherId = builder.launcherId;
        if (builder.channelMask == null) {
            this.channelMask = new byte[0];
        } else {
            this.channelMask = Arrays.copyOf(builder.channelMask, builder.channelMask.length);
        }
    }

    public MessageType getType() {
        return type;
    }

    public int getLauncherId() {
        return launcherId;
    }

    public byte[] getChannelMask() {
        return Arrays.copyOf(channelMask, channelMask.length);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private MessageType type;
        private int launcherId;
        private byte[] channelMask;

        private Builder() {
        }

        public Builder type(MessageType type) {
            this.type = type;
            return this;
        }

        public Builder launcherId(int launcherId) {
            this.launcherId = launcherId;
            return this;
        }

        public Builder channelMask(byte[] channelMask) {
            this.channelMask = channelMask;
            return this;
        }

        public BridgeRequest build() {
            if (type == MessageType.FIRE_REQ) {
                if (channelMask == null || channelMask.length == 0) {
                    throw new IllegalArgumentException("channelMask is required for FIRE_REQ");
                }
            }
            return new BridgeRequest(this);
        }
    }
}


