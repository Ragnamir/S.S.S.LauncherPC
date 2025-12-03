package com.shcherbstuff.fwcontrolapp.serial;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public final class SerialFrameCodec {

    private static final byte HEADER_0 = (byte) 0xAA;
    private static final byte HEADER_1 = (byte) 0x55;

    private SerialFrameCodec() {
    }

    public static byte[] encode(SerialFrame frame) {
        byte[] payload = frame.payload();
        int length = payload != null ? payload.length : 0;
        ByteArrayOutputStream output = new ByteArrayOutputStream(2 + 1 + 2 + length + 2);
        output.write(HEADER_0);
        output.write(HEADER_1);
        output.write(frame.type().getCode());
        output.write(length & 0xFF);
        output.write((length >> 8) & 0xFF);
        if (length > 0) {
            output.writeBytes(payload);
        }
        int crc = 0xFFFF;
        crc = Crc16.update(crc, frame.type().getCode());
        crc = Crc16.update(crc, (byte) (length & 0xFF));
        crc = Crc16.update(crc, (byte) ((length >> 8) & 0xFF));
        if (payload != null) {
            for (byte b : payload) {
                crc = Crc16.update(crc, b);
            }
        }
        output.write(crc & 0xFF);
        output.write((crc >> 8) & 0xFF);
        return output.toByteArray();
    }

    public static List<SerialFrame> decode(ByteBuffer buffer) {
        List<SerialFrame> frames = new ArrayList<>();
        buffer.flip();
        while (buffer.remaining() >= 7) {
            buffer.mark();
            byte b0 = buffer.get();
            if (b0 != HEADER_0) {
                continue;
            }
            byte b1 = buffer.get();
            if (b1 != HEADER_1) {
                continue;
            }
            byte typeByte = buffer.get();
            byte lenLow = buffer.get();
            byte lenHigh = buffer.get();
            int length = Byte.toUnsignedInt(lenLow) | (Byte.toUnsignedInt(lenHigh) << 8);
            if (buffer.remaining() < length + 2) {
                buffer.reset();
                break;
            }
            byte[] payload = new byte[length];
            buffer.get(payload);
            byte crcLow = buffer.get();
            byte crcHigh = buffer.get();
            int expectedCrc = Byte.toUnsignedInt(crcLow) | (Byte.toUnsignedInt(crcHigh) << 8);

            int computedCrc = 0xFFFF;
            computedCrc = Crc16.update(computedCrc, typeByte);
            computedCrc = Crc16.update(computedCrc, lenLow);
            computedCrc = Crc16.update(computedCrc, lenHigh);
            for (byte payloadByte : payload) {
                computedCrc = Crc16.update(computedCrc, payloadByte);
            }

            if (computedCrc == expectedCrc) {
                frames.add(new SerialFrame(MessageType.fromCode(typeByte), payload));
            }
        }
        buffer.compact();
        return frames;
    }
}







