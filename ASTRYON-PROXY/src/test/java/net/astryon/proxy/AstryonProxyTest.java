package net.astryon.proxy;

import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.Properties;
import static org.junit.jupiter.api.Assertions.*;

class AstryonProxyTest {
    @Test
    void usesDefaultPortWhenUnset() {
        assertEquals(25565, AstryonProxy.integer(new Properties(), "proxy.java-port", 25565));
    }

    @Test
    void parsesConfiguredPort() {
        Properties config = new Properties();
        config.setProperty("proxy.java-port", "25570");
        assertEquals(25570, AstryonProxy.integer(config, "proxy.java-port", 25565));
    }

    @Test
    void rejectsOutOfRangePort() {
        Properties config = new Properties();
        config.setProperty("proxy.java-port", "70000");
        assertThrows(IllegalArgumentException.class,
                () -> AstryonProxy.integer(config, "proxy.java-port", 25565));
    }

    @Test
    void routesByHostnameAndFallsBackToDefault() {
        Properties config = new Properties();
        config.setProperty("route.pvp.astryon.net", "pvp");
        config.setProperty("routing.default-server", "lobby");
        assertEquals("pvp", AstryonProxy.routeFor(config, "pvp.astryon.net"));
        assertEquals("lobby", AstryonProxy.routeFor(config, "unknown.astryon.net"));
    }

    @Test
    void parsesIpv4AndIpv6BackendAddresses() {
        assertEquals(new AstryonProxy.BackendAddress("127.0.0.1", 25566),
                AstryonProxy.parseAddress("127.0.0.1:25566"));
        assertEquals(new AstryonProxy.BackendAddress("::1", 25567),
                AstryonProxy.parseAddress("[::1]:25567"));
    }

    @Test
    void parsesAndPreservesMinecraftHandshake() throws Exception {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        writeVarInt(body, 0);
        writeVarInt(body, 765);
        byte[] host = "pvp.astryon.net".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        writeVarInt(body, host.length);
        body.write(host);
        new DataOutputStream(body).writeShort(25565);
        writeVarInt(body, 2);
        ByteArrayOutputStream packet = new ByteArrayOutputStream();
        writeVarInt(packet, body.size());
        packet.write(body.toByteArray());

        byte[] encoded = packet.toByteArray();
        MinecraftHandshake parsed = MinecraftHandshake.read(new ByteArrayInputStream(encoded));
        assertEquals(765, parsed.protocolVersion());
        assertEquals("pvp.astryon.net", parsed.hostname());
        assertEquals(25565, parsed.port());
        assertEquals(2, parsed.nextState());
        assertArrayEquals(encoded, parsed.encodedPacket());
    }


    @Test
    void connectionGuardLimitsConnectionsPerAddress() throws Exception {
        ConnectionGuard guard = new ConnectionGuard(5, 2, 10, 100);
        java.net.InetAddress address = java.net.InetAddress.getLoopbackAddress();
        assertTrue(guard.tryAcquire(address));
        assertTrue(guard.tryAcquire(address));
        assertFalse(guard.tryAcquire(address));
        guard.release();
        guard.release();
    }


    @Test
    void backendHealthProbeDetectsListeningTcpPort() throws Exception {
        try (java.net.ServerSocket server = new java.net.ServerSocket(0)) {
            AstryonProxy.BackendAddress address =
                    new AstryonProxy.BackendAddress("127.0.0.1", server.getLocalPort());
            assertTrue(BackendHealthMonitor.probe(address, 500));
        }
    }

    @Test
    void backendHealthProbeRejectsClosedTcpPort() throws Exception {
        int port;
        try (java.net.ServerSocket server = new java.net.ServerSocket(0)) {
            port = server.getLocalPort();
        }
        assertFalse(BackendHealthMonitor.probe(
                new AstryonProxy.BackendAddress("127.0.0.1", port), 250));
    }


    @Test
    void validatesCompleteBackendRoutingConfiguration() {
        Properties config = new Properties();
        config.setProperty("routing.default-server", "lobby");
        config.setProperty("routing.fallback-server", "lobby");
        config.setProperty("server.lobby.address", "127.0.0.1:25566");
        config.setProperty("server.pvp.address", "127.0.0.1:25567");
        config.setProperty("route.pvp.astryon.net", "pvp");
        assertDoesNotThrow(() -> AstryonProxy.validateConfig(config));
    }

    @Test
    void rejectsRouteToMissingBackendBeforeListening() {
        Properties config = new Properties();
        config.setProperty("routing.default-server", "lobby");
        config.setProperty("routing.fallback-server", "lobby");
        config.setProperty("server.lobby.address", "127.0.0.1:25566");
        config.setProperty("route.pvp.astryon.net", "pvp");
        assertThrows(IllegalArgumentException.class, () -> AstryonProxy.validateConfig(config));
    }

    @Test
    void rejectsMissingFallbackBackendBeforeListening() {
        Properties config = new Properties();
        config.setProperty("routing.default-server", "lobby");
        config.setProperty("routing.fallback-server", "offline");
        config.setProperty("server.lobby.address", "127.0.0.1:25566");
        assertThrows(IllegalArgumentException.class, () -> AstryonProxy.validateConfig(config));
    }

    private static void writeVarInt(ByteArrayOutputStream out, int value) {
        while ((value & 0xFFFFFF80) != 0) {
            out.write((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.write(value);
    }
}