#!/usr/bin/env python3
"""Generate every Paratech texture (stdlib only): ingots, cogs, coils, parts, drone plating, machines, tubes.

    python3 tools/gen_paratech_textures.py

Replace any of these by dropping a hand-drawn PNG over it and deleting its entry here.
"""
import math, struct, zlib
from pathlib import Path

TEX = Path(__file__).resolve().parent.parent / "mods/paratech/src/main/resources/assets/paratech/textures"
T = (0, 0, 0, 0)

# base colors
SCRANTONUM, ELECTRONUM, STEEL = 0xB3A27A, 0xFFEE4A, 0x737A86
IRON, COPPER, GOLD, NETHERITE, WHITE = 0xD0D0D0, 0xE0734B, 0xF5C531, 0x575058, 0xEDF1F7
BLURITE, GREEN, CYAN, CASE, DARK = 0x3F6BE0, 0x5CF08A, 0x3FD0F0, 0x5A606C, 0x1B1E26
WOOD, GLASS, REDSTONE, VIOLET = 0x6E5432, 0xBFE3EA, 0xD8231B, 0x9A6BE8


def rgb(h): return ((h >> 16) & 255, (h >> 8) & 255, h & 255)


def shade(h, k, tint=(0, 0, 0)):
    """h darkened (k < 1) or lightened toward white (k > 1), with a small tint added in the shadows."""
    r = [v * k if k <= 1 else v + (255 - v) * (k - 1) for v in rgb(h)]
    if k < 1: r = [v + t * (1 - k) for v, t in zip(r, tint)]
    return tuple(max(0, min(255, round(v))) for v in r) + (255,)


def noise(x, y, s=0): return ((x * 73856093) ^ (y * 19349663) ^ (s * 83492791)) % 100 / 100.0


def save(name, px):
    raw = b"".join(b"\x00" + b"".join(bytes(px(x, y) or T) for x in range(16)) for y in range(16))
    def ch(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    path = TEX / f"{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0)) + ch(b"IDAT", zlib.compress(raw, 9)) + ch(b"IEND", b""))


# ---- shaded solids for items ---------------------------------------------------------------------------------------

def inside(poly, x, y):
    hit = False
    for (x1, y1), (x2, y2) in zip(poly, poly[1:] + poly[:1]):
        if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1: hit = not hit
    return hit


def solid(color, a, right, left, height, tint=(0, 0, 0)):
    """A box seen from above: top corner a, edge vectors to the right and left, and a height. Outlined and lit from the left."""
    b = (a[0] + right[0], a[1] + right[1]); d = (a[0] + left[0], a[1] + left[1]); c = (b[0] + left[0], b[1] + left[1])
    drop = lambda p: (p[0], p[1] + height)
    top, west, east = [a, b, c, d], [d, c, drop(c), drop(d)], [c, b, drop(b), drop(c)]
    def face(x, y):
        x += .5; y += .5
        return 3 if inside(top, x, y) else 2 if inside(west, x, y) else 1 if inside(east, x, y) else 0
    def px(x, y):
        f = face(x, y)
        if not f: return T
        if not all(face(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))): return shade(color, {3: .62, 2: .42, 1: .34}[f], tint)
        if f == 3: return shade(color, 1.45 if face(x, y + 1) != 3 or face(x - 1, y) != 3 else 1.12 if (x + y) % 5 else 1.0, tint)
        return shade(color, .84 if f == 2 else .62, tint) if face(x, y - 1) != 3 else shade(color, 1.2 if f == 2 else .8, tint)
    return px


def ingot(color, tint=(0, 0, 0)): return solid(color, (10.2, 2.5), (4.8, 2.6), (-9.2, 4.2), 4.6, tint)


def nugget(color, tint): return solid(color, (8.5, 5.5), (3.5, 1.8), (-4.5, 2), 3, tint)


def cog(color):
    def r_t(x, y): dx, dy = x - 7.5, y - 7.5; return math.hypot(dx, dy), math.atan2(dy, dx)
    def on(x, y):
        r, t = r_t(x, y)
        return 2.1 < r < (7.7 if math.cos(8 * t) > .1 else 5.7)
    def px(x, y):
        if not on(x, y): return T
        r, t = r_t(x, y)
        lit = math.cos(t + 3 * math.pi / 4)                                     # +1 facing the top left
        if not all(on(x + a, y + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): return shade(color, .5 if (lit > 0) == (r > 3) else .34)
        return shade(color, 1 + .4 * lit if lit > 0 else 1 + .35 * lit) if r > 3.6 else shade(color, .8)
    return px


def coil(color):
    def px(x, y):
        if 6 <= x <= 9 and (y in (1, 2, 13, 14)): return shade(WOOD, 1.1 if x == 6 else .5 if x == 9 or y in (1, 14) else .85)
        if 3 <= x <= 12 and 3 <= y <= 12:
            if x in (3, 12) and (y - 3) % 3 == 2: return T
            row = (y - 3) % 3
            k = {0: 1.35, 1: .95, 2: .42}[row] if y < 12 else .5
            return shade(color, k * (.7 if x >= 11 else .55 if x == 3 else 1) if k <= 1 or x >= 11 or x == 3 else k)
        return T
    return px


def battery(x, y):
    if 6 <= x <= 9 and y == 1: return shade(STEEL, .8)
    if 4 <= x <= 11 and 2 <= y <= 14:
        if x in (4, 11) or y in (2, 14): return shade(STEEL, .42)
        if y <= 4 or y >= 12: return shade(STEEL, 1.3 if x == 5 else .7 if x == 10 else 1)
        if x in (5, 10): return shade(ELECTRONUM, .75 if x == 10 else 1.3)
        return shade(REDSTONE, 1.4) if (x, y) in ((8, 5), (7, 6), (7, 7), (8, 7), (8, 8), (7, 9), (7, 10)) else shade(ELECTRONUM, .95)
    return T


def tube_filter(x, y):
    if not (2 <= x <= 13 and 2 <= y <= 13) or (x in (2, 13) and y in (2, 13)): return T
    if x in (2, 13) or y in (2, 13): return shade(BLURITE, .4)
    if x in (3, 12) or y in (3, 12): return shade(BLURITE, 1.35 if x == 3 or y == 3 else .75)
    return shade(BLURITE, .95) if (x + y) % 3 == 0 or (x - y) % 3 == 0 else (*rgb(GLASS), 110)


def data_tool(x, y):
    if 4 <= x <= 11 and 1 <= y <= 14:
        if x in (4, 11) or y in (1, 14): return shade(STEEL, .4)
        if y <= 7:
            if x in (5, 10) or y in (2, 7): return shade(ELECTRONUM, 1.2 if x == 5 or y == 2 else .7)
            return shade(GREEN, 1.3) if (x, y) in ((6, 5), (7, 4), (8, 5), (9, 4)) else shade(GREEN, .32)
        if y in (9, 11) and x in (6, 9): return shade(SCRANTONUM, 1.3)
        return shade(STEEL, 1.25 if x == 5 else .7 if x == 10 else 1)
    return shade(GREEN, 1) if (x, y) == (13, 1) else shade(STEEL, .6) if x == 13 and 2 <= y <= 4 or (x, y) == (12, 4) else T


def boxed(inner, frame):
    """A 14x14 framed plate with something 16x16 drawn (shrunk to its middle) on it."""
    def px(x, y):
        if not (1 <= x <= 14 and 1 <= y <= 14): return T
        if x in (1, 14) or y in (1, 14): return shade(frame, .38)
        if x in (2, 13) or y in (2, 13): return shade(frame, 1.3 if x == 2 or y == 2 else .65)
        p = inner(round((x - 3) * 15 / 9), round((y - 3) * 15 / 9))
        return p if p[3] else shade(DARK, 1.1)
    return px


# ---- blocks ----------------------------------------------------------------------------------------------------------

def casing(color, s=0, bolt=IRON):
    def px(x, y):
        if x in (0, 15) or y in (0, 15): return shade(color, .4)
        if x in (1, 14) or y in (1, 14): return shade(color, 1.3 if x == 1 or y == 1 else .62)
        if x in (3, 12) and y in (3, 12): return shade(bolt, 1)
        return shade(color, .93 if noise(x, y, s) > .8 else 1)
    return px


def window(base, x0, y0, x1, y1, inner):
    """A recess in {@code base} from (x0, y0) to (x1, y1) inclusive; inner(x, y) draws inside its frame (None = dark)."""
    def px(x, y):
        if not (x0 <= x <= x1 and y0 <= y <= y1): return base(x, y)
        if x == x0 or y == y0: return shade(DARK, .6)
        if x == x1 or y == y1: return shade(CASE, 1.35)
        return inner(x, y) or shade(DARK, 1)
    return px


def plating(x, y):
    """Drone shell: overlapping scrantonum plates with worn edges."""
    row, off = y // 5, 4 if (y // 5) % 2 else 0
    lx, ly = (x + off) % 8, y % 5
    tint = (60, 10, 0)
    if ly == 4 or lx == 7: return shade(SCRANTONUM, .42, tint)
    if ly == 0 or lx == 0: return shade(SCRANTONUM, 1.25)
    n = noise(x, y, 4)
    return shade(0xA8745C, .9) if n > .93 else shade(SCRANTONUM, .8 if n > .72 else .92, tint)


def innards(x, y):
    """Drone component: dark works with scrantonum conduits and dead indicator lights."""
    if x in (0, 15) or y in (0, 15): return shade(SCRANTONUM, .4, (60, 10, 0))
    if x in (4, 11): return shade(SCRANTONUM, 1.15 if x == 4 else .75)
    if y in (4, 11): return shade(COPPER, .95 if y == 4 else .65)
    if (x, y) in ((7, 7), (8, 7), (7, 8), (8, 8)): return shade(0xB04A3A, 1.1 if x + y == 14 else .7)
    if 6 <= x <= 9 and 6 <= y <= 9: return shade(STEEL, .5)
    return shade(CASE, .62 if noise(x, y, 9) > .5 else .5)


def metal_block(x, y):
    if x in (0, 15) or y in (0, 15): return shade(ELECTRONUM, 1.45 if x == 0 or y == 0 else .6)
    return shade(ELECTRONUM, .82 if y % 4 == 3 else 1.25 if (x + y * 3) % 11 == 0 else 1)


def furnace_front(lit):
    def fire(x, y):
        if not lit: return shade(DARK, .8) if y < 11 else shade(0x3A2A22, 1)
        h = 12 - (2 + 3 * noise(x, 0, 7))
        return shade(0xFF7A1E, 1.5 if y >= h + 1.6 else 1) if y >= h else shade(0x7A2410, 1)
    base = window(casing(CASE, 1, COPPER), 3, 7, 12, 13, fire)
    def px(x, y):
        if 4 <= y <= 5 and x in (4, 5, 7, 8, 10, 11): return shade({4: COPPER, 5: COPPER, 7: IRON, 8: IRON, 10: GOLD, 11: GOLD}[x], 1.2 if y == 4 else .75)
        return base(x, y)
    return px


def grid_top(corners, glow):
    """A table top: a 3x3 of sunken cells, and for reconstitution four glowing corner pads."""
    base = casing(CASE, 2)
    def px(x, y):
        if corners and (x in (2, 3, 12, 13)) and (y in (2, 3, 12, 13)): return shade(glow, 1.3 if x in (2, 12) and y in (2, 12) else .8)
        if 4 <= x <= 11 and 4 <= y <= 11:
            if x in (4, 11) or y in (4, 11): return shade(CASE, .5)
            return shade(DARK, 1) if x in (7, 8) or y in (7, 8) else shade(glow if corners else ELECTRONUM, .75)
        return shade(CASE, 1) if x in (3, 12) and y in (3, 12) else base(x, y)
    return px


def machine_front(glow, rec):
    gear = cog(STEEL if not rec else SCRANTONUM)
    def inner(x, y):
        p = gear(round((x - 4) * 15 / 7), round((y - 4) * 15 / 7))
        return p if p[3] else None
    base = window(casing(CASE, 3, ELECTRONUM), 3, 3, 12, 12, inner)
    return lambda x, y: shade(glow, 1.3 if x % 2 else .8) if y == 13 and 5 <= x <= 10 else base(x, y)


def side_plate(color, stripe):
    base = casing(color, 5)
    return lambda x, y: shade(stripe, 1.2 if y == 7 else .7) if y in (7, 8) and 2 <= x <= 13 else base(x, y)


def container(kind):
    def planks(x, y):
        if x in (0, 15) or y in (0, 15): return shade(COPPER, .55 if x == 15 or y == 15 else 1.1)
        if x in (1, 14) or y in (1, 14): return shade(COPPER, .8)
        return shade(WOOD, .6 if y % 4 == 1 else 1.12 if y % 4 == 2 else .95 if noise(x, y // 4, 2) > .4 else .85)
    steel = casing(0xA9AFB8, 6, COPPER)
    if kind == "slot": return window(planks, 4, 4, 11, 11, lambda x, y: shade(0x8B8B8B, .9))
    if kind == "catalog": return window(planks, 2, 2, 13, 13, lambda x, y: shade(DARK, 1) if (x - 3) % 3 == 2 or (y - 3) % 3 == 2 else shade(0x8B8B8B, 1.1 if (x - 3) % 3 == 0 else .85))
    if kind == "barrel": return window(lambda x, y: shade(COPPER, 1.1 if y in (3, 12) else .7) if y in (3, 4, 11, 12) and 1 <= x <= 14 else steel(x, y), 5, 5, 10, 10, lambda x, y: shade(0x8B8B8B, .9))
    if kind == "wood_top": return planks
    return steel


def bank(x, y):
    base = window(casing(STEEL, 7, ELECTRONUM), 3, 2, 12, 13, lambda x, y: None if x in (6, 9) else shade(ELECTRONUM, (1.35 if x in (4, 7, 10) else .8) if y not in (4, 11) else .5))
    return base(x, y)


def wheel(x, y):
    """The perpetual motion generator's face: a water wheel turning in its own water."""
    def inner(x, y):
        r, t = math.hypot(x - 7.5, y - 7.5), math.atan2(y - 7.5, x - 7.5)
        if r < 1.2: return shade(ELECTRONUM, 1.2)
        if r < 5 and (r > 3.7 or abs(math.sin(2 * t + .4)) < .35): return shade(ELECTRONUM, .85 if y > 7 else 1.1)
        return shade(0x3D66E8, 1.25 if noise(x, y, 3) > .75 else .9) if y >= 9 else None
    def stone(x, y): return shade(0x7F7F7F, .55 if x in (0, 15) or y in (0, 15) else 1.15 if noise(x // 2, y // 2, 8) > .7 else .8 if noise(x // 3, y // 2, 1) > .5 else .95)
    return window(stone, 1, 1, 14, 14, inner)(x, y)


def stone_top(x, y):
    if 5 <= x <= 10 and 5 <= y <= 10: return shade(ELECTRONUM, .5 if x in (5, 10) or y in (5, 10) else 1.1)
    return shade(0x7F7F7F, .55 if x in (0, 15) or y in (0, 15) else 1.15 if noise(x // 2, y // 2, 8) > .7 else .8 if noise(x // 3, y // 2, 1) > .5 else .95)


def cage(on):
    def px(x, y):
        if x in (0, 15) or y in (0, 15): return shade(STEEL, .55)
        if x in (1, 14) and y in (1, 14): return shade(ELECTRONUM, 1.2)
        if x in (1, 14) or y in (1, 14) or x in (5, 10) or y in (5, 10): return shade(STEEL, 1.1 if x in (1, 5) or y in (1, 5) else .75)
        if 6 <= x <= 9 and 6 <= y <= 9: return shade(0xFF6A3A if on else SCRANTONUM, 1.4 if on and x in (7, 8) and y in (7, 8) else .9)
        return shade(0x7A2A1E, .9) if on else shade(DARK, .9)
    return px


def tube(kind):
    """The tube's skin: steel ribs over glass. Models take a 6-wide strip from the middle; ends mark what they do."""
    def px(x, y):
        if kind == "glass":
            if x in (5, 10) or y in (5, 10): return shade(STEEL, 1.1 if x == 5 or y == 5 else .7)
            return shade(STEEL, .9) if y % 4 == 0 or x % 4 == 0 else (*rgb(GLASS), 95)
        c = {"end": STEEL, "extract": 0xE8862E, "filter": BLURITE}[kind]
        return shade(c, 1.25 if x in (0, 4) or y in (0, 4) else .6 if x in (11, 15) or y in (11, 15) else 1)
    return px


ITEMS = {
    "scrantonum_ingot": ingot(SCRANTONUM, (70, 5, 0)), "scrantonum_nugget": nugget(SCRANTONUM, (70, 5, 0)),
    "electronum_ingot": ingot(ELECTRONUM), "carbon_steel_ingot": ingot(STEEL),
    "blurite_ingot": solid(BLURITE, (8, 1), (4, 2), (-4, 2), 10), "balance_ingot": solid(WHITE, (8, 1.5), (6, 3), (-6, 3), 7, (20, 30, 60)),
    **{f"{n}_cog": cog(c) for n, c in (("iron", IRON), ("carbon_steel", STEEL), ("scrantonum", SCRANTONUM), ("netherite", NETHERITE), ("balance", WHITE))},
    **{f"{n}_coil": coil(c) for n, c in (("copper", COPPER), ("gold", GOLD), ("electronum", ELECTRONUM))},
    "electronum_battery": battery, "tube_filter": tube_filter, "anomalous_data_tool": data_tool,
    "iron_gearbox": boxed(cog(IRON), 0x8A8A8A), "steel_gearbox": boxed(cog(STEEL), IRON), "basic_machine_core": boxed(coil(COPPER), 0x7F7F7F),
}
BLOCKS = {
    "drone_shell": plating, "drone_component": innards, "electronum_block": metal_block,
    "alloy_furnace_front": furnace_front(False), "alloy_furnace_front_on": furnace_front(True), "alloy_furnace_side": side_plate(CASE, COPPER), "alloy_furnace_top": casing(CASE, 4, COPPER),
    "reconstitution_table_top": grid_top(True, VIOLET), "reconstitution_table_side": side_plate(0xA9AFB8, COPPER),
    "crafting_machine_front": machine_front(CYAN, False), "crafting_machine_top": grid_top(False, CYAN),
    "reconstitution_machine_front": machine_front(VIOLET, True), "reconstitution_machine_top": grid_top(True, VIOLET), "machine_side": side_plate(CASE, ELECTRONUM), "machine_bottom": casing(CASE, 8),
    "slot_container": container("slot"), "catalog_container": container("catalog"), "barrel_container": container("barrel"), "container_top": container("wood_top"), "barrel_container_top": container("steel_top"),
    "electronum_battery_bank": bank, "electronum_battery_bank_top": casing(STEEL, 9, ELECTRONUM),
    "perpetual_motion_generator_1": wheel, "perpetual_motion_generator_1_top": stone_top,
    "spawner_generator": cage(False), "spawner_generator_on": cage(True),
    "item_tube": tube("glass"), "item_tube_end": tube("end"), "item_tube_extract": tube("extract"), "item_tube_filter": tube("filter"),
}

if __name__ == "__main__":
    for n, f in ITEMS.items(): save(f"item/{n}", f)
    for n, f in BLOCKS.items(): save(f"block/{n}", f)
    print(f"{len(ITEMS)} item and {len(BLOCKS)} block textures")
