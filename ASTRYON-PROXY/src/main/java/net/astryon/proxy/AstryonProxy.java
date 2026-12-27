package net.astryon.proxy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;
import net.astryon.proxy.api.HandshakeEvent;
import net.astryon.proxy.api.ProxyContext;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Independent ASTRYON Minecraft proxy core.
 * Java Edition: parses the initial handshake and routes by requested hostname.
 * Bedrock Edition: optional session-based UDP forwarding; no RakNet translation.
 */
public final class AstryonProxy implements AutoCloseable {
    private final Properties config;
    private final String bindHost;
    private final int javaPort;
    private final String defaultServer;
    private final String fallbackServer;
    private final AtomicBoolean running = new AtomicBoolean();
    private final ExecutorService clients = Executors.newVirtualThreadPerTaskExecutor();
    private ServerSocket listener;
    private BedrockRelay bedrockRelay;
    private PluginManager pluginManager;
    private ConnectionGuard connectionGuard;
    private BackendHealthMonitor healthMonitor;

    private AstryonProxy(Properties config) {
        this.config = config;
        bindHost = config.getProperty("proxy.bind-host", "0.0.0.0");
        javaPort = integer(config, "proxy.java-port", 25565);
        defaultServer = config.getProperty("routing.default-server", "lobby");
        fallbackServer = config.getProperty("routing.fallback-server", "lobby");
    }

    public static void main(String[] args) {
        Path configPath = args.length == 0 ? Path.of("config.properties") : Path.of(args[0]);
        try {
            Properties config = loadConfig(configPath);
            AstryonProxy proxy = new AstryonProxy(config);
            Runtime.getRuntime().addShutdownHook(new Thread(proxy::close, "astryon-shutdown"));
            proxy.start();
        } catch (Exception exception) {
            System.err.println("[ASTRYON] Startup failed: " + exception.getMessage());
            System.exit(1);
        }
    }

    private static Properties loadConfig(Path path) throws IOException {
        if (Files.notExists(path)) {
            Properties defaults = defaultConfig();
            try (OutputStream out = Files.newOutputStream(path)) {
                defaults.store(out, "ASTRYON PROXY - Java routing and optional Bedrock UDP forwarding");
            }
            System.out.println("[ASTRYON] Created " + path.toAbsolutePath());
            return defaults;
        }
        Properties config = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            config.load(in);
        }
        return config;
    }

    private static Properties defaultConfig() {
        Properties p = new Properties();
        p.setProperty("proxy.bind-host", "0.0.0.0");
        p.setProperty("proxy.java-port", "25565");
        p.setProperty("routing.default-server", "lobby");
        p.setProperty("routing.fallback-server", "lobby");
        p.setProperty("route.play.astryon.net", "lobby");
        p.setProperty("route.pvp.astryon.net", "pvp");
        p.setProperty("route.survival.astryon.net", "survival");
        p.setProperty("server.lobby.address", "127.0.0.1:25566");
        p.setProperty("server.pvp.address", "127.0.0.1:25567");
        p.setProperty("server.survival.address", "127.0.0.1:25568");
        p.setProperty("bedrock.enabled", "false");
        p.setProperty("bedrock.bind-port", "19132");
        p.setProperty("bedrock.backend.host", "127.0.0.1");
        p.setProperty("bedrock.backend.port", "19133");
        return p;
    }

    static int integer(Properties config, String key, int fallback) {
        String value = config.getProperty(key);
        if (value == null) return fallback;
        int parsed = Integer.parseInt(value);
        if (parsed < 1 || parsed > 65535) throw new IllegalArgumentException(key + " must be 1-65535");
        return parsed;
    }

    static String routeFor(Properties config, String hostname) {
        int forwardingData = hostname.indexOf(0);
        String normalized = (forwardingData >= 0 ? hostname.substring(0, forwardingData) : hostname)
                .toLowerCase(Locale.ROOT);
        return config.getProperty("route." + normalized,
                config.getProperty("routing.default-server", "lobby"));
    }

    static BackendAddress parseAddress(String address) {
        String host;
        String portText;
        if (address.startsWith("[")) {
            int end = address.indexOf(']');
            if (end < 0 || end + 1 >= address.length() || address.charAt(end + 1) != ':') {
                throw new IllegalArgumentException("Invalid backend address: " + address);
            }
            host = address.substring(1, end);
            portText = address.substring(end + 2);
        } else {
            int separator = address.lastIndexOf(':');
            if (separator <= 0) throw new IllegalArgumentException("Backend address must be host:port: " + address);
            host = address.substring(0, separator);
            portText = address.substring(separator + 1);
        }
        int port = Integer.parseInt(portText);
        if (host.isBlank() || port < 1 || port > 65535) {
            throw new IllegalArgumentException("Invalid backend address: " + address);
        }
        return new BackendAddress(host, port);
    }

    record BackendAddress(String host, int port) { }

    static void validateConfig(Properties config) {
        Set<String> servers = new HashSet<>();
        for (String key : config.stringPropertyNames()) {
            if (key.startsWith("server.") && key.endsWith(".address")) {
                String name = key.substring(7, key.length() - 8);
                if (!name.matches("[A-Za-z0-9_-]{1,48}")) {
                    throw new IllegalArgumentException("Invalid backend name: " + name);
                }
                parseAddress(config.getProperty(key));
                servers.add(name);
            }
        }
        if (servers.isEmpty()) throw new IllegalArgumentException("At least one server.*.address is required");
        String defaultName = config.getProperty("routing.default-server", "lobby");
        String fallbackName = config.getProperty("routing.fallback-server", "lobby");
        if (!servers.contains(defaultName)) {
            throw new IllegalArgumentException("Default server is not configured: " + defaultName);
        }
        if (!servers.contains(fallbackName)) {
            throw new IllegalArgumentException("Fallback server is not configured: " + fallbackName);
        }
        for (String key : config.stringPropertyNames()) {
            if (key.startsWith("route.")) {
                String host = key.substring(6);
                String target = config.getProperty(key);
                if (host.isBlank() || !servers.contains(target)) {
                    throw new IllegalArgumentException("Route " + key + " points to unknown server: " + target);
                }
            }
        }
        integer(config, "proxy.java-port", 25565);
        integer(config, "healthcheck.interval-seconds", 5);
        integer(config, "healthcheck.connect-timeout-ms", 1500);
    }

    public void start() throws IOException {
        validateConfig(config);
        listener = new ServerSocket(javaPort, 256, InetAddress.getByName(bindHost));
        running.set(true);
        Set<String> servers = configuredServers();
        pluginManager = new PluginManager(Path.of(config.getProperty("plugins.directory", "plugins")),
                new ProxyContext(servers, System.out::println));
        pluginManager.load();
        if (Boolean.parseBoolean(config.getProperty("healthcheck.enabled", "true"))) {
            healthMonitor = new BackendHealthMonitor(config,
                    integer(config, "healthcheck.connect-timeout-ms", 1500),
                    integer(config, "healthcheck.interval-seconds", 5) * 1000L);
            healthMonitor.start();
        }
        connectionGuard = new ConnectionGuard(
                integer(config, "security.max-concurrent-connections", 1000),
                integer(config, "security.connections-per-ip", 12),
                integer(config, "security.window-seconds", 10),
                integer(config, "security.max-tracked-addresses", 10000));
        System.out.printf("[ASTRYON] Java Edition listening on %s:%d%n", bindHost, javaPort);

        if (Boolean.parseBoolean(config.getProperty("bedrock.enabled", "false"))) {
            String bedrockHost = config.getProperty("bedrock.backend.host", "127.0.0.1");
            int bedrockPort = integer(config, "bedrock.backend.port", 19133);
            int bedrockBindPort = integer(config, "bedrock.bind-port", 19132);
            bedrockRelay = new BedrockRelay(bindHost, bedrockBindPort, bedrockHost, bedrockPort);
            Thread.ofVirtual().name("astryon-bedrock-listener").start(() -> {
                try { bedrockRelay.start(); }
                catch (IOException exception) {
                    if (running.get()) System.err.println("[ASTRYON] Bedrock listener failed: " + exception.getMessage());
                }
            });
        }

        while (running.get()) {
            try {
                Socket client = listener.accept();
                if (!connectionGuard.tryAcquire(client.getInetAddress())) {
                    client.close();
                    continue;
                }
                clients.execute(() -> {
                    try { handle(client); }
                    finally { connectionGuard.release(); }
                });
            } catch (SocketException closed) {
                if (running.get()) throw closed;
            }
        }
    }

    private void handle(Socket client) {
        try (client) {
            client.setTcpNoDelay(true);
            client.setSoTimeout(10_000);
            MinecraftHandshake handshake = MinecraftHandshake.read(client.getInputStream());
            client.setSoTimeout(0);

            String targetName = routeFor(config, handshake.hostname());
            HandshakeEvent event = new HandshakeEvent(handshake.hostname(),
                    handshake.protocolVersion(), handshake.nextState(), targetName);
            if (pluginManager != null) pluginManager.onHandshake(event);
            targetName = event.targetServer();
            if (!configuredServers().contains(targetName)) {
                throw new IllegalArgumentException("Extension selected unknown backend: " + targetName);
            }
            if (healthMonitor != null && !healthMonitor.isHealthy(targetName)) {
                System.out.printf("[ASTRYON] %s is unhealthy; selecting fallback %s%n",
                        targetName, fallbackServer);
                targetName = fallbackServer;
            }
            BackendAddress target = backend(targetName);
            Socket connectedBackend;
            try {
                connectedBackend = connect(target);
            } catch (IOException primaryFailure) {
                if (targetName.equals(fallbackServer)) throw primaryFailure;
                System.err.printf("[ASTRYON] %s unavailable; trying fallback %s%n", targetName, fallbackServer);
                connectedBackend = connect(backend(fallbackServer));
            }

            try (Socket backend = connectedBackend) {
                backend.setTcpNoDelay(true);
                OutputStream backendOut = backend.getOutputStream();
                backendOut.write(handshake.encodedPacket());
                backendOut.flush();
                System.out.printf("[ASTRYON] %s -> %s (%s)%n",
                        client.getRemoteSocketAddress(), targetName, handshake.hostname());
                relay(client, backend);
            }
        } catch (Exception exception) {
            System.err.println("[ASTRYON] Java connection ended: " + exception.getMessage());
        }
    }

    private Set<String> configuredServers() {
        Set<String> servers = new HashSet<>();
        for (String key : config.stringPropertyNames()) {
            if (key.startsWith("server.") && key.endsWith(".address")) {
                servers.add(key.substring(7, key.length() - 8));
            }
        }
        return Set.copyOf(servers);
    }

    private BackendAddress backend(String serverName) {
        String value = config.getProperty("server." + serverName + ".address");
        if (value == null) throw new IllegalArgumentException("No address configured for server: " + serverName);
        return parseAddress(value);
    }

    private static Socket connect(BackendAddress address) throws IOException {
        Socket socket = new Socket();
        socket.connect(new java.net.InetSocketAddress(address.host(), address.port()), 5_000);
        return socket;
    }

    private static void relay(Socket client, Socket backend) throws InterruptedException {
        Thread upstream = Thread.ofVirtual().name("astryon-client-to-backend").start(
                () -> copy(client, backend));
        copy(backend, client);
        try { client.shutdownInput(); } catch (IOException ignored) { }
        upstream.join();
    }

    private static void copy(Socket from, Socket to) {
        try {
            InputStream in = from.getInputStream();
            OutputStream out = to.getOutputStream();
            byte[] buffer = new byte[16 * 1024];
            int count;
            while ((count = in.read(buffer)) != -1) {
                out.write(buffer, 0, count);
                out.flush();
            }
        } catch (IOException ignored) {
            // The opposite direction or peer closure ends this stream.
        } finally {
            try { to.shutdownOutput(); } catch (IOException ignored) { }
        }
    }

    @Override
    public void close() {
        running.set(false);
        if (listener != null) {
            try { listener.close(); } catch (IOException ignored) { }
        }
        if (bedrockRelay != null) bedrockRelay.close();
        if (pluginManager != null) pluginManager.close();
        if (healthMonitor != null) healthMonitor.close();
        clients.shutdownNow();
    }
}