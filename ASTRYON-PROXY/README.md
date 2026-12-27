# ASTRYON PROXY

Independent proxy project for the ASTRYON MC network. This project is being built in milestones and is not based on Velocity, Waterfall, BungeeCord, or FlameCord.

## Current implementation

The current development milestone is a configurable Java TCP passthrough:
- Listens on the configured TCP address and port.
- Opens a connection to one configured backend.
- Relays bytes in both directions using virtual threads.
- Creates a default `config.properties` on first launch.

This is a transport smoke-test milestone, **not yet a complete Minecraft proxy**. It does not yet parse Minecraft handshakes, route by hostname/server, support Java protocol translation, implement Bedrock/RakNet, expose a plugin API, or load BungeeCord plugins.

## Requirements

- Java 25 (LTS)
- Gradle 9.1.0

## Build

From this directory:

```sh
gradle clean test shadowJar
```

The shaded development JAR is written to `build/libs/astryon-proxy-0.1.0-SNAPSHOT-all.jar`.

## Run

```sh
java -jar build/libs/astryon-proxy-0.1.0-SNAPSHOT-all.jar
```

Edit the generated `config.properties` to set the backend address. The proxy listens on TCP 25565 and forwards to TCP 25566 by default.

## Roadmap

1. Java handshake parsing, named backend routing, status forwarding, and integration tests.
2. Bedrock UDP/RakNet transport and forwarding.
3. Health checks, lobby fallback, graceful reconnect handling.
4. Native ASTRYON plugin API and permissions integration.
5. Carefully scoped BungeeCord compatibility layer with a published supported-plugin matrix.
6. Security hardening, load testing, and release packaging (JAR plus Windows launcher).

Do not expose this development build to a public production network.
