package net.astryon.proxy.api;

/** Mutable routing decision for a newly received Java Edition handshake. */
public final class HandshakeEvent {
    private final String hostname;
    private final int protocolVersion;
    private final int nextState;
    private String targetServer;

    public HandshakeEvent(String hostname, int protocolVersion, int nextState, String targetServer) {
        this.hostname = hostname;
        this.protocolVersion = protocolVersion;
        this.nextState = nextState;
        this.targetServer = targetServer;
    }

    public String hostname() { return hostname; }
    public int protocolVersion() { return protocolVersion; }
    public int nextState() { return nextState; }
    public String targetServer() { return targetServer; }

    public void setTargetServer(String targetServer) {
        if (targetServer == null || !targetServer.matches("[A-Za-z0-9_-]{1,48}")) {
            throw new IllegalArgumentException("Invalid server identifier");
        }
        this.targetServer = targetServer;
    }
}