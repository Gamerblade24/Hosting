# ASTRYON HOSTING API

Backend API scaffold. This code is stored in GitHub; it is not running on GitHub Pages or GitHub Actions.

## Current endpoints
- `GET /api/health`: public health check.
- `GET /api/servers`: lists saved server registry entries (Bearer key required).
- `POST /api/servers`: saves a server metadata entry (Bearer key required).

The registry persists JSON metadata under `DATA_DIR`. This does **not** start, stop, install, or control Minecraft servers. A separate Minecraft node agent/provisioner is still required.

## Run on a persistent host
Requires Node.js 20+.

1. Set `ASTRYON_API_KEY` to a long random secret in the host's environment settings.
2. Set `ALLOWED_ORIGIN` to the exact deployed dashboard origin.
3. Set `DATA_DIR` to persistent storage.
4. Run `npm start` from this folder.
5. Put the API behind HTTPS.

Never commit the real API key or put it in browser JavaScript.

## Docker
Build from repository root:

```sh
docker build -t astryon-api ./backend
docker run -d --name astryon-api -p 3000:3000 \
  -e ASTRYON_API_KEY='your-secret' \
  -e ALLOWED_ORIGIN='https://your-user.github.io' \
  -v astryon-data:/app/data astryon-api
```

GitHub Actions runners are temporary and shut down after workflows. They are not a persistent VPS. Use GitHub for source control and automated checks; deploy this API to a persistent machine/container host when available.
