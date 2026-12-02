// Serves a blank MapLibre style for the Playwright smoke test, so the map needs no internet.
import { createServer } from "node:http";

const PORT = Number(process.env.FAKE_TILES_PORT ?? 3159);

const STYLE = {
  version: 8,
  name: "e2e",
  sources: {},
  layers: [{ id: "background", type: "background", paint: { "background-color": "#1c1d21" } }],
};

createServer((req, res) => {
  const url = new URL(req.url ?? "/", `http://127.0.0.1:${PORT}`);
  const send = (status, body) => {
    res.writeHead(status, { "content-type": "application/json", "access-control-allow-origin": "*" });
    res.end(JSON.stringify(body));
  };
  if (url.pathname === "/health") return send(200, { ok: true });
  if (url.pathname === "/style.json") return send(200, STYLE);
  return send(404, { msg: `fake-tiles: no ${req.method} ${url.pathname}` });
}).listen(PORT, "127.0.0.1", () => {
  console.log(`fake-tiles listening on http://127.0.0.1:${PORT}`);
});
