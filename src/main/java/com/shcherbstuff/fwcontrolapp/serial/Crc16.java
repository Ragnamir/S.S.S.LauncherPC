package com.shcherbstuff.fwcontrolapp.serial;

public final class Crc16 {

    private static final int POLY = 0xA001;

    private Crc16() {
    }

    public static int compute(byte[] data) {
        return compute(data, 0, data.length);
    }

    public static int compute(byte[] data, int offset, int length) {
        int crc = 0xFFFF;
        for (int i = 0; i < length; i++) {
            crc ^= Byte.toUnsignedInt(data[offset + i]);
            for (int j = 0; j < 8; j++) {
                if ((crc & 0x0001) != 0) {
                    crc = (crc >> 1) ^ POLY;
                } else {
                    crc >>= 1;
                }
            }
        }
        return crc & 0xFFFF;
    }

    public static int update(int currentCrc, byte value) {
        int crc = currentCrc ^ Byte.toUnsignedInt(value);
        for (int i = 0; i < 8; i++) {
            if ((crc & 0x0001) != 0) {
                crc = (crc >> 1) ^ POLY;
            } else {
                crc >>= 1;
            }
        }
        return crc & 0xFFFF;
    }
}







