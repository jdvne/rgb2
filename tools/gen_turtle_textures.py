#!/usr/bin/env python3
"""Generate the Cheloniculture turtle variant textures (stdlib only).

    python3 tools/gen_turtle_textures.py            # writes assets/cheloniculture/textures/entity/turtle/<type>.png
    python3 tools/gen_turtle_textures.py --sheet out.png   # (needs ImageMagick) contact sheet for eyeballing

The vanilla sea-turtle texture is a 16-colour palette image, so each type is made in two steps:
  1. PALETTE: every vanilla colour is mapped to the type's own ramp (shell/skin greens -> 8 steps, plastron tans -> 5 steps).
  2. DETAILS: type-specific pixel work on the shell and head (sand grains, moss clumps, patina, gem facets, glowing cracks, blotches).
Edit the PALETTES / detail functions below and re-run. The vanilla texture is read from the Minecraft jar Loom downloaded.
"""
import struct, sys, zipfile, zlib, glob, hashlib, subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "mods/cheloniculture/src/main/resources/assets/cheloniculture/textures/entity/turtle"
VANILLA = "assets/minecraft/textures/entity/turtle/big_sea_turtle.png"
W, H = 128, 64

# ---- vanilla palette classes (light -> dark) ---------------------------------------------------------------------
GREENS = [(71, 191, 74), (63, 164, 66), (56, 141, 58), (41, 125, 73), (48, 114, 63), (32, 106, 67), (37, 100, 51), (27, 91, 49)]
TANS = [(202, 208, 145), (194, 183, 128), (168, 154, 115), (148, 139, 99), (130, 136, 84)]
EYE_WHITE, EYE_DARK = (255, 255, 255), (49, 49, 48)

# Regions (x0, y0, x1, y1) of the shell and head in the 128x64 sheet, used to keep details on the right surfaces.
SHELL = [(34, 43, 58, 64), (7, 43, 12, 64), (13, 37, 52, 43), (32, 24, 58, 36)]
HEAD = [(0, 0, 28, 11)]


def hexc(h): return ((h >> 16) & 255, (h >> 8) & 255, h & 255)


# ramps are light -> dark; 8 greens, 5 tans
PALETTES = {
    "sandy": dict(
        green=[0xE8D096, 0xD6BA7E, 0xC4A46A, 0xB28E5C, 0xA07A50, 0x8E6A46, 0x7A583C, 0x644832],
        tan=[0xF6ECC8, 0xECDCB0, 0xD6C496, 0xC4B084, 0xB09C74], eye=0xFFFFFF),
    "mossy": dict(
        green=[0x5C7A3E, 0x4E6A36, 0x425C30, 0x384E2B, 0x304426, 0x293A22, 0x22301E, 0x1A261A],
        tan=[0xB4B97A, 0xA2A66C, 0x8A8C5E, 0x797B52, 0x686A48], eye=0xFFFFFF),
    "sickly": dict(
        green=[0xBEC86E, 0xAEBA62, 0x9EAA58, 0x8E9A50, 0x808C4A, 0x727E44, 0x646F3E, 0x566038],
        tan=[0xD8D2A0, 0xC8C28E, 0xB0AA7C, 0xA09A70, 0x908C66], eye=0xE8E0A0),
    "copper": dict(
        green=[0xF0A06E, 0xE08A5C, 0xCE784E, 0xB86644, 0xA25A3E, 0x8C4E38, 0x764232, 0x60372C],
        tan=[0xE6C294, 0xD8AE80, 0xC09A70, 0xAC8862, 0x987856], eye=0xFFFFFF),
    "ruby": dict(
        green=[0xFF7882, 0xF0566E, 0xE2385A, 0xCC2A4C, 0xB8203F, 0x9E1836, 0x84122E, 0x6A0E26],
        tan=[0xE9A0A0, 0xD88890, 0xBC7482, 0xA66474, 0x8E5668], eye=0xFFE0E6),
    "obsidian": dict(  # shell = the obsidian block's own palette (#3B2754 ... #000001); plastron lifted slightly for readability
        green=[0x3B2754, 0x31244A, 0x271E3D, 0x1B1530, 0x100C1C, 0x0B0714, 0x06030B, 0x000001],
        tan=[0x5A4380, 0x4C3870, 0x3F2E5E, 0x33254E, 0x281C3E], eye=0xE0B0FF),
}


def h01(*parts) -> float:
    """Deterministic hash -> [0,1)."""
    return int(hashlib.md5("|".join(map(str, parts)).encode()).hexdigest()[:8], 16) / 0x100000000


def blob(x, y, seed, cell=4, p=0.3):
    """Cell-grid noise with jitter: True inside organic-looking clumps. Pixel-art friendly (no smoothing)."""
    cx, cy = x // cell, y // cell
    best = 9.0
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            px = (cx + dx) * cell + h01(seed, cx + dx, cy + dy, "x") * cell
            py = (cy + dy) * cell + h01(seed, cx + dx, cy + dy, "y") * cell
            on = h01(seed, cx + dx, cy + dy, "on") < p
            if on:
                d = ((x + 0.5 - px) ** 2 + (y + 0.5 - py) ** 2) ** 0.5
                best = min(best, d / (cell * (0.55 + 0.45 * h01(seed, cx + dx, cy + dy, "r"))))
    return best < 1.0


def inside(x, y, boxes): return any(a <= x < c and b <= y < d for a, b, c, d in boxes)


# ---- PNG I/O ------------------------------------------------------------------------------------------------------
def read_vanilla():
    jar = glob.glob(str(ROOT / ".gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged-*/*/minecraft-merged-*-v2.jar"))
    if not jar:
        sys.exit("Minecraft jar not found; run ./gradlew :cheloniculture:genSources once first")
    data = zipfile.ZipFile(jar[0]).read(VANILLA)
    pos, idat, plte, trns, hdr = 8, b"", b"", b"", None
    while pos < len(data):
        n, = struct.unpack(">I", data[pos:pos + 4]); tag = data[pos + 4:pos + 8]; body = data[pos + 8:pos + 8 + n]; pos += 12 + n
        if tag == b"IHDR": hdr = struct.unpack(">IIBBBBB", body)
        elif tag == b"PLTE": plte = body
        elif tag == b"tRNS": trns = body
        elif tag == b"IDAT": idat += body
    w, h, depth, ctype = hdr[:4]
    assert (w, h, depth, ctype) == (W, H, 4, 3), hdr
    raw = zlib.decompress(idat)
    stride = (w * depth + 7) // 8
    rows, prev = [], bytearray(stride)
    for y in range(h):
        f = raw[y * (stride + 1)]; line = bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for i in range(stride):
            a = line[i - 1] if i >= 1 else 0; b = prev[i]; c = prev[i - 1] if i >= 1 else 0
            if f == 1: line[i] = (line[i] + a) & 255
            elif f == 2: line[i] = (line[i] + b) & 255
            elif f == 3: line[i] = (line[i] + ((a + b) >> 1)) & 255
            elif f == 4:
                p = a + b - c; pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                line[i] = (line[i] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        rows.append(line); prev = line
    pal = [tuple(plte[i:i + 3]) for i in range(0, len(plte), 3)]
    alpha = list(trns) + [255] * (len(pal) - len(trns))
    px = [[None] * w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            idx = (rows[y][x // 2] >> (4 if x % 2 == 0 else 0)) & 15
            px[y][x] = (*pal[idx], alpha[idx])
    return px


def write_png(path, px):
    raw = b"".join(b"\x00" + b"".join(bytes(px[y][x]) for x in range(W)) for y in range(H))
    def ch(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", W, H, 8, 6, 0, 0, 0)) + ch(b"IDAT", zlib.compress(raw, 9)) + ch(b"IEND", b""))


# ---- step 1: palette swap -----------------------------------------------------------------------------------------
def recolor(vanilla, pal):
    cmap = {}
    for i, c in enumerate(GREENS): cmap[c] = ("green", i)
    for i, c in enumerate(TANS): cmap[c] = ("tan", i)
    out = [[(0, 0, 0, 0)] * W for _ in range(H)]
    cls = [[None] * W for _ in range(H)]  # ("green"/"tan", ramp index) per pixel, for the detail pass
    for y in range(H):
        for x in range(W):
            r, g, b, a = vanilla[y][x]
            if a == 0: continue
            key = cmap.get((r, g, b))
            if key:
                kind, i = key
                r2, g2, b2 = hexc(pal[kind][i]); out[y][x] = (r2, g2, b2, 255); cls[y][x] = key
            elif (r, g, b) == EYE_WHITE: r2, g2, b2 = hexc(pal["eye"]); out[y][x] = (r2, g2, b2, 255)
            else: out[y][x] = (r, g, b, a)  # pupils keep their dark colour
    return out, cls


def put(out, x, y, rgb):
    r, g, b = rgb if isinstance(rgb, tuple) else hexc(rgb)
    out[y][x] = (r, g, b, 255)


# ---- step 2: type-specific details --------------------------------------------------------------------------------
def d_sandy(out, cls, pal):
    # sand grains: light and dark specks across the shell scutes; a few pebbles stuck on
    for y in range(H):
        for x in range(W):
            if cls[y][x] and cls[y][x][0] == "green" and inside(x, y, SHELL + HEAD):
                r = h01("sandy", x, y)
                if r < 0.10: put(out, x, y, 0xF2E2B0)
                elif r < 0.17: put(out, x, y, 0x6E5236)


def d_mossy(out, cls, pal):
    # moss clumps: bright lime blobs (with darker undersides) growing over the shell and head
    for y in range(H):
        for x in range(W):
            if cls[y][x] and cls[y][x][0] == "green" and inside(x, y, SHELL + HEAD) and blob(x, y, "moss", cell=5, p=0.30):
                lighter = h01("mossc", x, y) < 0.55
                put(out, x, y, 0x86B03C if lighter else (0x5E8A2E if h01("mossd", x, y) < 0.7 else 0x4A7226))


def d_sickly(out, cls, pal):
    # blotches and pustules: sunken brown patches with pale rims, plus a dull wash over the plastron-side greens
    for y in range(H):
        for x in range(W):
            if cls[y][x] and cls[y][x][0] == "green" and inside(x, y, SHELL + HEAD):
                if blob(x, y, "sick", cell=6, p=0.24):
                    put(out, x, y, 0x786A3C if h01("sk", x, y) < 0.6 else 0x5E5230)
                elif blob(x, y, "sick2", cell=3, p=0.18):
                    put(out, x, y, 0xD6D88C)


def d_copper(out, cls, pal):
    # verdigris: teal patina creeping along the darker scute seams, plus a few bright polished highlights
    for y in range(H):
        for x in range(W):
            if cls[y][x] and cls[y][x][0] == "green" and inside(x, y, SHELL + HEAD):
                i = cls[y][x][1]
                if i >= 3 and blob(x, y, "patina", cell=5, p=0.33):
                    put(out, x, y, 0x3FA58E if h01("pt", x, y) < 0.6 else 0x2E8A78)
                elif i == 0 and h01("cu", x, y) < 0.35:
                    put(out, x, y, 0xFFC9A0)


def d_ruby(out, cls, pal):
    # gemstone facets: the lightest scute centres become bright crystal highlights with white glints
    for y in range(H):
        for x in range(W):
            if cls[y][x] and cls[y][x][0] == "green" and inside(x, y, SHELL + HEAD):
                i = cls[y][x][1]
                r = h01("ruby", x, y)
                if i == 0: put(out, x, y, 0xFFE0E4 if r < 0.30 else 0xFF9AA4)
                elif i == 1 and r < 0.25: put(out, x, y, 0xFF8C98)
                elif i >= 6 and r < 0.18: put(out, x, y, 0x4A0A1E)


def d_obsidian(out, cls, pal):
    # glowing cracks: the darkest seam pixels glow purple/magenta in runs; a few volcanic-glass glints on scutes
    for y in range(H):
        for x in range(W):
            if cls[y][x] and cls[y][x][0] == "green" and inside(x, y, SHELL + HEAD):
                i = cls[y][x][1]
                r = h01("obs", x, y)
                if i >= 6 and blob(x, y, "crack", cell=4, p=0.6):
                    put(out, x, y, 0xA52CF0 if r < 0.5 else 0x7B16C8)  # crying-obsidian purple
                elif i == 0 and r < 0.4: put(out, x, y, 0x5A3F86)


DETAILS = dict(sandy=d_sandy, mossy=d_mossy, sickly=d_sickly, copper=d_copper, ruby=d_ruby, obsidian=d_obsidian)


def main():
    vanilla = read_vanilla()
    for name, pal in PALETTES.items():
        out, cls = recolor(vanilla, pal)
        DETAILS[name](out, cls, pal)
        write_png(OUT / f"{name}.png", out)
        print("wrote", (OUT / f"{name}.png").relative_to(ROOT))
    if "--sheet" in sys.argv:
        dest = sys.argv[sys.argv.index("--sheet") + 1]
        files = [str(OUT / f"{n}.png") for n in PALETTES]
        rows = []
        for i in range(0, len(files), 2):
            rows += ["(", *files[i:i + 2], "+append", ")"]
        subprocess.run(["magick", "-background", "#222", "-filter", "point", *rows, "-append", "-resize", "400%", dest], check=True)


if __name__ == "__main__":
    main()
