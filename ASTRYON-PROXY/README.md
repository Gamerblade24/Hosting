# ASTRYON PROXY

Independent proxy software project for the ASTRYON MC network.

## Goals
- Java Edition and Bedrock Edition ingress (separate protocol transports).
- Backend routing for Lobby, PvP, and Survival.
- ASTRYON-native plugin API.
- A separately engineered BungeeCord compatibility layer.
- Configurable listeners, server registry, fallback routing, and security controls.
- Build outputs: executable Java JAR and a Windows launcher.

## Important status
This repository currently contains the **initial build scaffold**, not a production Minecraft proxy. A successful JAR build only verifies the Java project and packaging. It does not mean Minecraft protocol forwarding, Bedrock support, or BungeeCord plugin compatibility are implemented. Those features require staged protocol implementation and integration tests against real Java and Bedrock clients and Paper backends.

## Build
Requires JDK 21 and Gradle (the GitHub Actions workflow uses Gradle).

```bash
gradle clean test shadowJar
java -jar build/libs/astr yon-proxy-0.1.0-SNAPSHOT-all.jar
```

The initial artifact is a development bootstrap only. Do not expose it as a public proxy or connect production players until protocol and security tests pass.

## Planned milestones
1. Core lifecycle, configuration, logging, and test harness.
2. Java Edition protocol transport and backend forwarding.
3. Bedrock UDP/RakNet transport and forwarding.
4. Routing, health checks, fallback, and graceful shutdown.
5. ASTRYON plugin API and permissions integration.
6. BungeeCord compatibility layer, with an explicit supported-plugin matrix.
7. Security hardening, load tests, and release packaging.

## Security
Never commit credentials, private keys, player data, or production server secrets.
