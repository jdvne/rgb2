#!/usr/bin/env python3
"""Generate raw_ruby / ruby / raw_sapphire / sapphire (Rubies) and raw_obsidian (Cheloniculture) item textures by recoloring vanilla raw-ore lumps (stdlib only).

Each vanilla pixel keeps its light->dark rank (so the shading/highlights match the vanilla raw ores) and is mapped onto
a new color ramp. raw_ruby is based on raw_gold's lump, raw_sapphire on raw_copper's, raw_obsidian on raw_iron's.
    python3 tools/gen_item_textures.py [--sheet out.png]   # sheet needs ImageMagick
"""
import glob, struct, subprocess, sys, zipfile, zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "mods/cheloniculture/src/main/resources/assets/cheloniculture/textures/item"
RUBIES_OUT = ROOT / "mods/rubies/src/main/resources/assets/rubies/textures/item"
DEST = {"raw_ruby": RUBIES_OUT, "ruby": RUBIES_OUT, "raw_sapphire": RUBIES_OUT}
VANILLA = "assets/minecraft/textures/item/{}.png"

# ramps are dark -> light
RAMPS = {
    "raw_ruby": ("raw_gold", [0x4A0A1E, 0x6A0E26, 0x84122E, 0xA01A38, 0xC22848, 0xE03A5A, 0xF0627A, 0xFF8F9C, 0xFFC8D0]),
    # royal blue leaning violet: lapis is greener and duller, diamond is cyan, lithium pale
    "raw_sapphire": ("raw_copper", [0x11104C, 0x1A1A6C, 0x242690, 0x2F34B6, 0x3A42D6, 0x5664F2, 0x8490FF, 0xAEB8FF, 0xE6EAFF]),
    # Exactly the obsidian block's five colors (#000001 #06030B #100C1C #271E3D #3B2754) with interpolated mids.
    "raw_obsidian": ("raw_iron", [0x000001, 0x06030B, 0x0B0714, 0x100C1C, 0x1B1530, 0x271E3D, 0x31244A, 0x3B2754]),
}


def lerp_ramp(ramp, n):
    """Pick n evenly spaced colors from a ramp (dark -> light)."""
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
    assert (ctype == 3 and depth in (1, 2, 4, 8)) or (ctype in (0, 2, 4, 6) and depth == 8), f"unsupported png {hdr}"
    bpp = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ctype]
    raw, stride = zlib.decompress(idat), (w * depth + 7) // 8 if ctype == 3 else w * bpp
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
    else:  # gray, gray+alpha, RGB, RGBA
        for y in range(h):
            for x in range(w):
                v = rows[y][x * bpp:(x + 1) * bpp]
                px[y][x] = {0: lambda: (v[0], v[0], v[0], 255), 2: lambda: (*v, 255), 4: lambda: (v[0], v[0], v[0], v[1]), 6: lambda: tuple(v)}[ctype]()
    return w, h, px


def write_png(path, w, h, px):
    raw = b"".join(b"\x00" + b"".join(bytes(px[y][x]) for x in range(w)) for y in range(h))
    def ch(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)) + ch(b"IDAT", zlib.compress(raw, 9)) + ch(b"IEND", b""))


def cushion_ruby():
    """Hand-built cushion-cut gem: rounded square, flat table, four side facets, four corner facets, light from top-left."""
    def shade(x, y):
        dx, dy = x - 7.5, y - 7.5
        ax, ay = abs(dx), abs(dy)
        if max(ax, ay) > 5.5 or (ax == 5.5 and ay == 5.5): return None          # outside / rounded corners
        if max(ax, ay) == 5.5 or (ax == 4.5 and ay == 5.5) or (ax == 5.5 and ay == 4.5): return 0x5E0A24 if (dx + dy) > 0 else 0x84122E  # girdle
        if ax <= 1.5 and ay <= 1.5:                                              # table
            return 0xFFE0E4 if (dx, dy) == (-1.5, -1.5) else 0xFF9AA4 if dx + dy < -1.5 else 0xF0566E
        if ax >= 3.5 and ay >= 3.5:                                              # corner facets
            return {(-1, -1): 0xFF8F9C, (1, -1): 0xE03A5A, (-1, 1): 0xB0203F, (1, 1): 0x9A1A38}[(1 if dx > 0 else -1, 1 if dy > 0 else -1)]
        if ay >= ax: return 0xFF7A8C if dy < 0 else 0xA81D3E                      # top (lit) / bottom (shadow) facets
        return 0xEE4A66 if dx < 0 else 0xC22848                                   # left (lit) / right facets
    return [[(*(((c >> 16) & 255, (c >> 8) & 255, c & 255)), 255) if (c := shade(x, y)) is not None else (0, 0, 0, 0) for x in range(16)] for y in range(16)]


# an oval cut seen from above, lying on its side (vanilla's diamond stands): a light table in a ring of soft facets
SAPPHIRE = """
................
................
.....OOOOOO.....
...OOHMMMMmOO...
..OHHMMMMMmmmO..
.OHHMhhhhhHmmgO.
OMMMhsshhhHHmmmO
OMMMhshhhHHHmmmO
OMMMhhhhHHHHmmmO
OmMMhhhHHHHMmmgO
.OmmmHHHHHMgggO.
..OmmggggggddO..
...OOggggggOO...
.....OOOOOO.....
................
................
""".split()
SAPPHIRE_COLORS = {"O": 0x11104C, "d": 0x1E1F7E, "g": 0x2A2CA4, "m": 0x3A42D6, "M": 0x5664F2, "H": 0x8E9CFF, "h": 0xAEB8FF, "s": 0xF4F6FF}


def cut_sapphire():
    def color(ch): return (*((SAPPHIRE_COLORS[ch] >> k) & 255 for k in (16, 8, 0)), 255) if ch != "." else (0, 0, 0, 0)
    return [[color(ch) for ch in row] for row in SAPPHIRE]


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
        write_png(DEST.get(name, OUT) / f"{name}.png", w, h, out)
        print("wrote", f"{name}.png", f"(from {base}, {len(colors)} shades)")
    write_png(RUBIES_OUT / "ruby.png", 16, 16, cushion_ruby())
    print("wrote ruby.png (cushion cut)")
    write_png(RUBIES_OUT / "sapphire.png", 16, 16, cut_sapphire())
    print("wrote sapphire.png (oval cut)")
    if "--sheet" in sys.argv:
        dest = sys.argv[sys.argv.index("--sheet") + 1]
        files = [str(RUBIES_OUT / "raw_ruby.png"), str(RUBIES_OUT / "ruby.png"), str(RUBIES_OUT / "raw_sapphire.png"), str(RUBIES_OUT / "sapphire.png"), str(OUT / "raw_obsidian.png")]
        subprocess.run(["magick", "-background", "#555", "-filter", "point", *files, "+append", "-resize", "1000%", dest], check=True)


if __name__ == "__main__":
    main()
