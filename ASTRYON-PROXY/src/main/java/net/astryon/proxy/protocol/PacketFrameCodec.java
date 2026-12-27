package net.astryon.proxy.protocol;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Objects;

/**
 * Minecraft Java protocol packet framing primitives.
 *
 * <p>This class deliberately handles only the outer packet frame. It does not
 * decrypt encrypted sessions or interpret packet IDs. Callers must not treat
 * framed bytes as authenticated player identity.</p>
 */
public final class PacketFrameCodec {
    public static final int DEFAULT_MAX_PACKET_SIZE = 2 * 1024 * 1024;
    private static final int MAX_VARINT_BYTES = 5;

    private PacketFrameCodec() { }

    /** Reads one length-prefixed packet, or returns {@code null} on clean EOF. */
    public static Frame read(InputStream input, int maxPacketSize) throws IOException {
        Objects.requireNonNull(input, "input");
        if (maxPacketSize < 1) throw new IllegalArgumentException("maxPacketSize must be positive");

        int first = input.read();
        if (first == -1) return null;
        int length = readVarInt(input, first);
        if (length < 0 || length > maxPacketSize) {
            throw new IOException("Packet length outside allowed range: " + length);
        }

        byte[] payload = input.readNBytes(length);
        if (payload.length != length) throw new EOFException("Truncated packet payload");
        return new Frame(payload);
    }

    public static void write(OutputStream output, byte[] payload, int maxPacketSize) throws IOException {
        Objects.requireNonNull(output, "output");
        Objects.requireNonNull(payload, "payload");
        if (payload.length > maxPacketSize) {
            throw new IOException("Packet length outside allowed range: " + payload.length);
        }
        writeVarInt(output, payload.length);
        output.write(payload);
    }

    public static int readVarInt(InputStream input, int firstByte) throws IOException {
        int result = firstByte & 0x7F;
        int position = 7;
        int current = firstByte;
        int count = 1;
        while ((current & 0x80) != 0) {
            if (count++ >= MAX_VARINT_BYTES) throw new IOException("VarInt is too big");
            current = input.read();
            if (current == -1) throw new EOFException("Truncated VarInt");
            result |= (current & 0x7F) << position;
            position += 7;
        }
        return result;
    }

    public static int readVarInt(InputStream input) throws IOException {
        int first = input.read();
        if (first == -1) throw new EOFException("Missing VarInt");
        return readVarInt(input, first);
    }

    public static void writeVarInt(OutputStream output, int value) throws IOException {
        int remaining = value;
        do {
            int part = remaining & 0x7F;
            remaining >>>= 7;
            if (remaining != 0) part |= 0x80;
            output.write(part);
        } while (remaining != 0);
    }

    public record Frame(byte[] payload) {
        public Frame {
            payload = Objects.requireNonNull(payload, "payload").clone();
        }

        @Override
        public byte[] payload() {
            return payload.clone();
        }

        public int packetId() throws IOException {
            try (var input = new java.io.ByteArrayInputStream(payload)) {
                return readVarInt(input);
            }
        }

        public byte[] body() throws IOException {
            try (var input = new java.io.ByteArrayInputStream(payload)) {
                readVarInt(input);
                return input.readAllBytes();
            }
        }
    }
}
