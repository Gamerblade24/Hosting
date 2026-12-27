package net.astryon.proxy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * ASTRYON PROXY development core.
 *
 * Current milestone: configurable TCP passthrough for Java Edition backends.
 * This is not yet a complete Minecraft-aware proxy and does not implement
 * Bedrock/RakNet, protocol translation, plugin APIs, or Bungee compatibility.
 */
public final class AstryonProxy implements AutoCloseable {
    private final String bindHost;
    private final int bindPort;
    private final String backendHost;
    private final int backendPort;
    private final AtomicBoolean running = new AtomicBoolean();
    private final ExecutorService clients = Executors.newCachedThreadPool();
    private ServerSocket listener;

    private AstryonProxy(Properties config) {
        bindHost = config.getProperty("proxy.bind-host", "0.0.0.0");
        bindPort = integer(config, "proxy.bind-port", 25565);
        backendHost = config.getProperty("backend.host", "127.0.0.1");
        backendPort = integer(config, "backend.port", 25566);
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
            Properties defaults = new Properties();
            defaults.setProperty("proxy.bind-host", "0.0.0.0");
            defaults.setProperty("proxy.bind-port", "25565");
            defaults.setProperty("backend.host", "127.0.0.1");
            defaults.setProperty("backend.port", "25566");
            try (OutputStream out = Files.newOutputStream(path)) {
                defaults.store(out, "ASTRYON PROXY - Java TCP passthrough (development)");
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

    private static int integer(Properties config, String key, int fallback) {
        String value = config.getProperty(key);
        if (value == null) return fallback;
        int parsed = Integer.parseInt(value);
        if (parsed < 1 || parsed > 65535) throw new IllegalArgumentException(key + " must be 1-65535");
        return parsed;
    }

    public void start() throws IOException {
        listener = new ServerSocket(bindPort, 128, java.net.InetAddress.getByName(bindHost));
        running.set(true);
        System.out.printf("[ASTRYON] Listening on %s:%d -> %s:%d%n",
                bindHost, bindPort, backendHost, backendPort);
        System.out.println("[ASTRYON] Java TCP passthrough development milestone; Bedrock is not enabled.");
        while (running.get()) {
            try {
                Socket client = listener.accept();
                clients.execute(() -> handle(client));
            } catch (SocketException closed) {
                if (running.get()) throw closed;
            }
        }
    }

    private void handle(Socket client) {
        try (client; Socket backend = new Socket(backendHost, backendPort)) {
            client.setTcpNoDelay(true);
            backend.setTcpNoDelay(true);
            Thread upstream = Thread.ofVirtual().name("astryon-upstream").start(
                    () -> copy(client, backend));
            copy(backend, client);
            upstream.join();
        } catch (Exception exception) {
            System.err.println("[ASTRYON] Connection ended: " + exception.getMessage());
        }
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
            // A peer closing either direction ends that half of the tunnel.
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
        clients.shutdownNow();
    }
}
