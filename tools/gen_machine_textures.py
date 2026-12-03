#!/usr/bin/env python3
"""Generate the incubator block textures (stdlib only). The catalyst/stabilizer are brewed potions and need no textures.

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

# ---- climate tier: gold-trimmed body, faint glass and a white lamp (both tinted in game by the dye) ------------------
GOLD = {0x6E3A22: 0x8A6414, 0xA45B30: 0xE0B43C, 0x934E29: 0xC4962A, 0xE0A060: 0xFFF0A8}

def gilded(fn):
    """The basic texture with its frame and rivets turned to gold."""
    def px(x, y):
        p = fn(x, y)
        swap = GOLD.get((p[0] << 16) | (p[1] << 8) | p[2])
        return c(swap) if swap is not None else p
    return px

def climate_glass(x, y):
    p = glass(x, y)
    if p == T: return (255, 255, 255, 56)
    return (255, 255, 255, 255) if x in (0, 15) or y in (0, 15) else (235, 235, 235, 200)

def climate_pane(x, y):
    """The nursery's glass: no border of its own, so the blocks of the cube read as one sheet."""
    return (255, 255, 255, 200) if (x, y) in ((3, 4), (4, 3), (5, 2), (11, 12), (12, 11)) else (255, 255, 255, 40)

def lamp(x, y): return c(0xFFFFFF) if 1 <= x <= 14 and 1 <= y <= 14 else c(0xD8D8D8)

# ---- climate tier items ----------------------------------------------------------------------------------------------
def picture(rows, palette):
    return lambda x, y: c(palette[rows[y][x]]) if rows[y][x] in palette else T

def test_tube(filled):
    """A test tube leaning right: the same width from its rounded foot to the lip, which has a cork in it."""
    def px(x, y):
        across, along = x + y - 15, x - y                  # distance from the tube's axis, position along it
        if along > 9 or along < -11: return T
        if along >= 7: return c(0x9A6A3A) if abs(across) <= 2 else T          # cork
        if along <= -10: return c(0xCFE9EE) if abs(across) <= 1 else T        # rounded foot
        if abs(across) == 2: return c(0xCFE9EE)                               # glass walls
        if abs(across) > 2: return T
        if not filled or along > 1: return (207, 233, 238, 60)
        if along > -2: return c(0x5DA130)                                     # grass over soil
        return c(0x6E4526) if (x * 3 + y) % 5 == 0 else c(0x8A5A32)
    return px

KIT = ["................", "................", "..kkkkkkkkkkkk..", "..kggggggggggk..", "..kgGGGGGGGGgk..", "..kgGGGppGGGgk..",
       "..kgGGpPPpGGgk..", "..kgGGpPPpGGgk..", "..kgGGGppGGGgk..", "..kgGGGGGGGGgk..", "..kgmmmmmmmmgk..", "..kgmmmmmmmmgk..",
       "..kggggggggggk..", "..kkkkkkkkkkkk..", "................", "................"]

def kit(metal): return picture(KIT, {"k": 0x4A3410, "g": 0xE0B43C, "G": 0xC4962A, "p": 0xB8D8E8, "P": 0xFFFFFF, "m": metal})

def climate_textures():
    B, I = TEX / "block", TEX / "item"
    write_png(B / "climate_incubator_base.png", gilded(base)); write_png(B / "climate_incubator_top.png", gilded(top))
    write_png(B / "climate_glass.png", climate_glass); write_png(B / "climate_lamp.png", lamp)
    write_png(B / "climate_panel.png", lambda x, y: c(0xE0B43C))
    write_png(B / "climate_pane.png", climate_pane)
    write_png(I / "biome_sample.png", test_tube(False))
    write_png(I / "biome_sample_full.png", test_tube(True))
    write_png(I / "incubator_climate_kit.png", kit(0xB9692F))
    write_png(I / "nursery_climate_kit.png", kit(0x4F8B88))

def main():
    B = TEX / "block"
    write_png(B / "incubator_base.png", base); write_png(B / "incubator_top.png", top); write_png(B / "incubator_glass.png", glass)
    climate_textures()
    print("wrote incubator block textures + catalyst/stabilizer icons")
    if "--sheet" in sys.argv:
        files = [str(B / f"incubator_{n}.png") for n in ("base", "top", "glass")]
        subprocess.run(["magick", "-background", "#555", "-filter", "point", *files, "+append", "-resize", "800%", sys.argv[sys.argv.index("--sheet") + 1]], check=True)

if __name__ == "__main__":
    main()
