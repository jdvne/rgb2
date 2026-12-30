#!/usr/bin/env python3
"""Generate the block textures of the Nether and End turtle nests (Cheloniculture) from vanilla ones (stdlib only).

Crushed end stone is vanilla gravel's grain in end stone's colors, and its suspicious stages are suspicious gravel's in the same colors.
Suspicious soul sand is vanilla soul sand with the marks that brushing leaves on suspicious sand.
    python3 tools/gen_nest_textures.py [--sheet out.png]   # the sheet: every texture, enlarged, in rows
"""
import glob, sys, zipfile
from pathlib import Path

from gen_item_textures import ROOT, read_png, write_png

OUT = ROOT / "mods/cheloniculture/src/main/resources/assets/cheloniculture/textures/block"
# dark to light: end stone's own colors, with darker ones added for the gaps between the grains and the hole a brush makes
END = [0x8A8A5E, 0xA8A776, 0xC2C08C, 0xCDC68B, 0xD9DD9F, 0xDEE6A4, 0xEEF6B4, 0xF9FBCD]
BLOTCH = 2.6  # how much stronger the marks are than on sand, to show on something this dark


def lum(c): return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def ramp(v):
    v = min(max(v, 0), 1) * (len(END) - 1)
    i = min(int(v), len(END) - 2)
    a, b = ([c >> s & 255 for s in (16, 8, 0)] for c in END[i:i + 2])
    return tuple(round(p + (q - p) * (v - i)) for p, q in zip(a, b)) + (255,)


def crushed(px):
    """Gravel's shades run from about 75 to 170."""
    return [[ramp((lum(p) - 75) / 95) for p in row] for row in px]


def marked(base, plain, dusted):
    """{@code base} darkened wherever {@code dusted} is darker than {@code plain}, and smoothed there, or its own mottling would hide the marks."""
    mean = [sum(p[i] for row in base for p in row) / 256 for i in range(3)]
    def px(x, y):
        f = lum(dusted[y][x]) / lum(plain[y][x])
        smooth = min(1, max(0, 1 - f) * 5)
        return tuple(min(255, round((c + (m - c) * smooth) * f ** BLOTCH)) for c, m in zip(base[y][x], mean)) + (255,)
    return [[px(x, y) for x in range(16)] for y in range(16)]


def main():
    jar = glob.glob(str(ROOT / ".gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged-*/*/minecraft-merged-*-v2.jar"))
    if not jar: sys.exit("Minecraft jar not found; run ./gradlew :cheloniculture:genSources once first")
    z = zipfile.ZipFile(jar[0])
    van = lambda name: read_png(z.read(f"assets/minecraft/textures/block/{name}.png"))[2]
    sand, soul = van("sand"), van("soul_sand")
    out = {"crushed_end_stone": crushed(van("gravel"))}
    for i in range(4):
        out[f"suspicious_crushed_end_stone_{i}"] = crushed(van(f"suspicious_gravel_{i}"))
        out[f"suspicious_soul_sand_{i}"] = marked(soul, sand, van(f"suspicious_sand_{i}"))
    for name, px in out.items():
        write_png(OUT / f"{name}.png", 16, 16, px)
        print("wrote", f"{name}.png")
    if "--sheet" in sys.argv:
        s, gap = 12, 8
        rows = [[van("end_stone")] + [p for n, p in out.items() if "end_stone" in n], [van("soul_sand"), soul] + [p for n, p in out.items() if "soul" in n]]
        w, h = 6 * (16 * s + gap) + gap, 2 * (16 * s + gap) + gap
        sheet = [[(60, 60, 60, 255)] * w for _ in range(h)]
        for r, row in enumerate(rows):
            for c, px in enumerate(row):
                for y in range(16 * s):
                    for x in range(16 * s): sheet[gap + r * (16 * s + gap) + y][gap + c * (16 * s + gap) + x] = px[y // s][x // s]
        write_png(Path(sys.argv[sys.argv.index("--sheet") + 1]), w, h, sheet)


if __name__ == "__main__":
    main()
