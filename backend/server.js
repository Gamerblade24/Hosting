const http = require("node:http");
const fs = require("node:fs/promises");
const path = require("node:path");
const crypto = require("node:crypto");

const PORT = Number(process.env.PORT || 3000);
const API_KEY = process.env.ASTRYON_API_KEY || "";
const ALLOWED_ORIGIN = process.env.ALLOWED_ORIGIN || "";
const DATA_DIR = process.env.DATA_DIR || path.join(__dirname, "data");
const DB_FILE = path.join(DATA_DIR, "servers.json");

function send(res, status, data) {
  res.writeHead(status, { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" });
  res.end(JSON.stringify(data));
}

function authorized(req) {
  const header = req.headers.authorization || "";
  const supplied = header.startsWith("Bearer ") ? header.slice(7) : "";
  if (!API_KEY || supplied.length !== API_KEY.length) return false;
  return crypto.timingSafeEqual(Buffer.from(supplied), Buffer.from(API_KEY));
}

async function readServers() {
  try {
    return JSON.parse(await fs.readFile(DB_FILE, "utf8"));
  } catch (error) {
    if (error.code === "ENOENT") return [];
    throw error;
  }
}

async function saveServers(servers) {
  await fs.mkdir(DATA_DIR, { recursive: true });
  await fs.writeFile(DB_FILE, JSON.stringify(servers, null, 2) + "\n", { mode: 0o600 });
}

async function readBody(req) {
  let raw = "";
  for await (const chunk of req) {
    raw += chunk;
    if (raw.length > 16_384) throw new Error("Request body too large");
  }
  return raw ? JSON.parse(raw) : {};
}

const server = http.createServer(async (req, res) => {
  const origin = req.headers.origin;
  if (ALLOWED_ORIGIN && origin === ALLOWED_ORIGIN) {
    res.setHeader("access-control-allow-origin", ALLOWED_ORIGIN);
    res.setHeader("vary", "Origin");
  }
  res.setHeader("access-control-allow-methods", "GET, POST, OPTIONS");
  res.setHeader("access-control-allow-headers", "Content-Type, Authorization");
  if (req.method === "OPTIONS") return res.writeHead(204).end();

  const url = new URL(req.url, "http://localhost");
  try {
    if (req.method === "GET" && url.pathname === "/api/health") {
      return send(res, 200, { ok: true, service: "ASTRYON HOSTING API", mode: "control-plane-scaffold", minecraftNodeConnected: false });
    }

    if (!url.pathname.startsWith("/api/")) return send(res, 404, { error: "Not found" });
    if (!authorized(req)) return send(res, 401, { error: "Unauthorized. Configure ASTRYON_API_KEY on the backend." });

    if (req.method === "GET" && url.pathname === "/api/servers") {
      return send(res, 200, { servers: await readServers(), note: "Registry metadata only. No Minecraft process is managed yet." });
    }

    if (req.method === "POST" && url.pathname === "/api/servers") {
      const body = await readBody(req);
      const name = typeof body.name === "string" ? body.name.trim() : "";
      const memoryGb = Number(body.memoryGb);
      if (!name || name.length > 32 || !Number.isInteger(memoryGb) || memoryGb < 1 || memoryGb > 64) {
        return send(res, 400, { error: "Provide a name (1–32 characters) and memoryGb (1–64)." });
      }
      const servers = await readServers();
      const entry = { id: crypto.randomUUID(), name, memoryGb, status: "unprovisioned", createdAt: new Date().toISOString() };
      servers.push(entry);
      await saveServers(servers);
      return send(res, 201, { server: entry, note: "Entry saved. A Minecraft node/provisioner is not connected." });
    }

    return send(res, 404, { error: "Route not found" });
  } catch (error) {
    const status = error instanceof SyntaxError ? 400 : error.message === "Request body too large" ? 413 : 500;
    return send(res, status, { error: status === 500 ? "Internal server error" : error.message });
  }
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`ASTRYON API listening on port ${PORT}`);
  if (!API_KEY) console.warn("WARNING: ASTRYON_API_KEY is missing; protected API routes will reject requests.");
});

function shutdown() {
  server.close(() => process.exit(0));
}
process.on("SIGTERM", shutdown);
process.on("SIGINT", shutdown);
