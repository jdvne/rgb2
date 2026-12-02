#!/usr/bin/env python3
"""Generate raw_ruby / ruby / raw_obsidian item textures by recolouring vanilla raw-ore lumps (stdlib only).

Each vanilla pixel keeps its light->dark rank (so the shading/highlights match the vanilla raw ores) and is mapped onto
a new colour ramp. raw_ruby is based on raw_gold's lump, raw_obsidian on raw_iron's.
    python3 tools/gen_item_textures.py [--sheet out.png]   # sheet needs ImageMagick
"""
import glob, struct, subprocess, sys, zipfile, zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "mods/cheloniculture/src/main/resources/assets/cheloniculture/textures/item"
VANILLA = "assets/minecraft/textures/item/{}.png"

# ramps are dark -> light
RAMPS = {
    "raw_ruby": ("raw_gold", [0x4A0A1E, 0x6A0E26, 0x84122E, 0xA01A38, 0xC22848, 0xE03A5A, 0xF0627A, 0xFF8F9C, 0xFFC8D0]),
    # Exactly the obsidian block's five colours (#000001 #06030B #100C1C #271E3D #3B2754) with interpolated mids.
    "raw_obsidian": ("raw_iron", [0x000001, 0x06030B, 0x0B0714, 0x100C1C, 0x1B1530, 0x271E3D, 0x31244A, 0x3B2754]),
}


def lerp_ramp(ramp, n):
    """Pick n evenly spaced colours from a ramp (dark -> light)."""
    if n == 1: return [ramp[len(ramp) // 2]]
    return [ramp[round(i * (len(ramp) - 1) / (n - 1))] for i in range(n)]


def read_png(data):
    pos, idat, plte, trns, hdr = 8, b"", b"", b"", None
    while pos < len(data):
        n, = struct.unpack(">I", data[pos:pos + 4]); tag = data[pos + 4:pos + 8]; body = data[pos + 8:pos + 8 + n]; pos += 12 + n
        if tag == b"IHDR": hdr = struct.unpack(">IIBBBBB", body)
        elif tag == b"PLTE": plte = body
        elif tag == b"tRNS": trns = body
        elif tag == b"IDAT": idat += body
    w, h, depth, ctype = hdr[:4]
    assert (ctype == 3 and depth in (1, 2, 4, 8)) or (ctype == 6 and depth == 8), f"unsupported png {hdr}"
    bpp = 4 if ctype == 6 else 1
    raw, stride = zlib.decompress(idat), (w * depth + 7) // 8 if ctype == 3 else w * 4
    rows, prev = [], bytearray(stride)
    for y in range(h):
        f = raw[y * (stride + 1)]; line = bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for i in range(stride):
            a = line[i - bpp] if i >= bpp else 0; b = prev[i]; c = prev[i - bpp] if i >= bpp else 0
            if f == 1: line[i] = (line[i] + a) & 255
            elif f == 2: line[i] = (line[i] + b) & 255
            elif f == 3: line[i] = (line[i] + ((a + b) >> 1)) & 255
            elif f == 4:
                p = a + b - c; pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                line[i] = (line[i] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        rows.append(line); prev = line
    px = [[None] * w for _ in range(h)]
    if ctype == 3:
        pal = [tuple(plte[i:i + 3]) for i in range(0, len(plte), 3)]; alpha = list(trns) + [255] * (len(pal) - len(trns))
        for y in range(h):
            for x in range(w):
                per = 8 // depth; shift = 8 - depth * (x % per + 1)
                i = (rows[y][x // per] >> shift) & ((1 << depth) - 1); px[y][x] = (*pal[i], alpha[i])
    else:
        for y in range(h):
            for x in range(w): px[y][x] = tuple(rows[y][x * 4:x * 4 + 4])
    return w, h, px


def write_png(path, w, h, px):
    raw = b"".join(b"\x00" + b"".join(bytes(px[y][x]) for x in range(w)) for y in range(h))
    def ch(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)) + ch(b"IDAT", zlib.compress(raw, 9)) + ch(b"IEND", b""))


def oval_ruby():
    """Hand-tuned oval-cut gem: vertical oval, oval table, ring of angled facets (two rings, alternating), light from top-left."""
    import math
    ramp = [0x6A0E26, 0x84122E, 0xA81D3E, 0xC22848, 0xE03A5A, 0xF0566E, 0xFF7A8C, 0xFF9AA4]  # dark -> light
    A, B = 5.2, 7.2                       # semi-axes (x, y) in pixels; centre at (7.5, 7.5)
    light = math.atan2(-1, -1)            # light comes from the top-left

    def rho(x, y): return math.hypot((x - 7.5) / A, (y - 7.5) / B)

    def shade(x, y):
        r = rho(x, y)
        if r > 1.0: return None
        if any(rho(x + dx, y + dy) > 1.0 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):   # girdle outline
            return 0x5E0A24 if (x + y) > 14 else 0x7A1030
        dx, dy = (x - 7.5) / A, (y - 7.5) / B
        if r < 0.40:                                                                             # table
            return 0xFFE0E4 if (dx < -0.12 and dy < -0.12 and r > 0.14) else 0xFF9AA4 if (dx + dy) < -0.1 else 0xF0566E
        sector = int(((math.atan2(dy, dx) + math.pi) / (2 * math.pi)) * 10) % 10                # 10 facets around
        theta = (sector + 0.5) / 10 * 2 * math.pi - math.pi
        bright = (math.cos(theta - light) + 1) / 2
        idx = round(bright * 5) + (1 if r < 0.68 else -1) + (1 if sector % 2 == 0 else 0)         # inner ring brighter, alternate facets
        return ramp[max(0, min(len(ramp) - 1, idx))]
    return [[(*(((c >> 16) & 255, (c >> 8) & 255, c & 255)), 255) if (c := shade(x, y)) is not None else (0, 0, 0, 0) for x in range(16)] for y in range(16)]


def main():
    jar = glob.glob(str(ROOT / ".gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged-*/*/minecraft-merged-*-v2.jar"))
    if not jar: sys.exit("Minecraft jar not found; run ./gradlew :cheloniculture:genSources once first")
    z = zipfile.ZipFile(jar[0])
    for name, (base, ramp) in RAMPS.items():
        w, h, px = read_png(z.read(VANILLA.format(base)))
        lum = lambda c: 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]
        colors = sorted({p[:3] for row in px for p in row if p[3] > 0}, key=lum)
        cmap = dict(zip(colors, lerp_ramp(ramp, len(colors)) if len(colors) <= len(ramp) else [ramp[min(len(ramp) - 1, i * len(ramp) // len(colors))] for i in range(len(colors))]))
        out = [[(0, 0, 0, 0)] * w for _ in range(h)]
        for y in range(h):
            for x in range(w):
                p = px[y][x]
                if p[3] > 0:
                    c = cmap[p[:3]]; out[y][x] = ((c >> 16) & 255, (c >> 8) & 255, c & 255, 255)
        write_png(OUT / f"{name}.png", w, h, out)
        print("wrote", f"{name}.png", f"(from {base}, {len(colors)} shades)")
    write_png(OUT / "ruby.png", 16, 16, oval_ruby())
    print("wrote ruby.png (oval cut)")
    if "--sheet" in sys.argv:
        dest = sys.argv[sys.argv.index("--sheet") + 1]
        files = [str(OUT / "raw_ruby.png"), str(OUT / "ruby.png"), str(OUT / "raw_obsidian.png")]
        subprocess.run(["magick", "-background", "#555", "-filter", "point", *files, "+append", "-resize", "1000%", dest], check=True)


if __name__ == "__main__":
    main()
