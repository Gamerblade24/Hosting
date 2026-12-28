# ASTRYON LOGIN + protocol foundation

Status: protocol framing foundation in progress. No release JAR is claimed by this branch yet.

## Why the core must change first

The current proxy is a TCP handshake router and byte relay. Its native extension API receives only the initial Java handshake and can select a backend. It does not receive player lifecycle events, login packets, play packets, chat commands, or authenticated identity. A login extension cannot securely implement password registration or gate backend access with that API alone.

## Implementation stages

1. **Packet framing** — bounded Minecraft Java packet-frame and VarInt primitives with tests. This is framing only; it is not packet decryption or protocol-version support.
2. **Protocol/session layer** — explicit supported protocol versions, state tracking, compression/encryption boundaries, bounded packet parsing, disconnect handling, and lifecycle events.
3. **Authentication service** — offline account records using a modern password hash (Argon2id where the runtime dependency is available), rate limiting, lockouts, and session expiry. Never request or store Microsoft passwords.
4. **Routing gate** — unauthenticated offline-mode sessions can reach only the configured authentication lobby; all other backend routing is denied until authentication succeeds.
5. **Online authentication** — preserve official Minecraft account verification through an online-mode authentication backend or a separately reviewed session-verification implementation. Never infer premium status from a username.
6. **Build and verification** — separate proxy and login JARs, Java 25 CI, protocol tests, and documented supported versions.

## Security boundaries

- A username in an offline-mode handshake is not proof of account ownership.
- The frame codec does not decrypt Minecraft encryption and cannot inspect encrypted payloads.
- Java and Bedrock use different protocol stacks. Bedrock login is not included in the Java MVP.
- Do not expose an unauthenticated route to survival, PvP, or other protected backends.
- Do not deploy this experimental branch on a public production network until the protocol and authentication tests pass.
