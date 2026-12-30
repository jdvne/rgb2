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
BLURITE_BAR = 0x6C97F2
BLURITE, GREEN, CYAN, CASE, DARK = 0x3F6BE0, 0x5CF08A, 0x3FD0F0, 0x5A606C, 0x1B1E26
WOOD, GLASS, REDSTONE, VIOLET = 0x6E5432, 0xBFE3EA, 0xD8231B, 0x9A6BE8


def rgb(h): return ((h >> 16) & 255, (h >> 8) & 255, h & 255)


def shade(h, k, tint=(0, 0, 0)):
    """h darkened (k < 1) or lightened toward white (k > 1), with a small tint added in the shadows."""
    r = [v * k if k <= 1 else v + (255 - v) * (k - 1) for v in rgb(h)]
    if k < 1: r = [v + t * (1 - k) for v, t in zip(r, tint)]
    return tuple(max(0, min(255, round(v))) for v in r) + (255,)


def noise(x, y, s=0): return ((x * 73856093) ^ (y * 19349663) ^ (s * 83492791)) % 100 / 100.0


def save(name, px, height=16, width=16):
    raw = b"".join(b"\x00" + b"".join(bytes(px(x, y) or T) for x in range(width)) for y in range(height))
    def ch(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    path = TEX / f"{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)) + ch(b"IDAT", zlib.compress(raw, 9)) + ch(b"IEND", b""))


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


# Vanilla-style pixel maps, 0 (darkest outline) to 7 (highlight).
INGOT = """
................
................
..........11....
.......111551...
....1115566551..
.11155666666651.
1766666666666771
1566666666677431
1456666677744331
1445667744433321
134456443332210.
.134454332000...
..13443000......
...1100.........
................
................"""
# The same ingot stood on its end.
UPRIGHT = "\n".join("".join(row) for row in zip(*INGOT.strip("\n").split("\n")))
NUGGET = """
................
................
................
................
.......111......
.....115661.....
....15667651....
...1566776541...
...1556665431...
....14554321....
.....133210.....
......000.......
................
................
................
................"""


def bar(color, shape=INGOT, tint=(0, 0, 0)):
    """An item in vanilla's ingot style: a pixel map in eight tones of one color."""
    rows = shape.strip("\n").split("\n")
    tones = [.28, .42, .52, .64, .8, 1, 1.35, 1.75]
    return lambda x, y: T if rows[y][x] == "." else shade(color, tones[int(rows[y][x])], tint)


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


def sheet(color, tint=(0, 0, 0)):
    """A slanted plate: a bright rolled edge, a stamp in each corner, and a sheen across the middle."""
    def px(x, y):
        if not 3 <= y <= 12: return T
        u = x - (4 - (y - 3) // 3)
        if not 0 <= u <= 11 or (u in (0, 11) and y in (3, 12)): return T
        if u in (0, 11) or y in (3, 12): return shade(color, .36, tint)
        if y == 11: return shade(color, .62, tint)                              # its thickness
        if u in (2, 9) and y in (5, 9): return shade(color, .55, tint)
        if u == 1 or y == 4: return shade(color, 1.55, tint)
        if u == 10 or y == 10: return shade(color, .8, tint)
        return shade(color, 1.4 if u + y in (12, 13) else 1.15 if u + y == 11 else 1, tint)
    return px


GLITCH_FRAMES = 10


def glitch(inner, s):
    """An item seen through a bad signal: every frame a few rows slip sideways, leaving cyan and magenta behind, and bits drop out."""
    def px(x, y):
        frame, y = y // 16, y % 16
        band = y // 2
        n = noise(band * 3 + 1, frame * 5 + s, 17)
        calm = frame % 5 in (1, 2, 3)                                           # mostly a steady picture
        slip = (0 if calm else 1) if .3 < n < .6 else 3 if n > .86 and not calm else -2 if n < .16 and not calm else -1 if n < .1 else 0
        if y in (5 + s % 3, 10 - s % 2): slip += 1 if y % 2 else -1             # two rows never sit right
        at = lambda dx: inner((x - slip - dx), y) if 0 <= x - slip - dx < 16 else T
        p, ghost = at(0), 1 if calm else 2
        if not p[3]:
            left, right = at(-ghost), at(ghost)
            if slip and right[3]: return (*rgb(0xFF3FA4), 255)
            if slip and left[3]: return (*rgb(CYAN), 255)
            return T
        if noise(x // 2 + 5, y + frame * 7, s) > (.97 if calm else .92): return shade(GREEN, 1.2)
        k = .82 if y % 2 and slip else 1
        return tuple(round(v * k) for v in p[:3]) + (255,)
    return px


# The outlines of vanilla's diamond and emerald, first and last pixel of each row from y = 2.
GEM_SPANS = [(6, 9), (5, 10), (4, 11), (3, 12), (3, 12), (2, 13), (2, 13), (2, 13), (2, 13), (3, 12), (3, 12), (4, 11), (5, 10)]
EMERALD_SPANS = [(6, 9), (5, 10), (4, 11), (3, 12), (3, 12), (3, 12), (3, 12), (3, 12), (3, 12), (4, 11), (5, 10), (6, 9)]


def glitch_over(spans, color, s):
    """Only what {@code glitch} adds, to lie over the vanilla item in a second model layer: torn edges, streaks and stray bits."""
    def on(x, y): return 0 <= y - 2 < len(spans) and spans[y - 2][0] <= x <= spans[y - 2][1]
    def px(x, y):
        frame, y = y // 16, y % 16
        n = noise(y // 2 * 3 + 1, frame * 5 + s, 17)
        calm = frame % 5 in (1, 2, 3)
        slip = (0 if calm else 1) if .3 < n < .6 else 3 if n > .86 and not calm else -2 if n < .16 and not calm else -1 if n < .1 else 0
        if y in (5 + s % 3, 10 - s % 2): slip += 1 if y % 2 else -1
        here, moved = on(x, y), on(x - slip, y)
        if slip:
            if moved and not here: return shade(color, 1.2 if y % 2 else .9)    # the row, slipped out of the item
            if here and not moved: return (*rgb(0xFF3FA4 if slip > 0 else CYAN), 255)
            if not here: return (*rgb(CYAN if slip > 0 else 0xFF3FA4), 255) if on(x - slip - (1 if slip > 0 else -1), y) else T
            if not calm and noise(x // 3, y, frame + s) > .6: return shade(color, 1.6 if y % 2 else .6)
        return shade(GREEN, 1.2) if here and noise(x // 2 + 5, y + frame * 7, s) > (.96 if calm else .9) else T
    return px


JEWEL_CUTS = {
    "round": lambda u, v: max(u, v, (u + v) * .72),
    "square": lambda u, v: max(u, v, (u + v) * .6),
    "tall": lambda u, v: max(u * 1.35, v, (u * 1.35 + v) * .7),
    "kite": lambda u, v: (u * 1.1 + v) * .88,
}


def jewel(color, cut, inclusion=None):
    """A cut stone from above: a flat table, a ring of facets each catching the light its own way, and an outline."""
    size = JEWEL_CUTS[cut]
    def px(x, y):
        dx, dy = x - 7.5, y - 7.5
        r = size(abs(dx), abs(dy))
        if r > 6.6: return T
        if r > 5.6: return shade(color, .32)
        facing = math.cos(math.atan2(dy, dx) + 3 * math.pi / 4)                  # +1 toward the top left
        if r > 3.2: return shade(color, 1.1 + .45 * facing if facing > .2 else .92 if facing > -.4 else .58)
        if (x, y) in ((6, 5), (5, 6), (6, 6)): return shade(color, 1.85)
        if inclusion and (x * 5 + y * 3) % 7 == 0: return shade(inclusion, 1)
        return shade(color, 1.25 if x + y < 15 else 1)
    return px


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


RUST = (60, 10, 0)
TILE = 0xB9AE92


def tiles(kind):
    """Drone shell: rows of small heat-resistant tiles, like a spacecraft's belly, each its own shade."""
    def px(x, y):
        row = y // 4
        lx, ly, col = x % 4, y % 4, x // 4
        n = noise(col + 3, row + 5, 11)
        if kind == "ridge" and 5 <= y <= 10:                                    # a riveted leading edge over the tiles
            if y in (5, 10): return shade(SCRANTONUM, .38, RUST)
            return shade(IRON, .9) if x % 8 == 3 and y in (7, 8) else shade(SCRANTONUM, {6: 1.5, 7: 1.25, 8: 1.05, 9: .75}[y], RUST)
        if kind == "vent" and 2 <= x <= 13 and 3 <= y <= 12:
            if x in (2, 13) or y in (3, 12): return shade(SCRANTONUM, .42, RUST)
            return shade(SCRANTONUM, 1.2, RUST) if y % 3 == 1 else shade(DARK, .9 if y % 3 == 2 else .5)
        if lx == 3 or ly == 3: return shade(0x5E5A50 if kind != "scorched" else 0x35302C, .62 if lx == 3 and ly == 3 else .8)
        k = .74 + .42 * n
        if kind == "scorched": k *= .42 + .5 * noise(col, row, 3) * (1 if n > .35 else .3)
        if lx == 0 and ly == 0: k *= 1.12
        if kind == "plain" and (col, row) == (2, 1) and ly == 1: k *= .6       # stenciled tile number
        return shade(TILE, min(k, 1.2), (30, 6, 0))
    return px


def innards(kind):
    """Drone component: dark works with scrantonum conduits; the core has a dead red eye."""
    def px(x, y):
        if kind == "conduit":
            if x % 5 == 0: return shade(DARK, .8)
            c = (SCRANTONUM, COPPER, STEEL)[x // 5 % 3]
            if y % 8 in (3, 4): return shade(IRON, .95 if y % 8 == 3 else .55)
            return shade(c, {1: .8, 2: 1.25, 3: .9, 4: .55}[x % 5])
        if kind == "core":
            r = math.hypot(x - 7.5, y - 7.5)
            if r < 1.6: return shade(0xD8432E, 1.35 if x < 8 and y < 8 else 1)
            if r < 3.4: return shade(0x6A1E18, 1)
            if r < 4.4: return shade(SCRANTONUM, 1.25 if x + y < 15 else .7, RUST)
            if x in (0, 15) or y in (0, 15): return shade(SCRANTONUM, .4, RUST)
            return shade(COPPER, .8) if x in (7, 8) or y in (7, 8) else shade(CASE, .6 if noise(x, y, 5) > .5 else .48)
        if x in (0, 15) or y in (0, 15): return shade(SCRANTONUM, .4, RUST)
        if x in (4, 11): return shade(SCRANTONUM, 1.15 if x == 4 else .75)
        if y in (4, 11): return shade(COPPER, .95 if y == 4 else .65)
        if (x, y) in ((7, 7), (8, 7), (7, 8), (8, 8)): return shade(0xB04A3A, 1.1 if x + y == 14 else .7)
        if 6 <= x <= 9 and 6 <= y <= 9: return shade(STEEL, .5)
        return shade(CASE, .62 if noise(x, y, 9) > .5 else .5)
    return px


def embedded(inner):
    """Something with a ragged edge of deepslate around it."""
    def px(x, y):
        edge = min(x, y, 15 - x, 15 - y)
        depth = 2.2 + 2.2 * noise((x if y in (edge, 15 - edge) else y) // 2, 7 if x + y < 15 else 13, 21)
        if edge > depth: return inner(x, y)
        if edge > depth - 1: return shade(0x2E2E33, 1)                          # its shadow in the rock
        return shade(0x646468, 1.12 if noise(x // 3, y, 2) > .72 else .72 if noise(x // 4, y, 6) > .6 else .9)
    return px


def metal_block(color, tint=(0, 0, 0)):
    """Nine ingots' worth: four courses of plate with a lit edge."""
    def px(x, y):
        if x in (0, 15) or y in (0, 15): return shade(color, 1.45 if x == 0 or y == 0 else .6, tint)
        return shade(color, .82 if y % 4 == 3 else 1.25 if (x + y * 3) % 11 == 0 else 1, tint)
    return px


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


def powered_front(lit):
    """The alloy machine: the furnace's three metals over a crucible, with a coil's glow where the fire was."""
    def crucible(x, y):
        if y == 11 or y == 9: return shade(ELECTRONUM, (1.5 if x % 2 else 1.15) if lit else .5)
        return shade(0xFF9A2E, 1.1) if lit and y == 10 else shade(DARK, .8)
    base = window(casing(CASE, 1, ELECTRONUM), 3, 7, 12, 13, crucible)
    def px(x, y):
        if 4 <= y <= 5 and x in (4, 5, 7, 8, 10, 11): return shade({4: COPPER, 5: COPPER, 7: IRON, 8: IRON, 10: GOLD, 11: GOLD}[x], 1.2 if y == 4 else .75)
        return base(x, y)
    return px


def alloy_top(x, y):
    """Three hoppers for the metals."""
    if 6 <= y <= 9 and (x - 2) % 4 != 3 and 2 <= x <= 12: return shade(DARK, 1) if y in (7, 8) and (x - 2) % 4 == 1 else shade((COPPER, IRON, GOLD)[(x - 2) // 4], 1.1 if y == 6 else .7)
    return casing(CASE, 4, ELECTRONUM)(x, y)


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


def breaker_front(x, y):
    """Spiraling netherite teeth closing on a diamond, in a steel jaw."""
    def inner(x, y):
        r = math.hypot(x - 7.5, y - 7.5)
        if r < 1.5: return shade(0x5DECE0, 1.5 if x + y < 15 else 1)
        t = math.atan2(y - 7.5, x - 7.5)
        if r < 6.3 and math.cos(6 * t + r * .9) > (r - 1.5) / 4.8 * 1.5 - .75: return shade(NETHERITE, 1.5 if math.sin(6 * t + r * .9) < 0 else .85)
        return None
    return window(casing(CASE, 3, GOLD), 1, 1, 14, 14, inner)(x, y)


def press_front(lit):
    """The hyper-compression machine: two netherite jaws and the sheet between them, white hot at work."""
    def inner(x, y):
        if y in (7, 8): return shade(0xFFB347, 1.7 if lit and 5 <= x <= 10 else 1.2) if lit else shade(IRON, .95 if y == 7 else .7) if 4 <= x <= 11 else None
        if y in (6, 9): return shade(NETHERITE, 1.5 if y == 6 else 1.2) if 3 <= x <= 12 else None
        if x in (5, 6, 9, 10): return shade(IRON, 1 if x in (5, 9) else .6)     # pistons
        return shade(CYAN, .45) if (x + y) % 4 == 0 else None
    base = window(casing(CASE, 3, CYAN), 2, 2, 13, 13, inner)
    return base


def press_top(x, y):
    """Cooling fins with water running between them."""
    if 3 <= x <= 12 and 3 <= y <= 12: return shade(STEEL, 1.15 if x % 3 == 0 else .7) if x % 3 != 2 else shade(0x3D66E8, 1.25 if (y + x) % 4 == 0 else .95)
    return casing(CASE, 4, CYAN)(x, y)


def encoder_front(lit):
    """The material encoding machine: an ingot on a green screen, half of it already turned into bits."""
    def inner(x, y):
        if not lit: return shade(GREEN, .3) if 5 <= x <= 10 and 6 <= y <= 9 else shade(GREEN, .14)
        if 4 <= x <= 7 and 6 <= y <= 9: return shade(GREEN, 1.3 if y == 6 else .95)
        if x >= 8 and noise(x, y, 23) > .45: return shade(GREEN if noise(y, x, 4) > .3 else 0xFF3FA4, 1.1)
        return shade(GREEN, .22 if y % 2 else .14)
    base = window(casing(CASE, 3, GREEN), 2, 3, 13, 11, inner)
    return lambda x, y: shade(COPPER if x < 8 else GOLD, 1.2 if x % 2 else .8) if y == 13 and 4 <= x <= 11 else base(x, y)


def encoder_top(x, y):
    """A sunken screen with rows of bits on it, in the same frame as the furnace machine's grille."""
    if 4 <= x <= 11 and 4 <= y <= 11:
        if x in (4, 11) or y in (4, 11): return shade(CASE, .5)
        return shade(DARK, .8) if y % 2 else shade(GREEN, 1 if noise(x, y, 31) > .42 else .3)
    return casing(CASE, 9, GREEN)(x, y)


def experiment(stage):
    """The processing experiment: cogs feeding a well in the middle; a green eye opens there once it holds data."""
    def px(x, y):
        frame, y = y // 16, y % 16
        turn = math.pi / 4 * frame / WHEEL_FRAMES if stage in ("working", "source") else 0
        def inner(x, y):
            dx, dy = x - 7.5, y - 7.5
            r, t = math.hypot(dx, dy), math.atan2(dy, dx)
            pulse = math.sin(2 * math.pi * frame / WHEEL_FRAMES)
            if r < 2.6:
                if stage == "source": return shade(WHITE if r < 1.2 else GREEN, 1.15 + .3 * pulse if r >= 1.2 else 1)
                if stage == "dormant": return shade(GREEN, .45 if r < 1.2 else .3)
                if stage == "working": return shade(0xFF9A2E, .9 + .3 * pulse) if r < 1.2 else shade(DARK, .7)
                return shade(DARK, .7)
            if r < (6.4 if math.cos(8 * (t - turn)) > 0 else 4.9): return shade(SCRANTONUM if r < 3.9 else IRON, 1.2 if dx + dy < 0 else .7, RUST if r < 3.9 else (0, 0, 0))
            return shade(STEEL, .55) if (abs(dx) > 4.8 and abs(dy) > 4.8) else None
        return window(casing(IRON, 16, ELECTRONUM), 1, 1, 14, 14, inner)(x, y)
    return px


LEATHER = 0xC49A66


def guide_book(x, y):
    """Guide to Hide Tanning Vol. 3: a closed book in light brown leather, a stretched hide on its cover and a copper glint among its pages."""
    if not (2 <= x <= 13 and 1 <= y <= 14) or (x, y) in ((2, 1), (13, 14), (13, 1)): return T
    if x in (2, 13) or y in (1, 14): return shade(LEATHER, .34)
    if y in (12, 13):                                                            # the pages, seen from below
        if x <= 3: return shade(LEATHER, .6)
        return shade(COPPER, 1.25) if (x, y) == (9, 12) else shade(LEATHER, .55) if y == 13 else shade(0xF1E6CB, 1 if x % 3 else .85)
    if x <= 4: return shade(LEATHER, .72 if x == 3 else .52)                     # spine
    if y == 2 or x == 12: return shade(LEATHER, 1.35 if y == 2 else .82)
    hide = {4: (6, 7, 10, 11), 5: (7, 8, 9, 10), 6: (7, 8, 9, 10), 7: (7, 8, 9, 10), 8: (7, 8, 9, 10), 9: (6, 7, 10, 11)}
    return shade(LEATHER, .58) if x in hide.get(y, ()) else shade(LEATHER, 1.08)


HANDS = """
.IJ....IJ.
.CD....CD.
IIIJ..IIIJ
IJIJ..IJIJ
J..J..J..J
.G.G..R.R.
GGGgGRRRrR
.GkG..RkR.
GgggGRrrrR
.g.g..r.r."""


def handiwork_front(lit):
    """Two jointed metal hands turning a pair of gears in a window."""
    rows = HANDS.strip("\n").split("\n")
    gear = 1.1 if lit else .65
    tones = {"I": shade(IRON, 1.15), "J": shade(IRON, .68), "C": shade(COPPER, 1.1), "D": shade(COPPER, .7), "k": shade(DARK, .7)}
    def inner(x, y):
        c = rows[y - 3][x - 3]
        if c in "GgRr": return shade(ELECTRONUM if c in "Gg" else COPPER, gear * (1.15 if c in "GR" else .75))
        return tones.get(c) or (shade(ELECTRONUM, .22) if lit else None)
    return window(casing(CASE, 3, COPPER), 2, 2, 13, 13, inner)


def handiwork_top(x, y):
    """A leather writing pad."""
    if 4 <= x <= 11 and 4 <= y <= 11: return shade(LEATHER, .5 if x in (4, 11) or y in (4, 11) else 1.02 if noise(x, y, 4) > .6 else .9)
    return casing(CASE, 8, COPPER)(x, y)


def drug_front(lit):
    """The drug machine: a flask over a burner behind glass, bubbling while it works."""
    def inner(x, y):
        half = {4: 1, 5: 1, 6: 1, 7: 2, 8: 3, 9: 4, 10: 4}.get(y, 0)
        if half and 8 - half <= x <= 7 + half:
            if x in (8 - half, 7 + half): return shade(GLASS, 1 if x < 8 else .6)
            if y >= 8: return shade(0x8CCBEE, (1.25 if noise(x, y, 51) > .7 else .95) if lit else .55)
            return shade(GLASS, .85) if lit and y == 6 else shade(DARK, 1.3)
        if y == 11 and 6 <= x <= 9: return shade(0xFF7A1E, 1.3 if x in (7, 8) else .9) if lit else shade(STEEL, .5)
        return None
    base = window(casing(CASE, 3, CYAN), 2, 2, 13, 12, inner)
    return lambda x, y: shade(GOLD, 1.2 if x % 2 else .8) if y == 14 and 5 <= x <= 10 else base(x, y)


def drug_top(x, y):
    """Three round hatches for what goes in, and a filler neck for the fluid."""
    for cx, cy, color in ((4.5, 4.5, WOOD), (10.5, 4.5, WOOD), (4.5, 10.5, WOOD), (10.5, 10.5, 0x3D66E8)):
        r = math.hypot(x - cx, y - cy)
        if r < 1.5: return shade(color if color != WOOD else DARK, 1.1)
        if r < 2.7: return shade(STEEL, 1.2 if x + y < cx + cy else .7)
    return casing(CASE, 9, CYAN)(x, y)


def smelter_front(lit):
    """A round furnace door with a coil glowing behind its bars."""
    def px(x, y):
        r = math.hypot(x - 7.5, y - 7.5)
        if r < 4.4:
            if x % 3 == 0: return shade(IRON, .55)
            hot = (y + (1 if x > 7 else 0)) % 3 == 0
            return shade(0xFF7A1E, 1.45 if hot else .8) if lit else shade(GOLD, .55) if hot else shade(DARK, .8)
        if r < 5.6: return shade(GOLD, 1.25 if x + y < 15 else .7)
        return casing(CASE, 9, IRON)(x, y)
    return px


def smelter_top(x, y):
    """A grille over the coil."""
    if 4 <= x <= 11 and 4 <= y <= 11: return shade(CASE, .5) if x in (4, 11) or y in (4, 11) else shade(DARK, .8) if y % 2 else shade(GOLD, .8)
    return casing(CASE, 9, IRON)(x, y)


def placer_front(x, y):
    """The breaking machine's jaw, but with a block on its way out between four electronum guides."""
    def inner(x, y):
        dx, dy = abs(x - 7.5), abs(y - 7.5)
        if dx < 3 and dy < 3: return shade(0x8E8E8E, .55 if max(dx, dy) > 2 else 1.15 if noise(x, y, 5) > .55 else .92)
        if abs(dx - dy) < 1 and dx < 6: return shade(ELECTRONUM, 1.25 if x + y < 15 else .8)
        return None
    return window(casing(CASE, 3, REDSTONE), 1, 1, 14, 14, inner)(x, y)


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


WHEEL_FRAMES = 12


def wheel(x, y):
    """The perpetual motion generator's face, one 16x16 frame under the other: a water wheel turning in its own water."""
    frame, y = y // 16, y % 16
    turn = math.pi / 3 * frame / WHEEL_FRAMES                                    # six spokes: a sixth of a turn loops
    def inner(x, y):
        r, t = math.hypot(x - 7.5, y - 7.5), math.atan2(y - 7.5, x - 7.5)
        if r < 1.2: return shade(ELECTRONUM, 1.2)
        if r < 5.2 and (r > 4 or abs(math.sin(3 * (t - turn))) < .42): return shade(ELECTRONUM, .8 if y > 8 else 1.1)
        if y < 10 + (1 if (x + frame) % 6 < 3 else 0): return None
        return shade(0x3D66E8, 1.3 if (x + frame + 3 * y) % 12 < 2 else .9)
    def stone(x, y): return shade(0x7F7F7F, .55 if x in (0, 15) or y in (0, 15) else 1.15 if noise(x // 2, y // 2, 8) > .7 else .8 if noise(x // 3, y // 2, 1) > .5 else .95)
    return window(stone, 1, 1, 14, 14, inner)(x, y)


def glow_top(x, y):
    """The generator's top: its hub pulses as it turns."""
    frame, y = y // 16, y % 16
    if 5 <= x <= 10 and 5 <= y <= 10: return shade(ELECTRONUM, .5 if x in (5, 10) or y in (5, 10) else 1.1 + .35 * math.sin(2 * math.pi * frame / WHEEL_FRAMES))
    return stone_top(x, y)


def stone_top(x, y):
    if 5 <= x <= 10 and 5 <= y <= 10: return shade(ELECTRONUM, .5 if x in (5, 10) or y in (5, 10) else 1.1)
    return shade(0x7F7F7F, .55 if x in (0, 15) or y in (0, 15) else 1.15 if noise(x // 2, y // 2, 8) > .7 else .8 if noise(x // 3, y // 2, 1) > .5 else .95)


def stamped(base, color):
    """A generator's top and bottom: its casing with a hub in the middle, which pulses over the frames."""
    def px(x, y):
        frame, y = y // 16, y % 16
        if 5 <= x <= 10 and 5 <= y <= 10: return shade(color, .5 if x in (5, 10) or y in (5, 10) else 1.1 + .35 * math.sin(2 * math.pi * frame / WHEEL_FRAMES))
        return base(x, y)
    return px


def overbalanced(x, y):
    """Generator 2: Bhaskara's wheel in a steel case, redstone weights forever falling outward on one side."""
    frame, y = y // 16, y % 16
    turn = 2 * math.pi / 3 * frame / WHEEL_FRAMES                                # six arms, two arms a loop: twice as fast as the first
    weights = []
    for i in range(6):
        t = turn + i * math.pi / 3
        out = 4.6 if math.cos(t) > -.2 else 3.1                                 # further out on the falling side
        weights.append((7.5 + out * math.cos(t), 7.5 + out * math.sin(t), t))
    def inner(x, y):
        dx, dy = x - 7.5, y - 7.5
        r = math.hypot(dx, dy)
        if r < 1.3: return shade(ELECTRONUM, 1.3)
        for wx, wy, t in weights:
            if math.hypot(x - wx, y - wy) < 1.05: return shade(REDSTONE, 1.35 if x + y < wx + wy else 1)
        if r < 5.6 and any(abs(dx * math.sin(t) - dy * math.cos(t)) < .55 and dx * math.cos(t) + dy * math.sin(t) > 0 for _, _, t in weights): return shade(IRON, .8)
        return shade(IRON, .62) if 5.3 < r < 6.2 else None
    return window(casing(STEEL, 12, REDSTONE), 1, 1, 14, 14, inner)(x, y)


def meshed(x, y):
    """Generator 3: two cogs driving each other in a golden case, sparks where they meet."""
    frame, y = y // 16, y % 16
    turn = 2 * math.pi / 8 * 2 * frame / WHEEL_FRAMES                            # eight teeth, two a loop
    def gear(x, y, cx, cy, turn, color):
        dx, dy = x - cx, y - cy
        r, t = math.hypot(dx, dy), math.atan2(dy, dx)
        if r < 1: return shade(DARK, .8)
        if r > (3.9 if math.cos(8 * (t - turn)) > 0 else 2.9): return None
        return shade(color, 1.25 if dx + dy < 0 else .8) if r > 1.9 else shade(color, .6)
    def inner(x, y):
        p = gear(x, y, 5.2, 5.4, turn, ELECTRONUM) or gear(x, y, 9.8, 9.8, math.pi / 8 - turn, STEEL)
        if p: return p
        return shade(CYAN, 1.5) if (x, y) in (((9, 5), (10, 4)), ((5, 9), (4, 10)), ((10, 5), (5, 10)))[frame // 2 % 3] else None
    def case(x, y):
        if x in (0, 15) and y in (0, 15): return shade(REDSTONE, 1.2)            # the jewels at its corners
        return shade(GOLD, .55 if x == 15 or y == 15 else 1.2 if x == 0 or y == 0 else .8)
    return window(case, 1, 1, 14, 14, inner)(x, y)


def orbits(x, y):
    """Generator 4: a white core with three sparks circling it on tilted rings, in black and scrantonum."""
    frame, y = y // 16, y % 16
    def inner(x, y):
        dx, dy = x - 7.5, y - 7.5
        r = math.hypot(dx, dy)
        core = 1.9 + .5 * math.sin(2 * math.pi * frame / WHEEL_FRAMES)
        if r < core: return shade(WHITE, 1)
        if r < core + 1: return shade(VIOLET, 1.35)
        ring = None
        for i in range(3):
            a = i * math.pi / 3
            u, v = dx * math.cos(a) + dy * math.sin(a), -dx * math.sin(a) + dy * math.cos(a)
            t = 2 * math.pi * (frame / WHEEL_FRAMES + i / 3)
            if math.hypot(u - 5.4 * math.cos(t), v - 2.1 * math.sin(t)) < 1: return shade(ELECTRONUM, 1.4)
            if abs(math.hypot(u / 5.4, v / 2.1) - 1) < .16: ring = shade(VIOLET, .62)
        return ring
    def case(x, y):
        if x in (0, 15) and y in (0, 15): return shade(GOLD, 1.2)
        return shade(SCRANTONUM, .5 if x == 15 or y == 15 else 1.15 if x == 0 or y == 0 else .8, RUST)
    return window(case, 1, 1, 14, 14, inner)(x, y)


def cradle(x, y):
    """Generator 5: Newton's cradle in an iron case, copper balls that never lose their swing."""
    frame, y = y // 16, y % 16
    t = 2 * math.pi * frame / WHEEL_FRAMES
    swing = math.sin(t)                                                          # below zero the left ball is out, above it the right one
    balls = []
    for i in range(3):
        a = .5 * (min(0, swing) if i == 0 else max(0, swing) if i == 2 else 0)
        balls.append((5.5 + 2 * i, 5.5 + 2 * i + 6.5 * math.sin(a), 3 + 6.5 * math.cos(a)))
    def inner(x, y):
        if y in (2, 3): return shade(SCRANTONUM, 1.2 if y == 2 else .8, RUST)
        for _, bx, by in balls:
            u, v = x - round(bx - .5), y - round(by - .5)
            if u in (0, 1) and v in (0, 1): return shade(COPPER, (1.6, 1.05, .9, .55)[u + 2 * v])
        for top, bx, by in balls:
            if y < by and round(top - .5 + (bx - top) * (y - 3) / (by - 3)) == x: return shade(IRON, .75)
        if y == 13: return shade(STEEL, .8)
        return shade(CYAN, 1.3) if frame in (0, 1) and (x, y) in ((11, 8), (12, 7)) or frame in (6, 7) and (x, y) in ((4, 8), (3, 7)) else None
    def case(x, y):
        if x in (0, 15) and y in (0, 15): return shade(COPPER, 1.2)
        return shade(IRON, .5 if x == 15 or y == 15 else 1.2 if x == 0 or y == 0 else .8)
    return window(case, 1, 1, 14, 14, inner)(x, y)


BOARD = 0x1F6B3E
# Lines on the circuit boards of generator 6: corner points, from where a signal starts to where it ends. Side: in from the left, through the chip, out on the right.
SIDE_LINES = [[(1, 3), (4, 3), (4, 6), (5, 6)], [(1, 8), (5, 8)], [(1, 12), (3, 12), (3, 10), (5, 10)], [(10, 6), (12, 6), (12, 3), (14, 3)], [(10, 8), (14, 8)], [(10, 10), (11, 10), (11, 12), (14, 12)],
    [(7, 5), (7, 1)], [(8, 11), (8, 14)]]
TOP_LINES = [[(7, 5), (7, 3), (3, 3), (3, 7), (5, 7)], [(10, 8), (12, 8), (12, 12), (8, 12), (8, 10)], [(10, 6), (13, 6), (13, 2), (10, 2)], [(5, 9), (2, 9), (2, 13), (5, 13)]]


def board(lines, chip, still=False):
    """Signals running along the lines of a circuit board, a bright head and a fading tail, round and round with nothing driving them."""
    paths = []
    for corners in lines:
        path = [corners[0]]
        for (x1, y1), (x2, y2) in zip(corners, corners[1:]):
            for i in range(max(abs(x2 - x1), abs(y2 - y1))): path.append((path[-1][0] + (x2 > x1) - (x2 < x1), path[-1][1] + (y2 > y1) - (y2 < y1)))
        paths.append(path)
    x0, y0, x1, y1 = chip
    def px(x, y):
        frame, y = y // 16, y % 16
        if x in (0, 15) or y in (0, 15): return shade(ELECTRONUM, 1.2) if x in (0, 15) and y in (0, 15) else shade(SCRANTONUM, .5 if x == 15 or y == 15 else 1.1 if x == 0 or y == 0 else .8, RUST)
        if x0 <= x <= x1 and y0 <= y <= y1:
            if x in (x0, x1) or y in (y0, y1): return shade(DARK, 1.18 if x == x0 or y == y0 else .7)
            beat = 0 if still else .5 + .5 * math.sin(2 * math.pi * (frame / WHEEL_FRAMES + (x * 3 + y * 5) % 4 / 4))
            return shade(CYAN, .35 + 1.1 * beat)
        for n, path in enumerate(paths):
            if (x, y) not in path: continue
            if still: return shade(GOLD, .85)
            loop = WHEEL_FRAMES                                                  # each line is one signal a loop, or two on a long one
            behind = (frame + n * 5 - path.index((x, y))) % loop
            return shade(WHITE, 1) if behind == 0 else shade(CYAN, 1.5 - .25 * behind) if behind < 4 else shade(GOLD, .85)
        if (x, y) in ((2, 5), (13, 10), (5, 13), (10, 2)): return shade(REDSTONE if (frame // 3 + x) % 2 and not still else GREEN, 1.3)   # lamps
        return shade(BOARD, .85 if noise(x, y, 77) > .75 else 1)
    return px


CREATIVE = 0xC04AD8


def endless(x, y):
    """The creative generator: a light running round a figure eight, in the purple of blocks nobody is meant to have."""
    frame, y = y // 16, y % 16
    path = [(7.5 + 5 * math.sin(a), 7.5 + 2.9 * math.sin(2 * a)) for a in (2 * math.pi * i / 96 for i in range(96))]
    def inner(x, y):
        near, i = min((math.hypot(x - px, y - py), i) for i, (px, py) in enumerate(path))
        if near > .75: return None
        behind = (frame / WHEEL_FRAMES - i / 96) % 1                            # how long ago the light was here
        return shade(WHITE, 1) if behind < .1 else shade(CREATIVE, 1.6 - behind)
    return window(casing(CREATIVE, 14, WHITE), 1, 2, 14, 13, inner)(x, y)


def cage(on):
    def px(x, y):
        if x in (0, 15) or y in (0, 15): return shade(STEEL, .55)
        if x in (1, 14) and y in (1, 14): return shade(ELECTRONUM, 1.2)
        if x in (1, 14) or y in (1, 14) or x in (5, 10) or y in (5, 10): return shade(STEEL, 1.1 if x in (1, 5) or y in (1, 5) else .75)
        if 6 <= x <= 9 and 6 <= y <= 9: return shade(0xFF6A3A if on else SCRANTONUM, 1.4 if on and x in (7, 8) and y in (7, 8) else .9)
        return shade(0x7A2A1E, .9) if on else shade(DARK, .9)
    return px


def cage_middle(on):
    """The cage without its frame, so it runs on from block to block; {@code cage_edge} draws the frame where a generator ends."""
    def px(x, y):
        if x in (5, 10) or y in (5, 10): return shade(STEEL, 1.1 if x == 5 or y == 5 else .75)
        if 6 <= x <= 9 and 6 <= y <= 9: return shade(0xFF6A3A if on else SCRANTONUM, 1.4 if on and x in (7, 8) and y in (7, 8) else .9)
        return shade(0x7A2A1E, .9) if on else shade(DARK, .9)
    return px


def cage_edge(side):
    def px(x, y):
        d = {"top": y, "bottom": 15 - y, "left": x, "right": 15 - x}[side]
        return shade(STEEL, .45) if d == 0 else shade(ELECTRONUM, 1 if side in ("top", "left") else .7) if d == 1 else shade(STEEL, .7) if d == 2 else T
    return px


def wire(x, y):
    """Three braided strands of electronum with a steel clamp every eight pixels."""
    if x % 8 == 7: return shade(STEEL, .75 if y % 4 else 1.1)
    k = (x + y) % 4
    return shade(ELECTRONUM, (1.25, 1, .8, .55)[k], (0, 0, 0))


OAK = 0x9A7848


def sigil(x, y):
    """A druid's ring carved in the end of a log: a circle, a rune of three branches, and wire let into the grooves."""
    dx, dy = x - 7.5, y - 7.5
    r = math.hypot(dx, dy)
    if min(x, y, 15 - x, 15 - y) == 0: return shade(0x5A4326, .8 if noise(x, y, 3) > .5 else 1)
    if 5.2 <= r < 6.3: return shade(ELECTRONUM, .85) if (x * 3 + y) % 7 == 0 else shade(0x3A2814, 1)
    rune = abs(dx) < 1 and -4.5 < dy < 5 or abs(abs(dx) - (-dy + 1)) < .8 and -3 < dy < 1.6 or abs(abs(dx) - (dy + .5)) < .8 and 1 < dy < 3.6
    if r < 5.2 and rune: return shade(0x59C28A, 1.2 if r < 2 else .9)
    return shade(OAK, 1.1 if int(r * 1.3 + noise(x // 2, y // 2, 4)) % 2 else .92)


def sigil_side(x, y):
    """Bark, with a groove of runes and a wire run round it."""
    if y in (10, 11): return shade(ELECTRONUM, 1.1 if y == 10 else .7) if x % 5 else shade(STEEL, .8)
    if y == 13 and x % 4 in (1, 2) or y == 14 and x % 4 == 1: return shade(0x59C28A, .8)
    return shade(0x6B5030, 1.12 if noise(x, y // 4, 6) > .6 else .74 if noise(x, y // 3, 2) > .7 else .92)


BASALT = 0x4A4A52


def obelisk(kind):
    """Basalt cut too precisely; the glyphs look like writing until you try to read them."""
    def px(x, y):
        base = .86 + .24 * noise(x // 2 if kind == "top" else x, y // 3, 12)
        if kind == "top": return shade(BASALT, base * (.8 if x in (0, 15) or y in (0, 15) else 1))
        if y in (0, 15): return shade(BASALT, .62)
        if kind == "glyph" and 3 <= y <= 12 and 2 <= x <= 13:
            if y in (3, 12): return shade(BASALT, .55)
            if x % 3 != 1 and noise(x // 3 * 3 + (x % 3) // 2, y // 2, 31) > .45: return shade(0xA8B0C8, .8)
            return shade(BASALT, .7)
        return shade(BASALT, base * (1.12 if x % 8 == 1 else .82 if x % 8 == 0 else 1))
    return px


def tube(kind):
    """The tube's skin: steel ribs over glass. Models take a 6-wide strip from the middle; ends mark what they do."""
    def px(x, y):
        if kind == "glass":
            if x in (5, 10) or y in (5, 10): return shade(STEEL, 1.1 if x == 5 or y == 5 else .7)
            return shade(STEEL, .9) if y % 4 == 0 or x % 4 == 0 else (*rgb(GLASS), 95)
        if kind == "opaque":
            if x in (5, 10) or y in (5, 10): return shade(STEEL, 1.1 if x == 5 or y == 5 else .7)
            return shade(STEEL, .7 if y % 4 == 0 or x % 4 == 0 else .92)
        c = {"end": STEEL, "extract": 0xE8862E, "filter": BLURITE}[kind]
        return shade(c, 1.25 if x in (0, 4) or y in (0, 4) else .6 if x in (11, 15) or y in (11, 15) else 1)
    return px


GLYPHS = {
    "speed_reduction": (0xE6E6E8, """
................
................
.....######.....
...##......##...
..#..........#..
..#...####...#..
.#...#....#...#.
.#..#..##..#..#.
.#..#.#..#.#..#.
.#..#.#....#..#.
.#...#.####...#.
..#...........#.
..##........##..
....########....
................
................"""),
    "hunger": (0xB6B6BA, """
................
................
..############..
.#............#.
.#.#..#..#..#.#.
.###.###.###.##.
.#............#.
.#............#.
.#............#.
.#............#.
.##.###.###.###.
.#.#..#..#..#.#.
.#............#.
..############..
................
................"""),
    "blindness": (0x8E8E94, """
................
.##.............
..##............
...##.####......
...####..####...
..##.##.....##..
.##...####...##.
.#...#.##.#...#.
.#...#..###...#.
.##...####...##.
..##.....##.##..
...####..####...
......####.##...
............##..
.............##.
................"""),
    "no_backwards": (0x66666E, """
................
.......##.......
......####......
.....######.....
....##.##.##....
...##..##..##...
.......##.......
.......##.......
.......##.......
................
.##############.
.##############.
................
...##......##...
....########....
................"""),
}


# Class E: four shades of orange.
GLYPHS |= {
    "overheating": (0xFF6A1A, """
................
.......#........
......##........
......###..#....
...#..####.##...
..##.##.##.##...
..##.#...####...
.###.#.#..#.##..
.##..#.##.#..#..
.#..##.##.##.#..
.#..#..##..#.#..
.##.#.####.#.#..
..#.##....##.#..
..##.######.##..
...##......##...
.....######....."""),
    "grounded": (0xE08A2E, """
................
.......##.......
....#..##..#....
....##....##....
.....##..##.....
......####......
...#...##...#...
...##..##..##...
....##.##.##....
.....######.....
......####......
.......##.......
.##############.
.##############.
...#...#...#....
..#...#...#....."""),
    "speed_increase": (0xFFB347, """
................
................
.#....#....#....
.##...##...##...
..##...##...##..
...##...##...##.
....##...##...#.
.....##...##..#.
.....##...##..#.
....##...##...#.
...##...##...##.
..##...##...##..
.##...##...##...
.#....#....#....
................
................"""),
    "tunneled": (0xB85A14, """
................
.##..........##.
.#.#........#.#.
.#..########..#.
.#..#......#..#.
.#..#.####.#..#.
.#..#.#..#.#..#.
.#..#.#..#.#..#.
.#..#.#..#.#..#.
.#..#.#..#.#..#.
.#..#.####.#..#.
.#..#......#..#.
.#..########..#.
.#.#........#.#.
.##..........##.
................"""),
}


def glyph(color, shape):
    """Scratched into the wall: the symbol in its own color, uneven, with a dark edge that keeps it readable on stone and deepslate."""
    rows = shape.strip("\n").split("\n")
    on = lambda x, y: 0 <= x < 16 and 0 <= y < 16 and rows[y][x] == "#"
    def px(x, y):
        if on(x, y): return shade(color, .84 + .2 * noise(x, y, 41))
        if any(on(x + a, y + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): return (*rgb(0x17171A), 215)
        return T
    return px


WORM = """
................
................
.........1111...
........155651..
........1533561.
.........11.151.
............151.
...1111....1541.
..155551..1541..
.15333551.1541..
.1531.155155.1..
.161...15541....
..1.....1111....
................
................
................"""


def essence(x, y):
    """A small bottle of something murky, with a worm's worth of light blue at the bottom."""
    if 6 <= x <= 9 and y in (1, 2): return shade(WOOD, 1.2 if x < 8 else .8)
    if 6 <= x <= 9 and 3 <= y <= 5: return shade(GLASS, .55 if x in (6, 9) else 1)
    half = {6: 3, 7: 4, 13: 4, 14: 3}.get(y, 5) if 6 <= y <= 14 else 0
    if not 8 - half <= x <= 7 + half: return T
    if x in (8 - half, 7 + half) or y == 14: return shade(GLASS, .5)
    if y <= 7: return (*rgb(GLASS), 120)
    if (x, y) in ((4, 9), (4, 10), (5, 8)): return shade(WHITE, 1)
    return shade(0x8CCBEE, .8) if y >= 11 and noise(x, y, 43) > .4 else shade(0x6F7C8C, 1.25 if y == 8 else .75 + .25 * noise(x, y // 2, 42))


def scribe_side(on):
    """The glyph experiment: a dark slate in a blurite frame, with an open eye drawn on it; orange once it is at work."""
    line = 0xFF8A2A if on else 0x9A9AA2
    eye = {4: "..####..", 5: ".#....#.", 6: "#..##..#", 7: "#.####.#", 8: "#.####.#", 9: "#..##..#", 10: ".#....#.", 11: "..####.."}
    def px(x, y):
        if min(x, y, 15 - x, 15 - y) == 0: return shade(BLURITE, .5)
        if min(x, y, 15 - x, 15 - y) == 1: return shade(BLURITE, 1.2 if x == 1 or y == 1 else .8)
        if 4 <= x <= 11 and eye.get(y, "........")[x - 4] == "#": return shade(line, .9 + .25 * noise(x, y, 61))
        return shade(0x24222E, .85 + .3 * noise(x, y, 60))
    return px


def scribe_top(on):
    """Its top: a round well of ink with a quill lying across it."""
    def px(x, y):
        if min(x, y, 15 - x, 15 - y) <= 1: return scribe_side(on)(x, y)
        if abs(x + y - 15) <= (1 if x > 8 else 0) and 4 <= x <= 13: return shade(WHITE, 1 if x + y <= 15 else .75) if x > 5 else shade(DARK, 1.5)
        r = math.hypot(x - 7.5, y - 7.5)
        if r < 3.4: return shade(0xFF8A2A if on else 0x14121C, .8 + .4 * noise(x, y, 62))
        if r < 4.6: return shade(STEEL, 1.2 if x + y < 15 else .7)
        return shade(0x24222E, .85 + .3 * noise(x, y, 63))
    return px


def vial(color, label):
    """Amnestics: a squat medicine bottle of colored liquid with a pale label."""
    def px(x, y):
        if 6 <= x <= 9 and 2 <= y <= 3: return shade(STEEL, 1.3 if x < 8 else .8)
        if 7 <= x <= 8 and y == 4: return shade(GLASS, .9)
        if not (4 <= x <= 11 and 5 <= y <= 14) or (x in (4, 11) and y in (5, 14)): return T
        if x in (4, 11) or y in (5, 14): return shade(color, .42)
        if 8 <= y <= 11: return shade(label, .55 if y in (9, 10) and 6 <= x <= 9 and (x + y) % 2 else 1 if x < 9 else .88)
        return shade(color, 1.35 if x == 5 else 1.05 if y < 8 else .85)
    return px


def complex_core(x, y):
    """The basic core grown up: an electronum coil in a steel frame, with an iron bolt in each corner and a lit contact on each side."""
    if x in (2, 13) and y in (2, 13): return shade(IRON, 1.3 if x + y < 16 else .9)
    if (x in (1, 14) and y in (7, 8)) or (y in (1, 14) and x in (7, 8)): return shade(CYAN, 1.3)
    return boxed(coil(ELECTRONUM), STEEL)(x, y)


def quantum_coil(x, y):
    """A gold coil that is in more than one place: a cyan and a violet double of it to either side, and light along its core."""
    if 7 <= x <= 8 and y in (0, 1, 14, 15): return shade(CYAN, 1.5 if y in (1, 14) else .9)
    row, inner = (y - 2) % 4, 2 <= y <= 13
    if not inner or row == 3: return shade(CYAN, 1.45) if inner and 6 <= x <= 9 else T
    if 4 <= x <= 11: return shade(GOLD, {0: 1.4, 1: 1, 2: .55}[row] * (.8 if x in (4, 11) else 1))
    if x in (2, 3): return (*shade(CYAN, 1.2 if row == 0 else .8)[:3], 200 if x == 3 else 110)
    if x in (12, 13): return (*shade(VIOLET, 1.2 if row == 0 else .8)[:3], 200 if x == 12 else 110)
    return T


def plating(layers, on):
    """Three plates pressed into one, seen from above and the front: the top one drawn on by {@code on}, the edges of all three below it."""
    def px(x, y):
        if not (1 <= x <= 14 and 2 <= y <= 14): return T
        if y <= 9:
            if x in (1, 14) or y == 2: return shade(layers[0], .42)
            return on(x, y) or shade(layers[0], 1.45 if y == 3 or x == 2 else .78 if x == 13 or y == 9 else 1.08 if (x + y) % 6 < 2 else 1)
        layer, low = divmod(y - 10, 2) if y < 14 else (2, 0)
        return shade(layers[layer], (.42 if x in (1, 14) else 1 if y < 14 and not low else .6) * (.8 if y == 14 else 1))
    return px


def rivets(x, y):
    """Durable plating: a raised cross band and a rivet in each quarter."""
    if x in (4, 11) and y in (4, 8): return shade(WHITE, 1)
    if (x in (5, 12) and y in (4, 8)) or (x in (4, 11) and y in (5, 9)): return shade(IRON, .55)
    return shade(STEEL, 1.25 if x == 7 else .8) if x in (7, 8) else None


def traces(x, y):
    """Electronic plating: a chip with copper legs, and lines running off it."""
    if 6 <= x <= 9 and 5 <= y <= 7: return shade(GREEN, 1.3) if (x, y) == (7, 6) else shade(DARK, 1.15)
    if y in (4, 8) and x in (6, 9): return shade(COPPER, .8)
    if (y == 6 and x in (3, 4, 5, 10, 11, 12)) or (x == 4 and y in (4, 5)) or (x == 11 and y in (7, 8)): return shade(COPPER, .75)
    return None


def mote(color):
    """A speck of light: white in the middle, fading out, with four longer rays and two stray sparks."""
    def px(x, y):
        dx, dy = abs(x - 7.5), abs(y - 7.5)
        r = math.hypot(dx, dy)
        if r < 1.6: return shade(WHITE, 1.3)
        if r < 2.9: return shade(color, 1.65)
        if r < 4.1: return shade(color, 1.2)
        if min(dx, dy) < 1 and r < 7.6: return (*shade(color, 1.35)[:3], 255 if r < 5.6 else 170)
        if r < 5.3: return (*shade(color, 1)[:3], 190)
        if r < 6.3: return (*shade(color, .85)[:3], 90)
        return shade(color, 1.6) if (x, y) in ((12, 2), (2, 12)) else T
    return px


def bridge_side(frame, glow, mark):
    """The bridges: an archway of blurite light over a deck, with what crosses it (an item or a bolt) in the middle."""
    marks = {"item": {6: ".##.", 7: "####", 8: "####", 9: ".##."}, "bolt": {5: "..#.", 6: ".##.", 7: "###.", 8: ".###", 9: ".##.", 10: ".#.."}}[mark]
    def inner(x, y):
        if 6 <= x <= 9 and marks.get(y, "....")[x - 6] == "#": return shade(glow, 1.4 if x + y < 15 else .9)
        if y == 12: return shade(BLURITE_BAR, 1.25 if x % 2 else .8)
        r = math.hypot(x - 7.5, min(y, 9) - 9)
        if 4.2 <= r < 5.6 and y < 12: return shade(BLURITE_BAR, 1.3 if x < 8 else .85)
        return shade(BLURITE, .3) if r < 4.2 and (x + y) % 3 == 0 else None
    return window(casing(frame, 21, BLURITE_BAR), 1, 1, 14, 14, inner)


def bridge_top(frame, glow):
    """A dish: rings round a lit middle, and four spokes."""
    base = casing(frame, 22, BLURITE_BAR)
    def px(x, y):
        r = math.hypot(x - 7.5, y - 7.5)
        if r < 1.6: return shade(glow, 1.35 if x + y < 15 else 1)
        if r < 2.6: return shade(DARK, .8)
        if r < 5.8 and (x in (7, 8) or y in (7, 8)): return shade(STEEL, 1.2 if x == 7 or y == 7 else .8)
        if 3.8 <= r < 4.9: return shade(BLURITE_BAR, 1.2 if x + y < 15 else .85)
        return shade(DARK, 1) if r < 5.8 else base(x, y)
    return px


def linking_tool(x, y):
    """A glass tip on a blurite neck, over a two-pronged handle of iron with a coil between the prongs."""
    if 7 <= x <= 8 and y == 1 or 6 <= x <= 9 and 2 <= y <= 4: return shade(GLASS, 1.4 if x <= 7 and y <= 2 else .6 if x == 9 or y == 4 else 1)
    if 6 <= x <= 9 and 5 <= y <= 8: return shade(BLURITE_BAR, .45 if x in (6, 9) else 1.3 if x == 7 else .9)
    if 3 <= x <= 12 and y == 9: return shade(IRON, .5)
    if x in (3, 4, 5, 10, 11, 12) and 10 <= y <= 14: return shade(IRON, .4 if x in (3, 12) or y == 14 else 1.2 if x in (4, 10) else .75)
    if 6 <= x <= 9 and 10 <= y <= 12: return shade(ELECTRONUM, 1.2 if y % 2 == 0 else .55)
    return T


def arcane_side(on):
    """The thaumaturgy experiment: obsidian behind a blurite frame, with a four-pointed star cut into it that burns white-blue when it is active."""
    def px(x, y):
        edge = min(x, y, 15 - x, 15 - y)
        if edge == 0: return shade(BLURITE, .45)
        if edge == 1: return shade(BLURITE, 1.2 if x == 1 or y == 1 else .8)
        dx, dy = abs(x - 7.5), abs(y - 7.5)
        if dx * dy < 2.9 and dx + dy < 6.1: return shade(WHITE, 1) if on and dx + dy < 2.5 else shade(0x7FB4FF if on else 0x2C3F86, 1.25 - .06 * (dx + dy))
        if on and dx * dy < 6 and dx + dy < 7.1: return shade(BLURITE, .75)
        return shade(0x1D1630, .8 + .5 * noise(x, y, 71))
    return px


def arcane_top(on):
    """Its top: a diamond jewel set in a ring in the obsidian."""
    def px(x, y):
        if min(x, y, 15 - x, 15 - y) <= 1: return arcane_side(on)(x, y)
        d, r = abs(x - 7.5) + abs(y - 7.5), math.hypot(x - 7.5, y - 7.5)
        if d <= 3: return shade(0xBFE8FF if on else 0x4FA8B8, 1.3 if x + y < 15 else .9)
        if d <= 4: return shade(0x7FB4FF if on else 0x25506A, 1)
        if 4.3 < r < 5.6: return shade(0x7FB4FF if on else BLURITE, 1.1 if on else .6)
        return shade(0x1D1630, .8 + .5 * noise(x, y, 72))
    return px


ORANGE = 0xFF8A1E


def volatile_side(on):
    """The second thaumaturgy experiment: a caged orange spark behind cracked blurite; the cracks light up once it counts down."""
    def px(x, y):
        edge = min(x, y, 15 - x, 15 - y)
        if edge == 0: return shade(DARK, 1.15)
        if edge == 1: return shade(BLURITE, 1.15 if x == 1 or y == 1 else .7)
        r = math.hypot(x - 7.5, y - 7.5)
        if r < 1.6: return shade(WHITE if on else ORANGE, 1.3)
        if r < 3 or (on and r < 3.8): return shade(ORANGE, 1.25 if on else .95)
        if r < 4.9: return shade(DARK, 1.35 if (x + y) % 2 else 1.1)
        if x in (5, 10) or y in (5, 10): return shade(STEEL, 1.1 if x < 8 else .75)
        crack = (x * 3 + y * 5 + (x * y) % 4) % 9 < 2
        if crack: return shade(ORANGE, 1.35 if on else .55)
        return shade(BLURITE, .5 + .25 * noise(x, y, 71))
    return px


def volatile_top(on):
    """Its top: four steel claws holding the spark down."""
    def px(x, y):
        edge = min(x, y, 15 - x, 15 - y)
        if edge <= 1: return volatile_side(on)(x, y)
        r = math.hypot(x - 7.5, y - 7.5)
        if abs(x - y) <= 1 or abs(x + y - 15) <= 1:
            if r > 3.2: return shade(STEEL, 1.3 if x == y or x + y == 15 else .7)
        if r < 2: return shade(WHITE if on else ORANGE, 1.3)
        if r < 4.2: return shade(ORANGE, (1.2 if on else .85) + .2 * noise(x, y, 72))
        if r < 5.2: return shade(DARK, 1.2)
        return shade(BLURITE, .5 + .25 * noise(x, y, 73))
    return px


def glitched_residue(x, y):
    """Bad signal lying on the ground: broken bars of cyan, magenta and black that jump about, as the encoded items do."""
    frame, y = y // 16, y % 16
    calm = frame % 5 in (1, 2, 3)
    band = y // 2
    slip = round(6 * noise(band * 3 + 1, (0 if calm else frame) * 5 + 3, 17)) - 3
    n = noise((x - slip) // 3, band + 2, 81)
    if n < .4: return T
    if noise(x // 2 + 5, y + frame * 7, 82) > (.96 if calm else .88): return shade(GREEN, 1.2)
    if noise((x - slip - 1) // 3, band + 2, 81) < .4: return (*rgb(CYAN), 255)
    if noise((x - slip + 1) // 3, band + 2, 81) < .4: return (*rgb(0xFF3FA4), 255)
    return shade(0x2A2433, .7 if y % 2 else 1.25)


def thaumic_residue(x, y):
    """Spent magic: smears of violet, blue and orange that slowly run into each other."""
    frame, y = y // 16, y % 16
    t = 2 * math.pi * frame / GLITCH_FRAMES
    u, v = 2 * math.pi * x / 16, 2 * math.pi * y / 16
    f = math.sin(u + 1.3 * math.sin(v + t)) + math.sin(2 * v - math.sin(u - t)) + .9 * (noise(x, y, 83) - .5)
    if f < -.35: return T
    g = math.sin(u - 2 * v + t)
    return shade(ORANGE if g > .75 else BLURITE_BAR if g < -.45 else VIOLET, 1.35 if f > 1.3 else 1.05 if f > .4 else .65)


def big_mote(x, y):
    """The orange mote, 32 x 32, for the entity: a white heart, a glow that fades and eight rays."""
    dx, dy = abs(x - 15.5), abs(y - 15.5)
    r = math.hypot(dx, dy)
    if r < 3.4: return shade(WHITE, 1.3)
    if r < 5: return shade(ORANGE, 1.7)
    if r < 7: return shade(ORANGE, 1.25)
    if min(dx, dy) < 1.2 and r < 15.6: return (*shade(ORANGE, 1.4)[:3], round(255 * (1 - (r - 7) / 9)))
    if abs(dx - dy) < 1.2 and r < 11.5: return (*shade(ORANGE, 1.2)[:3], round(230 * (1 - (r - 7) / 5)))
    if r < 12: return (*shade(ORANGE, 1)[:3], round(150 * (1 - (r - 7) / 5)))
    return T


def blind_spot(x, y):
    """The cognitohazard's icon, in class E orange: an eye that is all pupil."""
    rows = """
................
................
.....######.....
...##......##...
..#..........#..
.#....####....#.
#....######....#
#...########...#
#...########...#
#....######....#
.#....####....#.
..#..........#..
...##......##...
.....######.....
................
................"""
    return glyph(0xF27A3A, rows)(x, y)


def blind_spot_overlay(x, y):
    """What hides the middle of the screen, 128 x 128: black, with a torn edge that thins out."""
    r, t = math.hypot(x - 63.5, y - 63.5), math.atan2(y - 63.5, x - 63.5)
    edge = 56 + 2.5 * math.sin(5 * t + 1) + 2 * math.sin(9 * t) + 1.5 * math.sin(17 * t + 2)
    k = min(1, max(0, (edge - r) / 9))
    return (6, 4, 8, round(255 * k * k * (3 - 2 * k))) if k else T


# The later generators: the face, and the casing and hub color of the top and bottom.
GENERATORS = {
    "perpetual_motion_generator_2": (overbalanced, casing(STEEL, 12, REDSTONE), REDSTONE),
    "perpetual_motion_generator_3": (meshed, casing(GOLD, 13, REDSTONE), CYAN),
    "perpetual_motion_generator_4": (orbits, casing(0x4A4650, 15, GOLD), VIOLET),
    "perpetual_motion_generator_5": (cradle, casing(IRON, 17, COPPER), COPPER),
    "creative_generator": (endless, casing(CREATIVE, 14, WHITE), WHITE),
}
ITEMS = {
    "scrantonum_ingot": bar(SCRANTONUM, INGOT, (70, 5, 0)), "scrantonum_nugget": bar(SCRANTONUM, NUGGET, (70, 5, 0)),
    "electronum_ingot": bar(ELECTRONUM, INGOT, (40, 0, 0)), "carbon_steel_ingot": bar(STEEL),
    "blurite_ingot": bar(BLURITE_BAR, UPRIGHT), "balance_ingot": solid(WHITE, (8, 1.5), (6, 3), (-6, 3), 7, (20, 30, 60)),
    **{f"{n}_cog": cog(c) for n, c in (("iron", IRON), ("carbon_steel", STEEL), ("scrantonum", SCRANTONUM), ("netherite", NETHERITE), ("balance", WHITE))},
    **{f"{n}_coil": coil(c) for n, c in (("copper", COPPER), ("gold", GOLD), ("electronum", ELECTRONUM))},
    "electronum_battery": battery, "tube_filter": tube_filter, "anomalous_data_tool": data_tool,
    "iron_gearbox": boxed(cog(IRON), 0x8A8A8A), "steel_gearbox": boxed(cog(STEEL), IRON),
    "scrantonum_gearbox": boxed(cog(SCRANTONUM), STEEL), "netherite_gearbox": boxed(cog(NETHERITE), STEEL),
    "redstone_jewel": jewel(0xD02418, "round"), "lapis_jewel": jewel(0x2747B0, "square", GOLD), "diamond_jewel": jewel(0x4EDDD2, "kite"),
    "gold_jewel": jewel(GOLD, "square"), "blurite_jewel": jewel(BLURITE_BAR, "tall"), "balance_jewel": jewel(WHITE, "round"), "basic_machine_core": boxed(coil(COPPER), 0x7F7F7F),
    **{f"hyper_compressed_{n}_sheet": sheet(c, t) for n, c, t in (("copper", COPPER, (30, 0, 0)), ("gold", GOLD, (40, 0, 0)), ("iron", 0xDCDCDC, (0, 0, 0)), ("netherite", 0x4A4248, (20, 5, 10)),
        ("electronum", ELECTRONUM, (40, 0, 0)), ("carbon_steel", STEEL, (0, 0, 10)), ("scrantonum", SCRANTONUM, (70, 5, 0)), ("balance", WHITE, (20, 30, 60)))},
}
ITEMS |= {"amnesia_worm": bar(0x8CCBEE, WORM, (0, 10, 40)), "amnesia_worm_essence": essence, "class_f_amnestics": vial(0xA9ADB8, 0xF1EFE6), "class_e_amnestics": vial(0xF08A24, 0xF1EFE6)}
ITEMS |= {"complex_machine_core": complex_core, "quantum_coil": quantum_coil,
    "durable_plating": plating([IRON, STEEL, IRON], rivets), "electronic_plating": plating([ELECTRONUM, GOLD, COPPER], traces), "blue_energy_mote": mote(0x3E7BFF)}
# Encoded materials: the ordinary item, glitching.
ENCODED = {
    "copper_ingot": bar(COPPER), "iron_ingot": bar(0xDCDCDC), "gold_ingot": bar(GOLD, INGOT, (40, 0, 0)), "electronum_ingot": ITEMS["electronum_ingot"],
    "carbon_steel_ingot": ITEMS["carbon_steel_ingot"], "blurite_ingot": ITEMS["blurite_ingot"], "obsidian": solid(0x3B2754, (8, 1.5), (6, 3), (-6, 3), 7, (15, 5, 30)),
}
# These two lie over the vanilla texture (layer0 of their models).
ENCODED_OVER = {"diamond": glitch_over(GEM_SPANS, 0x4EDDD2, 7), "emerald": glitch_over(EMERALD_SPANS, 0x22C55A, 8)}
ITEMS |= {"copper_nugget": bar(COPPER, NUGGET, (30, 0, 10)), "guide_to_hide_tanning_vol_3": guide_book}
BLOCKS = {
    "drone_shell": tiles("plain"), "drone_shell_ridge": tiles("ridge"), "vented_drone_shell": tiles("vent"), "scorched_drone_shell": tiles("scorched"),
    "electronum_wire": wire, "gateway_experiment_top": sigil, "gateway_experiment_side": sigil_side,
    "obelisk_basalt": obelisk("plain"), "obelisk_basalt_top": obelisk("top"), "obelisk_glyph": obelisk("glyph"),
    "drone_component": innards("plain"), "drone_component_core": innards("core"), "drone_component_conduit": innards("conduit"),
    "deepslate_embedded_drone_shell": embedded(tiles("plain")), "deepslate_embedded_drone_component": embedded(innards("plain")),
    "electronum_block": metal_block(ELECTRONUM), "carbon_steel_block": metal_block(STEEL), "blurite_block": metal_block(BLURITE_BAR), "scrantonum_block": metal_block(SCRANTONUM), "balance_block": metal_block(WHITE),
    "alloy_furnace_front": furnace_front(False), "alloy_furnace_front_on": furnace_front(True), "alloy_furnace_side": side_plate(CASE, COPPER), "alloy_furnace_top": casing(CASE, 4, COPPER),
    "reconstitution_table_top": grid_top(True, VIOLET), "reconstitution_table_side": side_plate(0xA9AFB8, COPPER),
    "crafting_machine_front": machine_front(CYAN, False), "crafting_machine_top": grid_top(False, CYAN),
    "reconstitution_machine_front": machine_front(VIOLET, True), "reconstitution_machine_top": grid_top(True, VIOLET), "alloy_machine_front": powered_front(False), "alloy_machine_front_on": powered_front(True), "alloy_machine_top": alloy_top,
    "breaking_machine_front": breaker_front,
    "hyper_compression_machine_front": press_front(False), "hyper_compression_machine_front_on": press_front(True), "hyper_compression_machine_top": press_top,
    "material_encoding_machine_front": encoder_front(False), "material_encoding_machine_front_on": encoder_front(True), "material_encoding_machine_top": encoder_top,
    "processing_experiment": experiment("idle"), "processing_experiment_dormant": experiment("dormant"), "processing_experiment_side": side_plate(IRON, ELECTRONUM), "processing_experiment_top": casing(IRON, 16, ELECTRONUM),
    "machine_side": side_plate(CASE, ELECTRONUM), "machine_bottom": casing(CASE, 8),
    "slot_container": container("slot"), "catalog_container": container("catalog"), "barrel_container": container("barrel"), "container_top": container("wood_top"), "barrel_container_top": container("steel_top"),
    "electronum_battery_bank": bank, "electronum_battery_bank_top": casing(STEEL, 9, ELECTRONUM),
    "perpetual_motion_generator_1_bottom": stone_top,
    **{f"{n}_bottom": stamped(base, c) for n, (_, base, c) in GENERATORS.items()},
    "spawner_generator": cage(False), "spawner_generator_on": cage(True),
    "spawner_generator_middle": cage_middle(False), "spawner_generator_middle_on": cage_middle(True),
    **{f"spawner_generator_edge_{e}": cage_edge(e) for e in ("top", "bottom", "left", "right")},
    "item_tube": tube("glass"), "opaque_item_tube": tube("opaque"), "item_tube_end": tube("end"), "item_tube_extract": tube("extract"), "item_tube_filter": tube("filter"),
}
BLOCKS |= {
    "handiwork_machine_front": handiwork_front(False), "handiwork_machine_front_on": handiwork_front(True), "handiwork_machine_top": handiwork_top,
    "furnace_machine_front": smelter_front(False), "furnace_machine_front_on": smelter_front(True), "furnace_machine_top": smelter_top,
    "placing_machine_front": placer_front,
}
ITEMS |= {"linking_tool": linking_tool}
BLOCKS |= {"item_bridge": bridge_side(CASE, GOLD, "item"), "item_bridge_top": bridge_top(CASE, GOLD), "power_bridge": bridge_side(0xC9B23C, ELECTRONUM, "bolt"), "power_bridge_top": bridge_top(0xC9B23C, ELECTRONUM)}
BLOCKS |= {f"glyph_experiment_{n}{o}": f(o != "") for n, f in (("side", scribe_side), ("top", scribe_top)) for o in ("", "_on")}
BLOCKS |= {f"thaumaturgy_experiment_{n}{o}": f(o != "") for n, f in (("side", arcane_side), ("top", arcane_top)) for o in ("", "_on")}
BLOCKS |= {f"thaumaturgy_experiment_2_{n}{o}": f(o != "") for n, f in (("side", volatile_side), ("top", volatile_top)) for o in ("", "_on")}
BLOCKS |= {"drug_machine_front": drug_front(False), "drug_machine_front_on": drug_front(True), "drug_machine_top": drug_top}
BLOCKS |= {f"{n}_glyph": glyph(*g) for n, g in GLYPHS.items()}

ANIMATED = {"processing_experiment_working": experiment("working"), "processing_experiment_source": experiment("source"), "perpetual_motion_generator_1": wheel, "perpetual_motion_generator_1_top": glow_top,
    **{n: face for n, (face, _, _) in GENERATORS.items()}, **{f"{n}_top": stamped(base, c) for n, (_, base, c) in GENERATORS.items()}}
# generator 6 is a circuit board all over, not a casing with a hub
ANIMATED |= {"perpetual_motion_generator_6": board(SIDE_LINES, (5, 5, 10, 11)), "perpetual_motion_generator_6_top": board(TOP_LINES, (5, 5, 10, 10))}
BLOCKS["perpetual_motion_generator_6_bottom"] = board(TOP_LINES, (5, 5, 10, 10), still=True)

# ---- fastfoot ------------------------------------------------------------------------------------------------------

FUR, HIDE = 0x553A26, 0x3B2A22
# The boxes of client/FastfootModel: u, v, then width, height and depth. The first hit wins.
FASTFOOT = {"torso": (0, 0, 14, 18, 9), "shoulders": (46, 0, 18, 9, 10), "leg": (0, 27, 6, 17, 6), "foot": (24, 27, 7, 3, 10),
    "arm": (58, 27, 5, 25, 6), "head": (80, 27, 9, 9, 9), "crest": (80, 45, 7, 2, 7), "brow": (108, 45, 9, 2, 1)}


def unwrap(boxes, x, y):
    """Which box and face a texel is on, and where on that face: name, face, x, y, or None."""
    for n, (u, v, w, h, d) in boxes.items():
        a, b = x - u, y - v
        if 0 <= b < d and d <= a < d + 2 * w: return n, "top" if a < d + w else "bottom", (a - d) % w, b
        if d <= b < d + h:
            for face, start, wide in (("right", 0, d), ("front", d, w), ("left", d + w, d), ("back", 2 * d + w, w)):
                if start <= a < start + wide: return n, face, a - start, b - d
    return None


def fastfoot(x, y):
    """Shaggy dark brown, in strands that hang down; bare, leathery face, palms, chest patch and toes."""
    at = unwrap(FASTFOOT, x, y)
    if not at: return T
    part, face, a, b = at
    hide = lambda k=1.0: shade(HIDE, k + .22 * noise(x, y, 61) - .1)
    if part == "head" and face == "front":
        if b == 5 and a in (2, 6): return (12, 9, 8, 255)
        if b == 5 and a in (1, 7): return (96, 74, 48, 255)
        if b in (6, 7) and 3 <= a <= 5: return hide(.62) if b == 7 and a != 4 else hide(1.22)
        if b == 8 and 2 <= a <= 6: return hide(.55)
        if 4 <= b and 1 <= a <= 7: return hide(1.08)
    if part == "brow" and face == "front": return hide(.8) if b else shade(FUR, .62 + .2 * noise(x, y, 63))
    if part == "arm" and (b >= 20 or face == "bottom") and face != "top": return hide(.7 if b in (22, 23, 24) and a % 2 else 1)
    if part == "foot" and face == "front": return hide(.6 if a % 2 else 1.1)
    if part == "foot" and face == "bottom": return hide(.9)
    # strands: whole columns a little lighter or darker, broken up every few texels, with ragged tips
    strand = noise(x, (y + (x * 5) % 7) // 4, 65)
    k = .66 + .42 * strand + .1 * noise(x, y, 67)
    if face == "top": k += .16
    if face == "bottom": k *= .6
    if part == "torso" and face == "front" and 4 <= a <= 9: k *= .86
    if part == "shoulders" and face not in ("top", "bottom") and b >= 7: k *= .8 if strand > .5 else .95
    if part == "leg" and b >= 15: k *= .8
    return shade(FUR, k, (6, 0, 0))


# The boxes of client/TypeBlueBeingModel.
BEING = {"head": (0, 0, 7, 10, 7), "torso": (28, 0, 8, 15, 4), "arm": (0, 19, 3, 24, 3), "leg": (12, 19, 3, 22, 3)}


def being(x, y):
    """Dark blue and smooth all over, with nothing on it: only a faint drift of lighter blue, and hands and feet that fade darker."""
    at = unwrap(BEING, x, y)
    if not at: return T
    part, face, a, b = at
    k = {"top": 1.12, "front": 1, "back": .92, "left": .86, "right": .86, "bottom": .7}[face]
    k += .07 * math.sin(b * .55 + a * .9 + 2 * math.sin(b * .23)) + .05 * noise(x, y, 81)
    if part in ("arm", "leg") and face not in ("top", "bottom"): k *= 1 - .3 * max(0, b - 12) / 12
    return shade(0x1B2F7C, k, (0, 0, 8))


ENTITIES = {"fastfoot": (fastfoot, 128, 64), "type_blue_being": (being, 64, 64), "orange_mote": (big_mote, 32, 32)}
GUI = {"blind_spot": (blind_spot, 16), "blind_spot_overlay": (blind_spot_overlay, 128)}
RESIDUE = {"glitched_residue": (glitched_residue, 3), "thaumic_residue": (thaumic_residue, 6)}


if __name__ == "__main__":
    for n, (f, w, h) in ENTITIES.items(): save(f"entity/{n}", f, h, w)
    for n, (f, size) in GUI.items(): save(f"gui/{n}", f, size, size)
    for n, (f, ticks) in RESIDUE.items():
        save(f"block/{n}", f, 16 * GLITCH_FRAMES)
        (TEX / f"block/{n}.png.mcmeta").write_text('{ "animation": { "frametime": %d } }\n' % ticks)
    for n, f in ITEMS.items(): save(f"item/{n}", f)
    for n, f in BLOCKS.items(): save(f"block/{n}", f)
    for n, f in ANIMATED.items():
        save(f"block/{n}", f, 16 * WHEEL_FRAMES)
        (TEX / f"block/{n}.png.mcmeta").write_text('{ "animation": { "frametime": 2 } }\n')
    for n, f in ({n: glitch(f, i) for i, (n, f) in enumerate(ENCODED.items())} | ENCODED_OVER).items():
        save(f"item/encoded_{n}", f, 16 * GLITCH_FRAMES)
        (TEX / f"item/encoded_{n}.png.mcmeta").write_text('{ "animation": { "frametime": 3 } }\n')
    print(f"{len(ITEMS) + len(ENCODED) + len(ENCODED_OVER)} item and {len(BLOCKS) + len(ANIMATED)} block textures")
