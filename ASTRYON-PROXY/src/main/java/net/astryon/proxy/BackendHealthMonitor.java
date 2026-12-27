package net.astryon.proxy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Periodically checks whether configured backend TCP ports accept connections.
 * This is a reachability check, not a Minecraft application-level health check.
 */
final class BackendHealthMonitor implements AutoCloseable {
    private final Map<String, AstryonProxy.BackendAddress> backends;
    private final ConcurrentHashMap<String, Boolean> health = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "astryon-backend-health");
        thread.setDaemon(true);
        return thread;
    });
    private final int connectTimeoutMillis;
    private final long intervalMillis;

    BackendHealthMonitor(Properties config, int connectTimeoutMillis, long intervalMillis) {
        this.connectTimeoutMillis = connectTimeoutMillis;
        this.intervalMillis = intervalMillis;
        Map<String, AstryonProxy.BackendAddress> configured = new java.util.HashMap<>();
        for (String key : config.stringPropertyNames()) {
            if (key.startsWith("server.") && key.endsWith(".address")) {
                String name = key.substring(7, key.length() - 8);
                configured.put(name, AstryonProxy.parseAddress(config.getProperty(key)));
            }
        }
        backends = Map.copyOf(configured);
    }

    void start() {
        refreshAll();
        scheduler.scheduleAtFixedRate(this::refreshAll, intervalMillis,
                intervalMillis, TimeUnit.MILLISECONDS);
    }

    boolean isHealthy(String serverName) {
        return health.getOrDefault(serverName, false);
    }

    Map<String, Boolean> snapshot() {
        return Map.copyOf(health);
    }

    private void refreshAll() {
        backends.forEach((name, address) -> {
            boolean reachable = probe(address, connectTimeoutMillis);
            Boolean previous = health.put(name, reachable);
            if (previous == null || previous != reachable) {
                System.out.printf("[ASTRYON] Backend %s is %s%n",
                        name, reachable ? "reachable" : "unreachable");
            }
        });
    }

    static boolean probe(AstryonProxy.BackendAddress address, int timeoutMillis) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(address.host(), address.port()), timeoutMillis);
            return true;
        } catch (IOException exception) {
            return false;
        }
    }

    @Override
    public void close() {
        scheduler.shutdownNow();
    }
}