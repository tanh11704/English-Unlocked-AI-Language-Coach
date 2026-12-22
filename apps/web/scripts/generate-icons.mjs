// Sinh icon PWA (PNG) từ màu trong packages/design-tokens/tokens.json. Chỉ dùng Node có sẵn.
// Chạy: node apps/web/scripts/generate-icons.mjs
import { readFileSync, writeFileSync } from "node:fs";
import { deflateSync } from "node:zlib";

const tokens = JSON.parse(readFileSync(new URL("../../../packages/design-tokens/tokens.json", import.meta.url), "utf8"));
const hex = (h) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16));
const background = hex(tokens.light.primary);
const mark = hex(tokens.light["primary-foreground"]);

const CRC_TABLE = Array.from({ length: 256 }, (_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});
function crc32(buf) {
  let c = 0xffffffff;
  for (const b of buf) c = CRC_TABLE[(c ^ b) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}
function chunk(type, data) {
  const out = Buffer.alloc(12 + data.length);
  out.writeUInt32BE(data.length, 0);
  out.write(type, 4, "ascii");
  data.copy(out, 8);
  out.writeUInt32BE(crc32(out.subarray(4, 8 + data.length)), 8 + data.length);
  return out;
}

/** Nền màu primary; biểu tượng micro trắng (thân bo tròn + chân đế) trong vùng an toàn. */
function icon(size, { rounded, scale }) {
  const raw = Buffer.alloc((size * 4 + 1) * size);
  const c = size / 2;
  const s = (size * scale) / 100; // lưới 100 đơn vị; micro cao ~49 đơn vị
  const corner = rounded ? size * 0.22 : 0;
  for (let y = 0; y < size; y++) {
    raw[y * (size * 4 + 1)] = 0;
    for (let x = 0; x < size; x++) {
      const px = x + 0.5;
      const py = y + 0.5;
      // Bo góc nền
      const dx = Math.max(corner - px, px - (size - corner), 0);
      const dy = Math.max(corner - py, py - (size - corner), 0);
      const inside = !rounded || dx * dx + dy * dy <= corner * corner;
      // Thân micro: viên thuốc dọc
      const bodyHalfW = 9 * s;
      const top = c - 22 * s;
      const bottom = c + 4 * s;
      const cy = Math.min(Math.max(py, top + bodyHalfW), bottom - bodyHalfW);
      const inBody = (px - c) ** 2 + (py - cy) ** 2 <= bodyHalfW ** 2;
      // Vòng cung đỡ
      const r = Math.hypot(px - c, py - (c - 2 * s));
      const inArc = py >= c - 2 * s && r >= 15 * s && r <= 19 * s;
      // Chân và đế
      const inStem = Math.abs(px - c) <= 2 * s && py >= c + 17 * s && py <= c + 25 * s;
      const inBase = Math.abs(px - c) <= 10 * s && py >= c + 23 * s && py <= c + 27 * s;
      const color = inBody || inArc || inStem || inBase ? mark : background;
      const o = y * (size * 4 + 1) + 1 + x * 4;
      raw[o] = color[0];
      raw[o + 1] = color[1];
      raw[o + 2] = color[2];
      raw[o + 3] = inside ? 255 : 0;
    }
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(size, 0);
  ihdr.writeUInt32BE(size, 4);
  ihdr[8] = 8; // bit depth
  ihdr[9] = 6; // RGBA
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk("IHDR", ihdr),
    chunk("IDAT", deflateSync(raw, { level: 9 })),
    chunk("IEND", Buffer.alloc(0)),
  ]);
}

const out = (name) => new URL(`../public/icons/${name}`, import.meta.url);
writeFileSync(out("icon-192.png"), icon(192, { rounded: true, scale: 1 }));
writeFileSync(out("icon-512.png"), icon(512, { rounded: true, scale: 1 }));
// Maskable: nền tràn viền, biểu tượng nhỏ hơn để nằm trong vùng an toàn 80%.
writeFileSync(out("icon-maskable-512.png"), icon(512, { rounded: false, scale: 0.8 }));
console.log("Đã sinh icon trong apps/web/public/icons");
