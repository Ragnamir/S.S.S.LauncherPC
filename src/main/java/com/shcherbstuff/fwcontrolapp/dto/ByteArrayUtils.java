package com.shcherbstuff.fwcontrolapp.dto;

import java.util.Base64;
import java.util.List;

public final class ByteArrayUtils {

    private ByteArrayUtils() {
    }

    public static byte[] fromIntList(List<Integer> values, int expectedLength) {
        if (values == null) {
            throw new IllegalArgumentException("Список значений не может быть null");
        }
        if (values.size() != expectedLength) {
            throw new IllegalArgumentException("Ожидается " + expectedLength + " байт, получено " + values.size());
        }
        byte[] bytes = new byte[values.size()];
        for (int i = 0; i < values.size(); i++) {
            int value = values.get(i);
            if (value < 0 || value > 255) {
                throw new IllegalArgumentException("Значение должно быть в диапазоне 0..255");
            }
            bytes[i] = (byte) value;
        }
        return bytes;
    }

    public static byte[] fromIntList(List<Integer> values) {
        if (values == null) {
            return new byte[0];
        }
        return fromIntList(values, values.size());
    }

    public static List<Integer> toIntList(byte[] data) {
        return data == null ? List.of() : dataToList(data);
    }

    private static List<Integer> dataToList(byte[] data) {
        Integer[] boxed = new Integer[data.length];
        for (int i = 0; i < data.length; i++) {
            boxed[i] = Byte.toUnsignedInt(data[i]);
        }
        return List.of(boxed);
    }

    public static String toBase64(byte[] data) {
        return data == null ? "" : Base64.getEncoder().encodeToString(data);
    }

    public static byte[] fromBase64(String data) {
        return data == null || data.isBlank() ? new byte[0] : Base64.getDecoder().decode(data);
    }
}


