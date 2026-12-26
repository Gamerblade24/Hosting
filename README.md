# ASTRYON HOSTING — PufferPanel

This repository contains the PufferPanel deployment blueprint for ASTRYON MC.

## Important
GitHub Codespaces is for editing and testing these files only. Do not use a Codespace as a public or permanent Minecraft host. Codespaces are temporary development environments, and PufferPanel's documented installation target is a VPS or dedicated server with administrative access. See the official requirements: https://docs.pufferpanel.com/en/3.x/installing.html

## Repository layout
- `.devcontainer/devcontainer.json` — opens this project in Codespaces for editing.
- `docker-compose.yml` — deployment blueprint for a separate, persistent Linux host.
- `docs/DEPLOYMENT.md` — safe deployment checklist.

## Prepare in Codespaces
1. Open this repository.
2. Select **Code → Codespaces → Create codespace on main**.
3. Edit and review the deployment files. Do not start a public hosting service from Codespaces.
4. When a permitted persistent Linux host is available, follow `docs/DEPLOYMENT.md`.

## PufferPanel
PufferPanel is the control panel; it does not supply server compute, public IP addresses, or network port forwarding. Server processes and their data run on the separate host.

Official docs:
- Installation: https://docs.pufferpanel.com/en/3.x/installing.html
- Docker installation: https://docs.pufferpanel.com/en/3.x/docker.html
- Server templates: https://docs.pufferpanel.com/en/3.x/

Never commit passwords, API keys, Discord tokens, or other secrets.
