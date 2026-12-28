package net.astryon.proxy.protocol;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class PacketFrameCodecTest {
    @Test
    void roundTripsPacketWithMultiByteLength() throws Exception {
        byte[] payload = new byte[300];
        for (int i = 0; i < payload.length; i++) payload[i] = (byte) i;
        var output = new ByteArrayOutputStream();
        PacketFrameCodec.write(output, payload, 1024);
        var frame = PacketFrameCodec.read(new ByteArrayInputStream(output.toByteArray()), 1024);
        assertNotNull(frame);
        assertArrayEquals(payload, frame.payload());
    }

    @Test
    void returnsNullForCleanEof() throws Exception {
        assertNull(PacketFrameCodec.read(new ByteArrayInputStream(new byte[0]), 128));
    }

    @Test
    void rejectsOversizedPacketBeforeReadingPayload() {
        assertThrows(IOException.class, () ->
                PacketFrameCodec.read(new ByteArrayInputStream(new byte[]{(byte) 0x7F}), 64));
    }

    @Test
    void rejectsTruncatedPayload() {
        assertThrows(EOFException.class, () ->
                PacketFrameCodec.read(new ByteArrayInputStream(new byte[]{3, 1, 2}), 128));
    }

    @Test
    void rejectsOverlongVarInt() {
        assertThrows(IOException.class, () ->
                PacketFrameCodec.readVarInt(new ByteArrayInputStream(
                        new byte[]{(byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80, (byte) 0x80})));
    }

    @Test
    void exposesPacketIdAndBodyWithoutMutabilityLeak() throws Exception {
        var frame = new PacketFrameCodec.Frame(new byte[]{5, 10, 11});
        byte[] returned = frame.payload();
        returned[0] = 0;
        assertEquals(5, frame.packetId());
        assertArrayEquals(new byte[]{10, 11}, frame.body());
    }
}
