package com.shcherbstuff.fwcontrolapp.serial;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SerialFrameCodecTest {

    @Test
    void encodeDecodeRoundtrip() {
        byte[] payload = new byte[]{1, 2, 3, 4};
        SerialFrame frame = new SerialFrame(MessageType.TEL_REQ, payload);
        byte[] encoded = SerialFrameCodec.encode(frame);

        ByteBuffer buffer = ByteBuffer.allocate(1024);
        buffer.put(encoded);
        List<SerialFrame> decoded = SerialFrameCodec.decode(buffer);

        assertEquals(1, decoded.size());
        SerialFrame decodedFrame = decoded.get(0);
        assertEquals(MessageType.TEL_REQ, decodedFrame.type());
        assertArrayEquals(payload, decodedFrame.payload());
    }
}







