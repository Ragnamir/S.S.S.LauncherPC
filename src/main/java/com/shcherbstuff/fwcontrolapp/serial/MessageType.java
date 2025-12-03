package com.shcherbstuff.fwcontrolapp.serial;

public enum MessageType {
    CONFIG((byte) 0x00),
    TEL_REQ((byte) 0x01),
    FIRE_REQ((byte) 0x02),
    TEL_RESP((byte) 0x81),
    ERROR((byte) 0xFF);

    private final byte code;

    MessageType(byte code) {
        this.code = code;
    }

    public byte getCode() {
        return code;
    }

    public static MessageType fromCode(byte code) {
        for (MessageType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown message type: 0x" + Integer.toHexString(code & 0xFF));
    }
}


