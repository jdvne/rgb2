#!/usr/bin/env python3
"""Generate the Cheloniculture turtle variant textures (stdlib only).

    python3 tools/gen_turtle_textures.py            # writes assets/cheloniculture/textures/entity/turtle/<type>.png
    python3 tools/gen_turtle_textures.py --sheet out.png   # (needs ImageMagick) contact sheet for eyeballing

The vanilla sea-turtle texture is a 16-color palette image, so each type is made in two steps:
  1. PALETTE: every vanilla color is mapped to the type's own ramp (shell/skin greens -> 8 steps, plastron tans -> 5 steps).
  2. DETAILS: type-specific pixel work on the shell and head (speckles, clumps, cracks, plating, sparkles).
Types added by tree v2 (block materials and shell emblems) live in turtle_textures_v2.py.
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


def ramp(light, dark, n):
    a, b = hexc(light), hexc(dark)
    return [sum(round(a[c] + (b[c] - a[c]) * i / (n - 1)) << (16 - 8 * c) for c in range(3)) for i in range(n)]


def pal(light, dark, belly_light, belly_dark, eye=0xFFFFFF):
    return dict(green=ramp(light, dark, 8), tan=ramp(belly_light, belly_dark, 5), eye=eye)


# shell/skin light -> dark, then plastron light -> dark
PALETTES = {
    "red": pal(0xFF6A5C, 0x6E100C, 0xF2C0A8, 0xA8705C),
    "yellow": pal(0xFFE45C, 0x8A6204, 0xFFF4B8, 0xBCA45C),
    "blue": pal(0x5C8CFF, 0x0C1C78, 0xB8CCF2, 0x5C70A8),
    "soft": pal(0xFFD0B4, 0xB46A5C, 0xFFEADC, 0xCCA090),
    "brittle": pal(0xCFE8CC, 0x4E6E5A, 0xE8EEDC, 0x96A088),
    "hard": pal(0xA878D0, 0x2E1648, 0xC8B4DC, 0x74608C),
    "nature": pal(0x6CE060, 0x0E5A28, 0xE0E89C, 0x8E9450),
    "magic": pal(0xE080F0, 0x34106A, 0xF0C8F4, 0x9468A4, eye=0xB0FFF4),
    "industrial": pal(0x9A9EA8, 0x24262C, 0xB4AEA4, 0x625E58, eye=0xFFB030),
    "dirt": pal(0xB9855C, 0x4A301E, 0xCCA47C, 0x7C5C40),
    "moss": pal(0x6E8A30, 0x243410, 0xB4B97A, 0x686A48),
    "gravel": pal(0xA8A29E, 0x4A4644, 0xBEB6B0, 0x746C68),
    "sand": pal(0xEEE4BC, 0x9C8456, 0xF8F0D0, 0xBCA878),
    "stone": pal(0x9A9A9A, 0x4C4C4C, 0xB4B4B4, 0x6E6E6E),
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
def minecraft_jar():
    """Loom's jar: in this checkout, or in the user-wide cache (fresh git worktrees only have the latter)."""
    for base in (ROOT / ".gradle/loom-cache", Path.home() / ".gradle/caches/fabric-loom"):
        found = glob.glob(str(base / "minecraftMaven/net/minecraft/minecraft-merged*/1.21.4-net*/minecraft-merged-*-v2.jar"))
        found = [f for f in found if "intermediary" not in f]
        if found:
            return found[0]
    sys.exit("Minecraft jar not found; run ./gradlew :cheloniculture:genSources once first")


def read_vanilla():
    jar = [minecraft_jar()]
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
            else: out[y][x] = (r, g, b, a)  # pupils keep their dark color
    return out, cls


def put(out, x, y, rgb):
    r, g, b = rgb if isinstance(rgb, tuple) else hexc(rgb)
    out[y][x] = (r, g, b, 255)


# ---- step 2: type-specific details --------------------------------------------------------------------------------
def shell(cls):
    for y in range(H):
        for x in range(W):
            if cls[y][x] and cls[y][x][0] == "green" and inside(x, y, SHELL + HEAD):
                yield x, y, cls[y][x][1]


def speckle(seed, light, dark, p_light=0.10, p_dark=0.08):
    def f(out, cls, pal):
        for x, y, _ in shell(cls):
            r = h01(seed, x, y)
            if r < p_light: put(out, x, y, light)
            elif r < p_light + p_dark: put(out, x, y, dark)
    return f


def clumps(seed, colors, cell, p):
    def f(out, cls, pal):
        for x, y, _ in shell(cls):
            if blob(x, y, seed, cell=cell, p=p):
                put(out, x, y, colors[int(h01(seed, "c", x, y) * len(colors))])
    return f


def d_brittle(out, cls, pal):
    # thin jagged fracture lines
    for x, y, _ in shell(cls):
        if ((x + int(h01("br", y // 2) * 3)) % 9 == 0 and blob(x, y, "br1", cell=6, p=0.55)) or ((y + x // 3) % 11 == 0 and h01("br2", x, y) < 0.6):
            put(out, x, y, 0x24342C)


def d_hard(out, cls, pal):
    # armor plating: straight seams with bright rivets
    for x, y, _ in shell(cls):
        if x % 6 == 0 or y % 6 == 0: put(out, x, y, 0x24103A)
        if x % 6 == 2 and y % 6 == 2: put(out, x, y, 0xE8D8FF)


def d_magic(out, cls, pal):
    # little four-point sparkles
    for x, y, _ in shell(cls):
        cx, cy = x // 6 * 6 + 2, y // 6 * 6 + 2
        if h01("mg", cx, cy) < 0.45 and abs(x - cx) + abs(y - cy) <= 1:
            put(out, x, y, 0xFFFFFF if (x, y) == (cx, cy) else 0x9CF6FF)


def d_industrial(out, cls, pal):
    # steel plates, rivets and hazard striping
    for x, y, i in shell(cls):
        if i >= 5: put(out, x, y, 0xF0A818 if (x + y) // 2 % 2 == 0 else 0x1C1C20)
        elif x % 5 == 1 and y % 5 == 1: put(out, x, y, 0xD8DCE4)


DETAILS = dict(
    red=speckle("red", 0xFF9C90, 0x7A100C, 0.07, 0.05),
    yellow=speckle("yellow", 0xFFF6A8, 0xA87C08, 0.07, 0.05),
    blue=speckle("blue", 0x9CBCFF, 0x0C1C78, 0.07, 0.05),
    soft=clumps("soft", [0xFFE4D4, 0xF8BCA4], 5, 0.30),
    brittle=d_brittle, hard=d_hard,
    nature=clumps("leaf", [0xA4F060, 0x2E9A38, 0xFFF0F0], 4, 0.30),
    magic=d_magic, industrial=d_industrial,
    dirt=speckle("dirt", 0xB98A62, 0x3C2818, 0.14, 0.14),
    moss=clumps("moss", [0x86B03C, 0x5E8A2E, 0x4A7226], 5, 0.40),
    gravel=clumps("gravel", [0xC4BCB8, 0x6E6662, 0x8C7A6C, 0x3E3A38], 3, 0.55),
    sand=speckle("sand", 0xF8F0CC, 0xB8A06C, 0.14, 0.12),
    stone=clumps("stone", [0x8A8A8A, 0x6A6A6A, 0x747474], 5, 0.45))


def main():
    import turtle_textures_v2
    palettes, details = turtle_textures_v2.ramp_tools(globals())
    PALETTES.update(palettes)
    DETAILS.update(details)
    import turtle_textures_v3
    globals()["top_texel"] = turtle_textures_v2.top_texel
    frames = turtle_textures_v3.build(globals(), PALETTES, DETAILS)
    vanilla = read_vanilla()
    for name, pal in PALETTES.items():
        for suffix, detail in [("", DETAILS[name])] + [(f"_f{k}", d) for k, d in enumerate(frames.get(name, []))]:
            out, cls = recolor(vanilla, pal)
            detail(out, cls, pal)
            write_png(OUT / f"{name}{suffix}.png", out)
        print("wrote", (OUT / f"{name}.png").relative_to(ROOT))
    turtle_textures_v3.extras(globals(), OUT.parent.parent.parent)
    if "--sheet" in sys.argv:
        dest = sys.argv[sys.argv.index("--sheet") + 1]
        files = [str(OUT / f"{n}.png") for n in PALETTES]
        rows = []
        for i in range(0, len(files), 8):
            rows += ["(", *files[i:i + 8], "+append", ")"]
        subprocess.run(["magick", "-background", "#222", "-filter", "point", *rows, "-append", "-resize", "200%", dest], check=True)


if __name__ == "__main__":
    main()
