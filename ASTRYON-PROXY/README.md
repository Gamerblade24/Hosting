# ASTRYON PROXY

Independent Minecraft network proxy project. It is not based on Velocity, Waterfall, BungeeCord, or FlameCord.

## Implemented development milestone

- Java 25 executable JAR.
- Java Edition handshake parsing with bounded packet/VarInt validation.
- Hostname-based routing to named backend servers.
- Configurable default server and connection-failure fallback.
- Periodic backend TCP reachability checks with automatic fallback when a backend port is unreachable.
- Preserves and forwards the original handshake bytes.
- Optional Bedrock UDP datagram forwarding with per-client sessions and idle expiry.
- Native ASTRYON plugin SPI using Java ServiceLoader, lifecycle hooks, and a mutable handshake routing event.
- Bounded per-IP connection rate limiting and a global concurrent-connection cap.
- IPv4 and bracketed IPv6 backend address parsing.
- Automated tests for handshake parsing, routing, and address validation.

## Important limits

This is still an early proxy implementation, not a production-ready public network release.

- Java protocol translation is not implemented; clients and backend servers must use compatible protocol versions.
- Bedrock support currently forwards UDP datagrams to one configured Bedrock backend. It does not parse or translate RakNet, route Bedrock players to separate game modes, or provide cross-play translation.
- Backend health checks only test whether a TCP port accepts connections; they do not verify Minecraft status or player capacity. The fallback is not a seamless reconnect system.
- The native plugin API currently exposes lifecycle hooks and Java handshake routing only; it is not a BungeeCord plugin API.
- No BungeeCord plugin compatibility, LuckPerms integration, TAB/scoreboard, or advanced anti-bot system is implemented yet.
- Basic connection limits reduce simple bursts but are not DDoS protection.
- A Windows app-image package is built by CI; it includes `ASTRYON-PROXY.exe` plus a bundled Java runtime. It is not a single native executable file.

## Requirements

- Java 25
- Gradle 9.1.0

## Build

From this directory:

```sh
gradle clean test shadowJar
```

The shaded JAR is written to `build/libs/astryon-proxy-0.1.0-SNAPSHOT-all.jar`. The Linux CI workflow uploads this JAR as a GitHub Actions artifact. A separate Windows workflow builds a Java 25 app-image containing `ASTRYON-PROXY.exe` and its runtime; download the `astryon-proxy-windows-exe-launcher` artifact ZIP from the Windows workflow run.

## Run

```sh
java -jar build/libs/astryon-proxy-0.1.0-SNAPSHOT-all.jar
```

On first launch, `config.properties` is generated. Configure each backend and route hostname before connecting. Startup validation rejects routes that point to missing backends and missing default/fallback servers. TCP health checks can route new connections to the fallback when a backend port is unreachable.

## Configuration example

```properties
proxy.bind-host=0.0.0.0
proxy.java-port=25565
routing.default-server=lobby
routing.fallback-server=lobby
route.play.astryon.net=lobby
route.pvp.astryon.net=pvp
route.survival.astryon.net=survival
server.lobby.address=127.0.0.1:25566
server.pvp.address=127.0.0.1:25567
server.survival.address=127.0.0.1:25568
bedrock.enabled=false
bedrock.bind-port=19132
bedrock.backend.host=127.0.0.1
bedrock.backend.port=19133
```

For Bedrock, enable UDP forwarding and set the backend UDP port. The proxy and backend must be reachable over UDP.

## Native plugin API\n\nPlace plugin JARs in the configured `plugins/` directory. Each JAR must include `META-INF/services/net.astryon.proxy.api.AstryonPlugin` naming its implementation class. Plugins can receive enable/disable callbacks and adjust the destination backend during a Java handshake. The API is still experimental and may change.\n\n## Security and deployment

Keep backend ports firewalled from public access so players connect through the proxy. Test on a private network first. Do not expose this development build as a production service without load, protocol, abuse, and security testing.
