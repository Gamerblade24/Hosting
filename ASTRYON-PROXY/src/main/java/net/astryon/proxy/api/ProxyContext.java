package net.astryon.proxy.api;

import java.util.Set;
import java.util.function.Consumer;

/** Read-only proxy information exposed to native extensions. */
public final class ProxyContext {
    private final Set<String> servers;
    private final Consumer<String> logger;

    public ProxyContext(Set<String> servers, Consumer<String> logger) {
        this.servers = Set.copyOf(servers);
        this.logger = logger;
    }

    public Set<String> availableServers() {
        return servers;
    }

    public void log(String message) {
        logger.accept("[plugin] " + message);
    }
}