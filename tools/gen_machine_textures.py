#!/usr/bin/env python3
"""Generate the incubator block textures and the Mutation Catalyst / Genetic Stabilizer bottle icons (stdlib only).

    python3 tools/gen_machine_textures.py [--sheet out.png]    # sheet needs ImageMagick
"""
import struct, subprocess, sys, zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "mods/cheloniculture/src/main/resources/assets/cheloniculture/textures"
T = (0, 0, 0, 0)

def c(h): return ((h >> 16) & 255, (h >> 8) & 255, h & 255, 255)

def write_png(path, px, w=16, h=16):
    raw = b"".join(b"\x00" + b"".join(bytes(px(x, y)) for x in range(w)) for y in range(h))
    def ch(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)) + ch(b"IDAT", zlib.compress(raw, 9)) + ch(b"IEND", b""))

def noise(x, y, s=0): return ((x * 73856093) ^ (y * 19349663) ^ (s * 83492791)) % 100 / 100.0

# ---- incubator: warm brass/terracotta machine body ----------------------------------------------------------------
def base(x, y):
    if x in (0, 15) or y in (0, 15): return c(0x6E3A22)                       # dark frame
    if x in (1, 14) or y in (1, 14): return c(0xA45B30) if (x + y) % 2 else c(0x934E29)
    if y in (10, 11, 12) and 3 <= x <= 12:                                    # heat vents with an orange glow inside
        return c(0x2A1810) if y != 11 else (c(0xFF8A2E) if (x + int(noise(x, y) * 4)) % 3 else c(0xE5601A))
    if x in (3, 12) and y in (3, 8): return c(0xE0A060)                       # rivets
    return c(0xB9692F) if noise(x, y) < 0.7 else c(0xAA5E2C)

def top(x, y):
    if x in (0, 15) or y in (0, 15): return c(0x6E3A22)
    if x in (1, 14) or y in (1, 14): return c(0xA45B30)
    if 3 <= x <= 12 and 3 <= y <= 12 and (x + y) % 3 == 0: return c(0x3A2218)  # grate
    return c(0xC4743A) if noise(x, y, 2) < 0.75 else c(0xB5672F)

def glass(x, y):
    """Cutout glass dome sides: opaque frame + a few glints, transparent middle so the eggs/turtles show through."""
    if x in (0, 15) or y in (0, 15): return c(0xCFE9EE)
    if x in (1, 14) and y not in (0, 15): return c(0x9ECBD3)
    if (x, y) in ((3, 3), (4, 4), (5, 5), (3, 6), (4, 7), (11, 11), (12, 10)): return c(0xFFFFFF)
    if (x - y) in (-1, 0) and 6 <= x <= 9 and False: return c(0xFFFFFF)
    return T

# ---- bottles ---------------------------------------------------------------------------------------------------------
def bottle(liquid_top, liquid, liquid_dark, spark):
    GLASS, GLASS_IN, CORK, CORK_D = c(0xD6E8EE), c(0xA9C3CA), c(0xC9A06A), c(0x9A7544)
    def f(x, y):
        if y in (1, 2) and x in (7, 8): return CORK if y == 1 else CORK_D
        if y in (3, 4):
            if x in (6, 9): return GLASS
            if x in (7, 8): return GLASS_IN
            return T
        if 5 <= y <= 14:
            lo, hi = (5, 10) if y in (5, 14) else (4, 11)
            if not (lo <= x <= hi): return T
            if x in (lo, hi) or y in (5, 14): return GLASS
            if y >= 8:                                                        # liquid
                if y == 8: return liquid_top
                if (x, y) in ((6, 11), (9, 10), (7, 13), (8, 9)): return spark
                return liquid if x < 9 else liquid_dark
            return GLASS_IN if (x, y) != (5, 6) else c(0xFFFFFF)
        return T
    return f

def main():
    B = TEX / "block"
    write_png(B / "incubator_base.png", base); write_png(B / "incubator_top.png", top); write_png(B / "incubator_glass.png", glass)
    write_png(TEX / "item/mutation_catalyst.png", bottle(c(0xFFC857), c(0xFF8A2E), c(0xD9531A), c(0xFFE9A8)))
    write_png(TEX / "item/genetic_stabilizer.png", bottle(c(0xA8D4FF), c(0x5C93F0), c(0x3A63C2), c(0xE6F3FF)))
    print("wrote incubator block textures + catalyst/stabilizer icons")
    if "--sheet" in sys.argv:
        files = [str(B / f"incubator_{n}.png") for n in ("base", "top", "glass")] + [str(TEX / f"item/{n}.png") for n in ("mutation_catalyst", "genetic_stabilizer")]
        subprocess.run(["magick", "-background", "#555", "-filter", "point", *files, "+append", "-resize", "800%", sys.argv[sys.argv.index("--sheet") + 1]], check=True)

if __name__ == "__main__":
    main()
