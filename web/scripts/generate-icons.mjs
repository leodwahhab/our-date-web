// Renders the PWA and Apple icons from public/brand/icon.svg (the heart-pin glyph alone).
// Run after changing the glyph: `node scripts/generate-icons.mjs` (needs the `sharp` devDependency).
import { mkdir } from "node:fs/promises";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import sharp from "sharp";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const source = join(root, "public/brand/icon.svg");
const BACKGROUND = "#1c1d21";

/** The glyph at `scale` of the canvas, centred on the app background. */
async function render(out, size, scale) {
  const glyph = Math.round(size * scale);
  const art = await sharp(source, { density: 1200 }).resize(glyph, glyph, { fit: "contain", background: "#0000" }).png().toBuffer();
  await mkdir(dirname(out), { recursive: true });
  await sharp({ create: { width: size, height: size, channels: 4, background: BACKGROUND } })
    .composite([{ input: art, gravity: "center" }])
    .png({ compressionLevel: 9 })
    .toFile(out);
  console.log(`wrote ${out}`);
}

await render(join(root, "public/icons/icon-192.png"), 192, 0.78);
await render(join(root, "public/icons/icon-512.png"), 512, 0.78);
// Maskable: launchers crop to a circle or squircle, so keep the glyph inside the 80% safe zone.
await render(join(root, "public/icons/maskable-512.png"), 512, 0.6);
await render(join(root, "src/app/apple-icon.png"), 180, 0.72);
