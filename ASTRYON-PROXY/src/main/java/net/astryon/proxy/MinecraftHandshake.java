package net.astryon.proxy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Reads and preserves the first Minecraft Java handshake packet. */
record MinecraftHandshake(byte[] encodedPacket, int protocolVersion, String hostname,
                          int port, int nextState) {
    private static final int MAX_PACKET_LENGTH = 1_048_576;

    static MinecraftHandshake read(InputStream input) throws IOException {
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        int packetLength = readVarInt(input, encoded);
        if (packetLength < 1 || packetLength > MAX_PACKET_LENGTH) {
            throw new IOException("Invalid Minecraft handshake packet length: " + packetLength);
        }
        byte[] body = input.readNBytes(packetLength);
        if (body.length != packetLength) throw new EOFException("Incomplete Minecraft handshake");
        encoded.write(body);

        ByteArrayInputStream data = new ByteArrayInputStream(body);
        int packetId = readVarInt(data);
        if (packetId != 0) throw new IOException("First packet is not a handshake");
        int protocol = readVarInt(data);
        int hostLength = readVarInt(data);
        if (hostLength < 1 || hostLength > 32_767 || hostLength > data.available() - 3) {
            throw new IOException("Invalid handshake hostname length");
        }
        byte[] hostBytes = data.readNBytes(hostLength);
        String hostname = new String(hostBytes, StandardCharsets.UTF_8);
        int port = (data.read() << 8) | data.read();
        if (port < 0) throw new EOFException("Missing handshake port");
        int nextState = readVarInt(data);
        if (nextState != 1 && nextState != 2) {
            throw new IOException("Unsupported handshake next state: " + nextState);
        }
        return new MinecraftHandshake(encoded.toByteArray(), protocol, hostname, port, nextState);
    }

    private static int readVarInt(InputStream input, ByteArrayOutputStream capture) throws IOException {
        int value = 0;
        for (int position = 0; position < 5; position++) {
            int current = input.read();
            if (current == -1) throw new EOFException("Incomplete VarInt");
            capture.write(current);
            value |= (current & 0x7F) << (position * 7);
            if ((current & 0x80) == 0) return value;
        }
        throw new IOException("VarInt is too large");
    }

    private static int readVarInt(InputStream input) throws IOException {
        int value = 0;
        for (int position = 0; position < 5; position++) {
            int current = input.read();
            if (current == -1) throw new EOFException("Incomplete VarInt");
            value |= (current & 0x7F) << (position * 7);
            if ((current & 0x80) == 0) return value;
        }
        throw new IOException("VarInt is too large");
    }
}