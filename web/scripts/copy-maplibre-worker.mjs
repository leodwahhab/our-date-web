// MapLibre GL loads its web worker from a separate ES module that it finds relative to its own
// file, which bundling breaks. Copy the worker into public/ so the map can load it from
// /maplibre-gl-worker.mjs (see src/components/map/map-view.tsx). Runs before dev and build.
import { copyFileSync, mkdirSync } from "node:fs";
import { createRequire } from "node:module";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const require = createRequire(import.meta.url);
const pkg = require.resolve("maplibre-gl/package.json");
const source = join(dirname(pkg), "dist", "maplibre-gl-worker.mjs");
const target = join(dirname(fileURLToPath(import.meta.url)), "..", "public", "maplibre-gl-worker.mjs");
mkdirSync(dirname(target), { recursive: true });
copyFileSync(source, target);
