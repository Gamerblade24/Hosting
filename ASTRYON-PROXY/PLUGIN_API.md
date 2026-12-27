# ASTRYON PROXY Native Plugin API (Experimental)

The API is bundled in the proxy JAR under `net.astryon.proxy.api`. It is a small Java ServiceLoader SPI, not a BungeeCord or Velocity API.

## Extension entry point

Implement `AstryonPlugin`:

```java
package example;

import net.astryon.proxy.api.AstryonPlugin;
import net.astryon.proxy.api.HandshakeEvent;
import net.astryon.proxy.api.ProxyContext;

public final class ExampleRoutingPlugin implements AstryonPlugin {
    @Override
    public String name() {
        return "ExampleRoutingPlugin";
    }

    @Override
    public void onEnable(ProxyContext context) {
        context.log("Example plugin enabled. Servers: " + context.availableServers());
    }

    @Override
    public void onHandshake(HandshakeEvent event) {
        if (event.hostname().startsWith("event.astryon.net")) {
            event.setTargetServer("pvp");
        }
    }

    @Override
    public void onDisable() {
        // Release resources here.
    }
}
```

## Service registration

Add this exact file to the plugin JAR:

`META-INF/services/net.astryon.proxy.api.AstryonPlugin`

Its contents should be the implementation's fully qualified class name, for example:

```text
example.ExampleRoutingPlugin
```

Compile against the ASTRYON PROXY JAR with Java 25. Mark that JAR as a compile-only dependency; do not shade or package duplicate `net.astryon.proxy.api` classes into the extension.

Place the finished plugin JAR in the configured `plugins.directory` (default: `plugins`) and restart the proxy.

## Current API scope

- Enable and disable lifecycle callbacks.
- Access to the configured backend-name set and proxy log output.
- A callback for the initial Java Edition handshake.
- Changing the selected backend for that handshake.

The API does not currently expose player sessions, packet events, commands, permissions, economy, TAB/scoreboard, or Bedrock events. It is experimental and may change before a stable release. Only install plugin JARs you trust; extensions run with the same operating-system permissions as the proxy process.
