# PufferPanel deployment checklist

## Before deployment
- Use a separate persistent Linux VPS or dedicated server that you are authorized to administer.
- Confirm the host has enough memory, storage, CPU, and network capacity for the planned servers.
- Keep the PufferPanel host and Minecraft server data on persistent storage.
- Do not expose the panel publicly until HTTPS, strong unique admin credentials, and firewall rules are configured.

## Deploy
1. Review the official PufferPanel Docker instructions: https://docs.pufferpanel.com/en/3.x/installing.html
2. Copy this repository's `docker-compose.yml` to the persistent host.
3. Review the port list and only publish ports that your network plan actually uses.
4. Start the compose project on that host.
5. Create the first PufferPanel administrator using the command shown in the official documentation for the installed image version.
6. Configure HTTPS and firewall rules before remote administration.
7. Import the official Minecraft templates from inside PufferPanel, then create each server using the intended Java/Bedrock software and version.

## Planned ASTRYON MC memory budget
These are requested allocations, not proof that the host has this capacity:
- Velocity proxy: 4 GB
- Lobby: 8 GB
- PvP: 12 GB
- Survival: 16 GB
- Total planned allocation: 40 GB

Do not deploy all four until the host has adequate RAM beyond the allocations for the operating system and PufferPanel.

## Port plan (initial proposal)
- Java proxy public port: TCP 25565
- Lobby backend: TCP 25566
- PvP backend: TCP 25567
- Survival backend: TCP 25568
- Bedrock public port, if enabled: UDP 19132

This is a proposal only. Confirm the software and proxy forwarding configuration before opening ports. A single public address does not automatically make multiple backend servers reachable; the proxy must be configured correctly.

## Codespaces limitation
Use Codespaces to edit these files, validate YAML, and prepare configuration. Do not rely on it for 24/7 service. PufferPanel's supported installation guidance calls for a VPS or dedicated server with administrative access: https://docs.pufferpanel.com/en/3.x/installing.html
