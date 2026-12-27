package net.astryon.proxy.api;

/** Entry point for a native ASTRYON PROXY extension. */
public interface AstryonPlugin {
    String name();

    default void onEnable(ProxyContext context) { }

    default void onHandshake(HandshakeEvent event) { }

    default void onDisable() { }
}