// On Windows, the static export writes route prefetch data in nested folders
// (`privacy/__next.privacy/__PAGE__.txt`), but the client router asks for the flat name
// (`privacy/__next.privacy.__PAGE__.txt`). On Linux (CI, the Pages deploy) the names are already
// flat and this copies nothing. It keeps a local Windows build of out/ servable as-is: without it,
// navigation still works but every prefetch 404s and falls back to a slower load.
import { copyFile, readdir } from "node:fs/promises";
import { join, relative, sep } from "node:path";
import { fileURLToPath } from "node:url";

const OUT = fileURLToPath(new URL("../out/", import.meta.url));

async function* files(dir) {
  for (const entry of await readdir(dir, { withFileTypes: true })) {
    const path = join(dir, entry.name);
    if (entry.isDirectory()) yield* files(path);
    else yield path;
  }
}

async function flatten(dir) {
  let copied = 0;
  for (const entry of await readdir(dir, { withFileTypes: true })) {
    if (!entry.isDirectory()) continue;
    const path = join(dir, entry.name);
    if (entry.name.startsWith("__next.")) {
      for await (const file of files(path)) {
        const flat = `${entry.name}.${relative(path, file).split(sep).join(".")}`;
        await copyFile(file, join(dir, flat));
        copied++;
      }
    } else if (entry.name !== "_next") {
      copied += await flatten(path);
    }
  }
  return copied;
}

console.log(`Flattened ${await flatten(OUT)} prefetch files in out/.`);
