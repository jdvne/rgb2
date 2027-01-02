#!/usr/bin/env python3
"""Generate every Paratech texture (stdlib only): ingots, cogs, coils, parts, drone plating, machines, tubes.

    python3 tools/gen_paratech_textures.py

Replace any of these by dropping a hand-drawn PNG over it and deleting its entry here.
"""
import math, struct, zlib
from pathlib import Path
import handhelds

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


def gearbox_frame(frame, big, small, rivet):
    """Beams round a case of cogs: a big one in the middle, and quarters of smaller ones that reach into its teeth from the corners."""
    def wheel(x, y, cx, cy, size, teeth, start, color):
        dx, dy = x - cx, y - cy
        r, t = math.hypot(dx, dy), math.atan2(dy, dx)
        if r > (size if math.cos(teeth * t + start) > 0 else size - 1.1): return None
        return shade(DARK, .7) if r < 1.2 else shade(color, .62) if r < 2.3 else shade(color, 1.3 if dx + dy < -1 else .78 if dx + dy > 1 else 1)
    def px(x, y):
        i, j = min(x, 15 - x), min(y, 15 - y)
        if i < 3 and j < 3: return shade(rivet, 1.3) if (i, j) == (1, 1) else shade(frame, .45 if 0 in (i, j) else .7)
        if min(i, j) == 0: return shade(frame, .5)
        if min(i, j) == 1: return shade(frame, 1.35 if x == 1 or y == 1 else .8)
        if min(i, j) == 2: return shade(frame, .42 if x == 2 or y == 2 else 1.05)
        return wheel(x, y, 7.5, 7.5, 4.9, 8, math.pi, big) or wheel(min(x, 15 - x), min(y, 15 - y), 2.6, 2.6, 2.9, 8, 0, small) or shade(DARK, .85)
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


def grid_top(x, y):
    """The crafting machine's top: a 3x3 of sunken cells."""
    if 4 <= x <= 11 and 4 <= y <= 11:
        if x in (4, 11) or y in (4, 11): return shade(CASE, .5)
        return shade(DARK, 1) if x in (7, 8) or y in (7, 8) else shade(ELECTRONUM, .75)
    return shade(CASE, 1) if x in (3, 12) and y in (3, 12) else casing(CASE, 2)(x, y)


def machine_front(glow):
    """The crafting machine: a cog in a window over a row of lights."""
    wheel = cog(STEEL)
    def inner(x, y):
        p = wheel(round((x - 4) * 15 / 7), round((y - 4) * 15 / 7))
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


def spikes_front(x, y):
    """The damage machine: nine spikes on a plate, the middle one tipped with diamond, and what has run down between them."""
    def inner(x, y):
        i, j = (x - 2) % 4, (y - 2) % 4
        tip = 0x5DECE0 if 6 <= x <= 9 and 6 <= y <= 9 else 0xE8ECF2
        if i in (1, 2) and j in (1, 2): return shade(tip, 1.45 if i + j == 2 else 1.05 if i + j == 3 else .8)
        if i + j in (0, 6) or abs(i - j) == 3: return shade(0x9E1B16, 1.05 if noise(x, y, 41) > .5 else .6) if y > 4 and noise(x, 1, 42) > .35 else shade(DARK, 1)
        return shade(STEEL, 1.3 if j == 0 else 1.05 if i == 0 else .72 if i == 3 else .5)
    return window(casing(CASE, 3, GOLD), 1, 1, 14, 14, inner)(x, y)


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


WHEEL_FRAMES = 12


def wire(x, y):
    """Three braided strands of electronum with a steel clamp every eight pixels."""
    if x % 8 == 7: return shade(STEEL, .75 if y % 4 else 1.1)
    k = (x + y) % 4
    return shade(ELECTRONUM, (1.25, 1, .8, .55)[k], (0, 0, 0))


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
    "split_vision": (0xF5A26B, """
................
.......##.......
.......##.......
................
..####....####..
.#....#..#....#.
###...#..#...###
####...##...####
####...##...####
###...#..#...###
.#....#..#....#.
..####....####..
................
.......##.......
.......##.......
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


def pills(x, y):
    """The cognitohazard blocker: a white pill bottle with a wide violet cap and a crossed-out eye on it."""
    if 4 <= x <= 11 and 1 <= y <= 4:
        if y in (1, 4) or x in (4, 11): return shade(0xC04AD8, .5)
        return shade(0xC04AD8, 1.4 if x == 5 else .8 if x % 2 else 1.05)
    if not (3 <= x <= 12 and 5 <= y <= 14) or (x in (3, 12) and y in (5, 14)): return T
    if x in (3, 12) or y in (5, 14): return shade(WHITE, .38, (10, 0, 25))
    if x - 4 == y - 6 and 6 <= y <= 13: return shade(0xC04AD8, .8)
    if (x, y) in ((6, 8), (7, 8), (8, 8), (9, 8), (5, 9), (10, 9), (5, 10), (10, 10), (6, 11), (7, 11), (8, 11), (9, 11)): return shade(DARK, 1.15)
    return shade(WHITE, 1 if x < 10 else .8)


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


def billow(x, y, t):
    """A cloud's thickness, 0 to 1: soft swells that repeat every 16 pixels and drift round once in 2 pi."""
    u, v = 2 * math.pi * x / 16, 2 * math.pi * y / 16
    f = math.sin(u + 1.3 * math.sin(v + t)) + math.sin(2 * v - math.sin(u - t)) + .7 * math.sin(2 * u + v + 2 * math.sin(v - t))
    return min(1, max(0, .5 + f / 5))


def glitched_residue(x, y):
    """A cloud of bad signal: dark teal haze, crossed by broken bars of cyan, magenta and black that jump about, as the encoded items do."""
    frame, y = y // 16, y % 16
    calm = frame % 5 in (1, 2, 3)
    band = y // 2
    slip = round(6 * noise(band * 3 + 1, (0 if calm else frame) * 5 + 3, 17)) - 3
    at = lambda dx: noise((x - slip - dx) % 16 // 3, band + 2, 81)
    thick = billow(x - slip, y, 2 * math.pi * frame / GLITCH_FRAMES)
    haze = (*shade(CYAN, .35 + .5 * thick)[:3], int(70 + 90 * thick))
    if noise(x // 2 + 5, y + frame * 7, 82) > (.97 if calm else .9): return (*shade(GREEN, 1.2)[:3], 220)
    if at(0) < .72: return haze
    if at(1) < .72: return (*rgb(CYAN), 210)
    if at(-1) < .72: return (*rgb(0xFF3FA4), 210)
    return (*shade(0x2A2433, .7 if y % 2 else 1.25)[:3], 190)


def thaumic_residue(x, y):
    """A cloud of spent magic: billows of violet, with blue and orange slowly running through them."""
    frame, y = y // 16, y % 16
    t = 2 * math.pi * frame / GLITCH_FRAMES
    thick = billow(x, y, t) + .08 * (noise(x, y, 83) - .5)
    g = math.sin(2 * math.pi * (x - 2 * y) / 16 + t)
    color = ORANGE if g > .8 and thick > .5 else BLURITE_BAR if g < -.45 else VIOLET
    return (*shade(color, .75 + .8 * thick)[:3], int(75 + 125 * thick))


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


def blocker(x, y):
    """The sign that a Cognitohazard Blocker is at work: an eye behind a bar, in its violet."""
    rows = """
................
.............##.
............##..
.....#####.##...
...##.....##....
..#......##.##..
.#...##.##....#.
#...##.##.#....#
#...#.##.##....#
.#...##.##....#.
..#.##.......#..
...##.....##....
..##.#####......
.##.............
................
................"""
    return glyph(0xD37BE8, rows)(x, y)


def blind_spot_overlay(x, y):
    """What hides the middle of the screen, 128 x 128: black, with a torn edge that thins out."""
    r, t = math.hypot(x - 63.5, y - 63.5), math.atan2(y - 63.5, x - 63.5)
    edge = 56 + 2.5 * math.sin(5 * t + 1) + 2 * math.sin(9 * t) + 1.5 * math.sin(17 * t + 2)
    k = min(1, max(0, (edge - r) / 9))
    return (6, 4, 8, round(255 * k * k * (3 - 2 * k))) if k else T


ITEMS = {
    "scrantonum_ingot": bar(SCRANTONUM, INGOT, (70, 5, 0)), "scrantonum_nugget": bar(SCRANTONUM, NUGGET, (70, 5, 0)),
    "electronum_ingot": bar(ELECTRONUM, INGOT, (40, 0, 0)), "carbon_steel_ingot": bar(STEEL),
    "blurite_ingot": bar(BLURITE_BAR, UPRIGHT), "balance_ingot": solid(WHITE, (8, 1.5), (6, 3), (-6, 3), 7, (20, 30, 60)),
    **{f"{n}_cog": cog(c) for n, c in (("iron", IRON), ("carbon_steel", STEEL), ("scrantonum", SCRANTONUM), ("netherite", NETHERITE), ("balance", WHITE))},
    **{f"{n}_coil": coil(c) for n, c in (("copper", COPPER), ("gold", GOLD), ("electronum", ELECTRONUM))},
    "electronum_battery": battery, "tube_filter": tube_filter,
    "iron_gearbox": boxed(cog(IRON), 0x8A8A8A), "steel_gearbox": boxed(cog(STEEL), IRON),
    "scrantonum_gearbox": boxed(cog(SCRANTONUM), STEEL), "netherite_gearbox": boxed(cog(NETHERITE), STEEL),
    "redstone_jewel": jewel(0xD02418, "round"), "lapis_jewel": jewel(0x2747B0, "square", GOLD), "diamond_jewel": jewel(0x4EDDD2, "kite"),
    "gold_jewel": jewel(GOLD, "square"), "blurite_jewel": jewel(BLURITE_BAR, "tall"), "balance_jewel": jewel(WHITE, "round"), "basic_machine_core": boxed(coil(COPPER), 0x7F7F7F),
    **{f"hyper_compressed_{n}_sheet": sheet(c, t) for n, c, t in (("copper", COPPER, (30, 0, 0)), ("gold", GOLD, (40, 0, 0)), ("iron", 0xDCDCDC, (0, 0, 0)), ("netherite", 0x4A4248, (20, 5, 10)),
        ("electronum", ELECTRONUM, (40, 0, 0)), ("carbon_steel", STEEL, (0, 0, 10)), ("scrantonum", SCRANTONUM, (70, 5, 0)), ("balance", WHITE, (20, 30, 60)))},
}
ITEMS |= {"amnesia_worm": bar(0x8CCBEE, WORM, (0, 10, 40)), "amnesia_worm_essence": essence, "class_f_amnestics": vial(0xA9ADB8, 0xF1EFE6), "class_e_amnestics": vial(0xF08A24, 0xF1EFE6), "creative_amnestics": vial(0xC04AD8, 0xF1EFE6), "cognitohazard_blocker": pills}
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
    "electronum_wire": wire, 
    "obelisk_basalt": obelisk("plain"), "obelisk_basalt_top": obelisk("top"), "obelisk_glyph": obelisk("glyph"),
    "drone_component": innards("plain"), "drone_component_core": innards("core"), "drone_component_conduit": innards("conduit"),
    "deepslate_embedded_drone_shell": embedded(tiles("plain")), "deepslate_embedded_drone_component": embedded(innards("plain")),
    "electronum_block": metal_block(ELECTRONUM), "carbon_steel_block": metal_block(STEEL), "blurite_block": metal_block(BLURITE_BAR), "scrantonum_block": metal_block(SCRANTONUM), "balance_block": metal_block(WHITE),
    "iron_gearbox_frame": gearbox_frame(IRON, 0xB8B8BC, 0x8A8A8A, 0x8A8A8A), "steel_gearbox_frame": gearbox_frame(STEEL, 0x98A0AC, 0x5A606C, ELECTRONUM),
    "alloy_furnace_front": furnace_front(False), "alloy_furnace_front_on": furnace_front(True), "alloy_furnace_side": side_plate(CASE, COPPER), "alloy_furnace_top": casing(CASE, 4, COPPER),
    "crafting_machine_front": machine_front(CYAN), "crafting_machine_top": grid_top,
    "alloy_machine_front": powered_front(False), "alloy_machine_front_on": powered_front(True), "alloy_machine_top": alloy_top,
    "breaking_machine_front": breaker_front,
    "hyper_compression_machine_front": press_front(False), "hyper_compression_machine_front_on": press_front(True), "hyper_compression_machine_top": press_top,
    "material_encoding_machine_front": encoder_front(False), "material_encoding_machine_front_on": encoder_front(True), "material_encoding_machine_top": encoder_top,
    "machine_side": side_plate(CASE, ELECTRONUM), "machine_bottom": casing(CASE, 8),
    "slot_container": container("slot"), "catalog_container": container("catalog"), "barrel_container": container("barrel"), "container_top": container("wood_top"), "barrel_container_top": container("steel_top"),
    "item_tube": tube("glass"), "opaque_item_tube": tube("opaque"), "item_tube_end": tube("end"), "item_tube_extract": tube("extract"), "item_tube_filter": tube("filter"),
}
BLOCKS |= {
    "handiwork_machine_front": handiwork_front(False), "handiwork_machine_front_on": handiwork_front(True), "handiwork_machine_top": handiwork_top,
    "furnace_machine_front": smelter_front(False), "furnace_machine_front_on": smelter_front(True), "furnace_machine_top": smelter_top,
    "placing_machine_front": placer_front, "damage_machine_front": spikes_front,
}
# The data tool is three layers: its body, how many of its eight lights are on, and the core (items/anomalous_data_tool.json, data/DataToolLook).
HANDHELDS = {"data_tool_body": handhelds.data_body, "linking_tool": handhelds.linking(False), "linking_tool_pending": handhelds.linking(True),
    **{f"data_tool_lights_{n}": handhelds.data_lights(n) for n in range(len(handhelds.LIGHTS) + 1)}, **{f"data_tool_core_{n}": handhelds.data_core(n) for n in range(handhelds.STAGES + 1)}}
STILL = ("data_tool_body", "data_tool_lights_0", "data_tool_core_0")


def containment(x, y):
    """A clean white panel with a rounded edge, a gray gasket, a pane of milk glass in the middle and a fastener in each corner."""
    i, j = min(x, 15 - x), min(y, 15 - y)
    d = min(i, j)
    if d == 0: return shade(0xC9D1D8, .82 if x == 15 or y == 15 else 1)
    if (i, j) == (2, 2): return shade(0x8D99A4, 1)
    if d == 4 and not (i == 4 and j == 4): return shade(0xA9B4BD, .9 if x == 4 or y == 4 else 1.15)
    if d > 4: return shade(0xDCEBEF, 1.6 if x + y in (13, 14, 17) else 1.05 if x + y < 15 else .96)
    return shade(0xEEF2F4, 1.5 if x == 1 or y == 1 else .93 if x == 14 or y == 14 else 1)


def armored(x, y):
    """Overlapping plates of dark steel bolted over a Scrantonum core, which shows as a slit cross between them."""
    i, j = min(x, 15 - x), min(y, 15 - y)
    d, far = min(i, j), x == 15 or y == 15
    if d == 0: return shade(0x2B2E36, .8 if far else 1.15)
    if 7 in (i, j): return shade(SCRANTONUM, .62 if d < 3 else .9 if (x + y) % 3 else 1.15, RUST) if d > 1 else shade(0x2B2E36, .7)
    if d == 1 or 6 in (i, j): return shade(0x5C626E, 1.3 if x in (1, 9) or y in (1, 9) else .72)
    if i in (3, 4) and j in (3, 4): return shade(0xA4ABB6, 1.35 if (x % 8, y % 8) in ((3, 3), (4, 3), (3, 4)) else .7)
    return shade(0x4B505B, .88 if noise(x, y, 81) > .75 else 1.08 if noise(x, y, 82) > .8 else 1)


BLOCKS |= {"light_containment_block": containment, "heavy_containment_block": armored}
BLOCKS |= {"drug_machine_front": drug_front(False), "drug_machine_front_on": drug_front(True), "drug_machine_top": drug_top}
BLOCKS |= {f"{n}_glyph": glyph(*g) for n, g in GLYPHS.items()}

# ---- blocks you can see into: textures for the models of tools/gen_paratech_models.py --------------------------------
# A model shows the part of a texture that lies where its box does, so "the middle" below is the middle of the block. Frames y // 16 run under each other.

ORANGE, OBSIDIAN, BOARD, PAPER, TNT = 0xFF8A1E, 0x1D1630, 0x1F6B3E, 0xF1E6CB, 0xB23A2E


def frames(f):
    """An animated texture from f(x, y, frame)."""
    return lambda x, y: f(x, y % 16, y // 16)


def wave(frame, at=0.0): return math.sin(2 * math.pi * (frame / WHEEL_FRAMES + at))


def rim(color, corner, floor=None, tint=(0, 0, 0)):
    """A frame two pixels wide with a block of {@code corner} in each corner, and in the middle what lies on its floor."""
    def px(x, y):
        i, j = min(x, 15 - x), min(y, 15 - y)
        if i < 3 and j < 3: return shade(corner, .62 if 0 in (i, j) else .88 if 2 in (i, j) else 1.4)
        if min(i, j) < 2: return shade(color, .48 if min(i, j) == 0 else (1.25 if y == 1 or x == 1 else .85) * (.9 if noise(x, y, 3) > .8 else 1), tint)
        return floor(x, y) if floor else shade(DARK, 1.16 if (x + y) % 4 == 0 else 1)
    return px


def stone(x, y):
    """Cobbles, for the first generator."""
    n = noise((x + y // 4 * 2) // 4, y // 4, 8)
    return shade(0x7F7F7F, .55 if (x + y // 4 * 2) % 4 == 3 or y % 4 == 3 else .85 + .35 * n)


def winding(x, y, f):
    """Turns of electronum wire; a pulse runs up them, white at its head."""
    behind = (y + f * 8 // WHEEL_FRAMES) % 8
    k = 1.15 if y % 2 == 0 else .62
    return shade(ELECTRONUM, {0: 1.85, 1: 1.3}.get(behind, k)) if behind < 2 else shade(ELECTRONUM, k if x % 5 else k * .85)


def hoop(x, y, f):
    """The same lying down, seen from the side: the pulse runs round."""
    return winding(0, x, f)


def hoop_top(x, y, f):
    """And from above: wound across, whichever way the wire goes there."""
    return winding(0, y if abs(x - 7.5) > abs(y - 7.5) else x, f)


def crystal(color, dull=False):
    """A cut stone: light on its left, dark on its right, and a gleam that passes over it now and then."""
    def px(x, y, f):
        k = {4: 1.3, 5: 1.35, 6: 1.5, 7: 1.15, 8: .92, 9: .74, 10: .6, 11: .6}.get(x, 1) * (1.12 if y < 6 else .82 if y > 10 else 1)
        if (x, y) in ((6, 6), (6, 7), (7, 5)): k = 1.8
        if dull: return shade(color, k * .8 if k < 1.3 else k * .85)
        if 0 <= x + y - 2 * f < 2: k = 1.85
        return shade(color, k)
    return frames(px) if not dull else lambda x, y: px(x, y, 0)


def arcs(x, y, f):
    """Lightning jumping between the coils above and below the crystal, on both sides of it."""
    if not 3 <= y <= 12: return T
    for side in (-1, 1):
        def at(row): return round(7.5 + side * (3.5 + 1.1 * math.sin((row - 3) / 9 * math.pi) + 1.3 * (noise(row // 2, f // 2, 40 + side) - .5)) - .001)
        here, before = at(y), at(max(3, y - 1))
        if min(here, before) <= x <= max(here, before): return shade(WHITE, 1) if noise(y, f // 2, side + 9) > .45 else shade(ELECTRONUM, 1.45)
    return T


def waterwheel(x, y, f):
    """Generator 1: six paddles on a rim. The angle grows from right to down, so it turns clockwise as drawn."""
    dx, dy = x - 7.5, y - 7.5
    r, turn = math.hypot(dx, dy), math.pi / 3 * f / WHEEL_FRAMES                  # six spokes: a sixth of a turn loops
    if r < 1.5: return shade(STEEL, 1.2)
    if r > 6.6 or not (2 <= x <= 13 and 2 <= y <= 13): return T
    arms = [(dx * math.cos(t) + dy * math.sin(t), abs(dx * math.sin(t) - dy * math.cos(t))) for t in (turn + i * math.pi / 3 for i in range(6))]
    if r > 4.5: return shade(ELECTRONUM, 1.4 if dy < 0 else 1.05) if any(out > 0 and off < .95 for out, off in arms) else T
    if r > 3.4: return shade(ELECTRONUM, .95 if dx + dy < 0 else .68)
    return shade(ELECTRONUM, .52) if any(out > 0 and off < .6 for out, off in arms) else T


def weights(f):
    """Generator 2: where the weights are; twice as fast as the first, two arms a loop."""
    turn, out = 2 * math.pi / 3 * f / WHEEL_FRAMES, []
    for i in range(6):
        t = turn + i * math.pi / 3
        r = 4.9 if math.cos(t) > -.2 else 3.2                                     # further out on the falling side
        out.append((8 + r * math.cos(t), 8 + r * math.sin(t), t))
    return out


def overbalanced(x, y, f):
    """Generator 2: Bhaskara's wheel, iron spokes in a rim."""
    dx, dy = x - 7.5, y - 7.5
    r = math.hypot(dx, dy)
    if r < 1.3: return shade(ELECTRONUM, 1.3)
    if 5 < r < 6.1: return shade(IRON, 1.05 if dx + dy < 0 else .7)
    return shade(IRON, .85) if r < 5.3 and any(abs(dx * math.sin(t) - dy * math.cos(t)) < .55 and dx * math.cos(t) + dy * math.sin(t) > 0 for _, _, t in weights(f)) else T


def weight(x, y, f):
    """Its redstone weights, thicker than the wheel."""
    for wx, wy, _ in weights(f):
        u, v = x - round(wx - 1), y - round(wy - 1)
        if u in (0, 1) and v in (0, 1): return shade(REDSTONE, 1.55 if u + v == 0 else 1.15 if u + v == 1 else .85)
    return T


def gear(cx, cy, size, teeth, way, color, start=0.0, hole=0.0):
    """A cog that turns two teeth a loop; with a {@code hole}, only its rim."""
    def px(x, y, f):
        if not (2 <= x <= 13 and 2 <= y <= 13): return T                          # where a frame's bars hide it anyway, and a socket may be
        dx, dy = x - cx, y - cy
        r, t = math.hypot(dx, dy), math.atan2(dy, dx)
        if r > (size if math.cos(teeth * (t - start) - way * 4 * math.pi * f / WHEEL_FRAMES) > .1 else size - 1.2) or r < hole: return T
        if r < 1: return shade(DARK, .8)
        return shade(color, .6) if r < (1.9 if hole == 0 else hole + 1) else shade(color, 1.3 if dx + dy < 0 else .82)
    return px


def sparks(x, y, f):
    """Where the cogs of generator 3 meet."""
    return shade(CYAN, 1.6) if (x, y) in (((7, 7), (9, 6), (5, 10)), ((8, 8), (6, 9), (10, 5)), ((8, 7), (7, 8)))[f // 2 % 3] else T


def orbit(at):
    """Generator 4: a ring with a spark running round it, and a fading tail."""
    def px(x, y, f):
        dx, dy = x - 7.5, y - 7.5
        if not 4.9 < math.hypot(dx, dy) < 6.1: return T
        behind = (f / WHEEL_FRAMES + at - math.atan2(dy, dx) / (2 * math.pi)) % 1
        return shade(WHITE, 1) if behind < .07 else shade(ELECTRONUM, 1.4) if behind < .14 else shade(VIOLET, 1.25 - .85 * behind)
    return px


def core(color, heart=WHITE, dull=False):
    """A glowing lump, brightest in the middle, that swells and fades."""
    def px(x, y, f):
        r = max(abs(x - 7.5), abs(y - 7.5))
        if dull: return shade(color, .55 if r < 2 else .38)
        beat = .16 * wave(f, noise(x, y, 5) * .3)
        return shade(heart if r < 1 else color, (1.5 if r < 2 else 1.15 if r < 3 else .95) + beat)
    return frames(px) if not dull else lambda x, y: px(x, y, 0)


def cradle(f):
    """Generator 5: where each ball's string is tied, and the ball's top left corner. Drawn half a pixel off the middle. No swing reaches the outermost
    pixel, where a cable's socket may be."""
    swing, out = wave(f), []                                                      # below zero the left ball is out, above it the right one
    for i in range(3):
        a = min(0, swing) if i == 0 else max(0, swing) if i == 2 else 0
        out.append((4 + 3 * i, 3 + 3 * i + round(2.2 * a), 7 if abs(a) > .6 else 8))
    return out


def balls(x, y, f):
    for _, bx, by in cradle(f):
        if 0 <= x - bx < 3 and 0 <= y - by < 3: return shade(COPPER, ((1.35, 1.2, .95), (1.2, 1.7 if x - bx == 0 else 1.05, .8), (.95, .8, .6))[y - by][x - bx])
    return T


def clicks(x, y, f):
    """The spark where a ball comes home."""
    return shade(CYAN, 1.5) if f in (0, 1) and (x, y) in ((9, 6), (8, 5), (10, 5)) or f in (6, 7) and (x, y) in ((6, 6), (5, 5), (7, 5)) else T


def strings(x, y, f):
    for top, bx, by in cradle(f):
        if 2 <= y < by and round(top + (bx + 1 - top) * (y - 2) / (by - 2)) == x: return shade(WHITE, .9)
    return T


# Lines on the circuit boards of generator 6: corner points, from where a signal starts to where it ends.
LINES = [[(5, 7), (3, 7), (3, 2), (6, 2)], [(7, 5), (7, 3), (12, 3), (12, 5)], [(10, 8), (13, 8), (13, 13), (9, 13)], [(8, 10), (8, 12), (2, 12), (2, 9)]]


def board(x, y, f):
    """Signals running along the lines of a circuit board, a bright head and a fading tail, round and round with nothing driving them."""
    for n, line in enumerate(LINES):
        path = [line[0]]
        for (x1, y1), (x2, y2) in zip(line, line[1:]):
            for i in range(max(abs(x2 - x1), abs(y2 - y1))): path.append((path[-1][0] + (x2 > x1) - (x2 < x1), path[-1][1] + (y2 > y1) - (y2 < y1)))
        if (x, y) not in path: continue
        behind = (f + n * 5 - path.index((x, y))) % WHEEL_FRAMES
        return shade(WHITE, 1) if behind == 0 else shade(CYAN, 1.5 - .25 * behind) if behind < 4 else shade(GOLD, .9)
    if (x, y) in ((5, 5), (10, 10), (4, 10), (10, 5)): return shade(REDSTONE if (f // 3 + x) % 2 else GREEN, 1.3)      # lamps
    return shade(BOARD, .85 if noise(x, y, 77) > .75 else 1.1)


def chip(x, y, f):
    """Its processor: a dark case, contacts round the edge, and lit cells."""
    e = min(x - 5, y - 5, 10 - x, 10 - y)
    if e <= 0: return shade(DARK, 1.35 if x == 5 or y == 5 else .9)
    return shade(CYAN, .75 + .8 * (.5 + .5 * wave(f, (x * 3 + y * 5) % 4 / 4)))


def blast(out):
    """Generator 7: one explosion a loop, in two shells, the second a little later and torn more. The fire opens up, turns to smoke and is gone before the next spark."""
    def px(x, y, f):
        g = f - out
        r, n = max(abs(x - 7.5), abs(y - 7.5)), noise(x, y, 31 + f // 2)
        if not 1 <= g < 9 or n < (0, 0, .1, .22, .4, .55, .66, .78, .88)[g] + .12 * out * (r > 3): return T
        if g < 2: return shade(0xFFF3B0 if r < 2.5 or n > .5 else ELECTRONUM, 1.15)
        if g < 5: return shade(0xFFF3B0 if n > .96 - .08 * (5 - g) else ELECTRONUM if n > .62 else ORANGE if n > .38 else 0xC8401A, 1.1)
        return shade(ORANGE if g == 5 and n > .85 else 0x8C8782, .75 + .5 * noise(x // 2, y // 2, 33))
    return px


def spark(x, y, f):
    """What is in the middle of it: the spark that sets it off, and then its white heart."""
    r = max(abs(x - 7.5), abs(y - 7.5))
    if f in (9, 10, 11): return shade(REDSTONE if f < 11 else 0xFFF3B0, 1.3) if r < f - 8 else T
    return shade(WHITE, 1) if f < 3 else T


def shock(x, y, f):
    """The ring it drives out."""
    r = math.hypot(x - 7.5, y - 7.5)
    return shade(WHITE if f < 4 else 0xB9B4AE, 1) if 1 < f < 6 and abs(r - (2.9 + 1.0 * (f - 1))) < .55 and r < 6.4 and noise(x, y, f) > .06 * f else T


def charge(x, y, f):
    """The two plates it goes off between: sticks of dynamite round the edge, and steel that glows from the last one."""
    if y in (2, 3, 12, 13): return shade(PAPER, .95 if x % 2 else .8) if y in (3, 12) and 6 <= x <= 9 else shade(0xC4352A, 1.2 if x % 2 else .72)
    r = max(abs(x - 7.5), abs(y - 7.5))
    if r > 2: return shade(0xC4352A, .8)
    return shade((0xFFF3B0, ELECTRONUM, ORANGE, ORANGE, 0xC8401A, 0x8A3018, 0x5A2A20, 0x40302E)[f] if f < 8 else 0x332E32, 1 + .2 * noise(x, y, 34))


HEAT = (0x3A2226, 0x6E1F1A, 0xB8321A, 0xF0641C, 0xFFA62E, 0xFFDF6A, 0xFFF8D8)


def heat(k): return shade(HEAT[max(0, min(6, int(7 * k)))], 1)


def furnace_heart(x, y, f):
    """Generator 8: a lump of stuff too hot to have a color, with darker clots drifting over it."""
    t = 2 * math.pi * f / WHEEL_FRAMES
    return heat(.8 + .16 * math.sin(1.1 * x + .7 * y + t) + .14 * math.sin(1.3 * y - .9 * x - t) + .1 * noise(x, y, 35))


def element(x, y, f):
    """Its heating elements: heat climbs them in waves, from dull red to yellow."""
    k = .5 + .5 * math.sin(2 * math.pi * ((y - 2) / 12 + f / WHEEL_FRAMES))
    return heat(.2 + .62 * k - (.1 if x in (4, 12) else 0)) if y % 3 else shade(NETHERITE, .7)


def haze(x, y, f):
    """Hot air and sparks going up on both sides of it."""
    for i, (at, start) in enumerate(((3, 0), (4, 5), (11, 8), (11, 2))):
        row = (start - f) % 12 + 2
        if x == at + (1 if noise(row // 2, i, 36) > .6 else 0) and 0 <= (y - row) % 12 < 3: return heat(.86 - .17 * ((y - row) % 12))
    return T


def slag(x, y, f):
    """Lava under it, crusted over and torn open."""
    t = 2 * math.pi * f / WHEEL_FRAMES
    k = .5 + .28 * math.sin(.9 * x + math.sin(.8 * y) * 1.6 + t) + .24 * math.sin(.8 * y - .5 * x + 2 * math.sin(t))
    return heat(.16 + .1 * noise(x, y, 37)) if k < .42 else heat(.35 + .5 * k)


def cell(x, y, f):
    """The battery bank's cells: steel caps, and light rising through electronum."""
    column = x - 2 if x < 8 else x - 9                                            # five wide, two side by side
    side = {0: 1.2, 3: .85, 4: .65}.get(column, 1)
    if y in (1, 2, 13, 14): return shade(STEEL, side * (1.25 if y in (1, 13) else .8))
    lit = (y + f * 8 // WHEEL_FRAMES) % 8
    return shade(ELECTRONUM, 1.75 if lit == 0 else 1.4 if lit == 1 else side * (1 if lit < 5 else .85))


CARBON = 0x4C535F


def cell_2(x, y, f):
    """The second bank's: slimmer, four short ones on top of each other between rings of carbon steel, each a beat behind the one below."""
    side = {2: 1.2, 4: .88, 5: .68, 10: 1.2, 12: .88, 13: .68}.get(x, 1)
    row = (y - 1) % 4
    if row == 3 or y in (0, 1, 14, 15): return shade(CARBON, side * (1.35 if row == 3 else 1))
    behind = (f * 8 // WHEEL_FRAMES + (y - 1) // 4 * 2) % 8
    return shade(ELECTRONUM, side * {0: 1.7, 1: 1.45, 2: 1.2}.get(behind, .92 if row == 1 else .8))


CREATIVE = 0xC04AD8


def endless(x, y, f):
    """The creative generator: a light running round a figure eight, in the purple of blocks nobody is meant to have."""
    near, i = min((math.hypot(x - 7.5 - 5 * math.sin(a), y - 7.5 - 3.9 * math.sin(2 * a)), i) for i, a in enumerate(2 * math.pi * i / 96 for i in range(96)))
    behind = (f / WHEEL_FRAMES - i / 96) % 1                                      # how long ago the light was here
    return T if near > .85 else shade(WHITE, 1) if behind < .12 else shade(CREATIVE, 1.75 - 1.1 * behind)


def obsidian(rune=None, ink=BLURITE):
    """Obsidian, cracked with violet; {@code rune} says where something is let into it."""
    def px(x, y):
        if rune and rune(x, y): return shade(ink, 1.15 if (x + y) % 3 else 1.4)
        n = noise(x // 2, y, 71)
        return shade(0x3B2754, 1.15) if n > .88 else shade(OBSIDIAN, .75 + .55 * n)
    return px


def star(x, y):
    """A star of four points in a ring."""
    dx, dy = abs(x - 7.5), abs(y - 7.5)
    return dx * dy < 2.4 and dx + dy < 7 or 5.2 < math.hypot(dx, dy) < 6.2


def flare(x, y, f):
    """The light of a running Thaumaturgy Experiment: long rays up, down and across, short ones between."""
    dx, dy = abs(x - 7.5), abs(y - 7.5)
    reach = 7 + wave(f) * 1.1
    if dx < 1 and dy < reach or dy < 1 and dx < reach - 1.5: return shade(WHITE if dx + dy < 4.5 else 0x9CC8FF, 1.1)
    return shade(0x7FB4FF, 1.2) if abs(dx - dy) < 1 and dx < 3.6 + wave(f, .5) else T


def pages(x, y):
    """The side of a stack of books: bindings of several colors, and paper between."""
    row = y % 3
    if row == 2: return shade(PAPER, .8 if x % 2 else 1)
    return shade((0x7A3030, 0x2F5A3A, 0x33457F, 0x8A6A2A)[y // 3 % 4], 1.2 if row == 0 else .8)


def fractured(on):
    """The second experiment's shell: blurite plates that can't hold what is inside; orange light shows in the cracks."""
    def px(x, y, f):
        if (x * 3 + y * 5 + (x * y) % 4) % 9 < 2: return shade(ORANGE, 1.4 + .35 * wave(f, noise(x, y, 3)) if on else .7)
        e = min(x, y, 15 - x, 15 - y)
        return shade(BLURITE, .42 if e == 0 else 1.05 if e == 1 else .5 + .3 * noise(x, y, 71))
    return frames(px) if on else lambda x, y: px(x, y, 0)


def blaze(on):
    """Tongues of orange licking out of the spark, further when it is about to go."""
    def px(x, y, f):
        dx, dy = x - 7.5, y - 7.5
        r, t = math.hypot(dx, dy), math.atan2(dy, dx)
        reach = (6.2 if on else 4.4) + (1.3 if on else .8) * math.sin(5 * t + 2 * math.pi * f / WHEEL_FRAMES) + .6 * math.sin(3 * t - 4 * math.pi * f / WHEEL_FRAMES)
        return T if r > reach or r < 2 else shade(ELECTRONUM if on and r < reach - 2 else ORANGE, 1.35 if r < reach - 1 else .95)
    return px


EYE = {5: "..####..", 6: ".#....#.", 7: "#..##..#", 8: "#..##..#", 9: ".#....#.", 10: "..####.."}


def eye(on):
    """A glyph with an open eye, on slate that hangs in the air. At work it burns, and some of it is missing at any moment."""
    def px(x, y, f):
        if not (4 <= x <= 11 and EYE.get(y, "........")[x - 4] == "#"): return shade(0x24222E, .85 + .35 * noise(x, y, 61))
        return shade(ORANGE, 1.8 if noise(x, y, f // 2 * 7) > .8 else 1.25) if on else shade(0x9A9AA2, .9 + .25 * noise(x, y, 61))
    return frames(px) if on else lambda x, y: px(x, y, 0)


def ink(on):
    """A round well let into a slate desk."""
    def px(x, y, f):
        r = math.hypot(x - 7.5, y - 7.5)
        if r < 3.6: return shade(ORANGE, 1.1 + .4 * wave(f, r / 5)) if on else shade(0x100E18, 1.6 if x + y == 13 else 1)
        if r < 4.7: return shade(STEEL, 1.25 if x + y < 15 else .7)
        e = min(x, y, 15 - x, 15 - y)
        if e == 0: return shade(BLURITE, .5)
        if e == 1: return shade(BLURITE, 1.2 if x == 1 or y == 1 else .8)
        return shade(0x24222E, .85 + .35 * noise(x, y, 60))
    return frames(px) if on else lambda x, y: px(x, y, 0)


def bars(x, y):
    """The spawner generator's cage: a grid that runs on from block to block."""
    return shade(STEEL, 1.15 if x == 5 or y == 5 else .8) if x in (5, 10) or y in (5, 10) else T


def beam(across):
    """The cage's frame, the same all along, so it can run on through any number of blocks."""
    return shade(STEEL, {0: .6, 1: 1.2, 14: .9, 15: .5}.get(across, .8))


def ember(on):
    """What the cage holds: drone metal, on fire while it stands in a spawner's space."""
    def px(x, y, f):
        n = noise(x, (y + f * 2) % 24 if on else y, 13)
        if on: return shade(0xFF6A3A, 1.6 if n > .7 else 1.15) if n > .3 else shade(0xA02A14, 1)
        return shade(SCRANTONUM, 1.15 if n > .7 else .85 if n > .3 else .6, RUST)
    return frames(px) if on else lambda x, y: px(x, y, 0)


def grid(x, y):
    """The 3 by 3 the reconstitution machines work on."""
    if 3 <= x <= 12 and 3 <= y <= 12:
        if x % 3 == 0 or y % 3 == 0: return shade(STEEL, 1.2 if x in (3, 12) or y in (3, 12) else .85)
        return shade(VIOLET, .42 if (x + y) % 2 else .5)
    return casing(0xA9AFB8, 6, COPPER)(x, y)


def rebuilt(x, y, f):
    """Something being put together out of light, a layer at a time, and never finished."""
    if not (5 <= x <= 10 and 5 <= y <= 10): return T
    layer, edge = 10 - y, x in (5, 10) or y in (5, 10)
    scan = f * 8 // WHEEL_FRAMES
    if layer == scan % 8: return shade(WHITE, 1)
    return shade(VIOLET, 1.5) if edge else shade(VIOLET, 1.1) if (x + y) % 2 == 0 and layer < scan else T


def well(on):
    """The processing experiment's core: dark, then a spark, then an eye of data."""
    def px(x, y, f):
        r = max(abs(x - 7.5), abs(y - 7.5))
        if on == "source": return shade(WHITE if r < 1 else GREEN, 1.3 + .3 * wave(f, r / 6))
        if on == "working": return shade(ORANGE if r < 2 else 0x7A2410, 1.2 + .3 * wave(f, noise(x, y, 2)))
        return shade(GREEN, .5 if r < 2 else .32) if on == "dormant" else shade(DARK, 1.5 if r > 2 else 1)
    return frames(px) if on in ("source", "working") else lambda x, y: px(x, y, 0)


def cogs(way):
    """Its two rings of teeth, before and behind the core, which turn against each other."""
    return frames(gear(7.5, 7.5, 6.3, 8, way, SCRANTONUM if way > 0 else IRON, hole=3.6))


OAK = 0x9A7848


def rings(x, y):
    """The gateway: a log's end, seen from above."""
    r = max(abs(x - 7.5), abs(y - 7.5))
    return shade(0x5A4326, .8 if noise(x, y, 3) > .5 else 1) if r > 7 else shade(OAK, 1.1 if int(r + noise(x // 2, y // 2, 4)) % 2 else .88)


def bark(x, y):
    """Its side: bark, with runes cut into it."""
    if y in (11, 12) and x % 5 in (1, 3) or y == 13 and x % 5 == 2: return shade(0x59C28A, 1.15)
    return shade(0x6B5030, 1.12 if noise(x, y // 4, 6) > .6 else .74 if noise(x, y // 3, 2) > .7 else .92)


def portal(x, y, f):
    """What is in the middle of it: green light going round and down."""
    dx, dy = x - 7.5, y - 7.5
    r, t = math.hypot(dx, dy), math.atan2(dy, dx)
    arm = math.sin(2 * t + r * 1.1 - 2 * math.pi * f / WHEEL_FRAMES)
    return shade(WHITE if r < 1.2 else 0x59E2A0, 1.3 if arm > .5 else .8 if arm > -.3 else .42)


def port(color, corner):
    """A socket: what a cable, a tube or another machine meets. Its rim, ten pixels wide, shows round the end of a tube, and one of eight round a cable;
    the arms that hold it are in the frame's color. Its other sides are drawn with the frame's own texture."""
    def px(x, y):
        r = int(max(abs(x - 7.5), abs(y - 7.5)))
        if r > 4: return shade(color, 1.2 if 7 in (x, y) else .7) if x in (7, 8) or y in (7, 8) else T
        lit = x + y < 15
        if r == 4: return shade(corner, 1.3 if lit else .75)
        if r == 3: return shade(DARK, 1.2) if abs(x - 7.5) == abs(y - 7.5) else shade(corner, 1.05 if lit else .6)
        return shade(DARK, 1.1) if r == 2 else shade(ELECTRONUM, 1.3 if lit else .9)
    return px


def pipe(x, y):
    """What a tube's items go on through: the tube's gray, with a lit seam."""
    return shade(CYAN, 1.35) if x in (7, 8) or y in (7, 8) else shade(0x737A86, 1.3 if x in (6, 5) or y in (6, 5) else .8)


def contact(x, y):
    """A copper block with the marks of a chisel, for copper dust to run up to."""
    return shade(0xC0703E, (1.25 if x % 3 == 0 else .72 if x % 3 == 2 else 1) * (1.15 if y % 5 == 0 else .95 if noise(x, y, 21) > .7 else 1))


# ---- the second processing experiment, what it makes, and the hull its structure shows once it is built ----------------

VERDIGRIS, BRASS, BRONZE = 0x58B394, 0xD0A040, 0x8C5A30
GUESSES = (0x2A2A2E, 0xE0734B, 0xD8D8D8, 0xF9D849, 0x2FD566, 0xC21807, 0x2352B8, 0x62E8E0, 0x574F55, 0xEDE6DC, 0xFFEE4A, 0x565C68)


def guess(on):
    """The block in the middle of it, which can't settle on what it is: a dull lump, then a glowing one, then one of a dozen after another."""
    def px(x, y, f):
        edge = x in (5, 10) or y in (5, 10)
        if on == "charged":
            color = GUESSES[f]
            if noise(x, y + 3 * f, 51) > .82: color = GUESSES[(f + 1) % len(GUESSES)]     # the next one shows through already
            return shade(color, 1.35 if edge else 1.12 if noise(x, y, 52) > .6 else .95)
        if on == "formed": return shade(ORANGE if edge else 0xB5501C, 1.15 + .2 * wave(f, noise(x, y, 53)))
        return shade(0x6E625C, (1.15 if edge else .85) * (.8 if noise(x, y, 54) > .7 else 1))
    return frames(px) if on else lambda x, y: px(x, y, 0)


def loop(on):
    """The copper loops round it, with a pulse running through them once there is power."""
    def px(x, y, f):
        turn = 1.15 if x % 2 == 0 else .7
        behind = (x + f * 8 // WHEEL_FRAMES) % 8
        return shade(GREEN, 1.6 - .25 * behind) if on and behind < 2 else shade(COPPER, turn * (1 if y % 4 else .9))
    return frames(px) if on else lambda x, y: px(x, y, 0)


SHARDS = ((2, 2, STEEL, 1), (8, 1, 0xA6522F, .9), (13, 4, 0x8C929C, 1), (5, 7, 0x4B505B, 1.1), (11, 9, STEEL, .85), (1, 11, 0xB9BDC4, .8), (7, 13, 0x3E434E, 1.2), (14, 14, 0xA6522F, .7))


def scrap(x, y, f):
    """Encoded Scrap: torn plates pressed into a block, and a picture of it that won't hold still: rows slip, and bits of data crawl over the plates."""
    calm = f % 5 in (1, 2, 3)
    n = noise(y // 2 * 3 + 1, f * 5 + 7, 17)
    slip = (0 if calm else 2) if n > .72 else (0 if calm else -3) if n < .2 else 0
    at = (x - slip) % 16
    far = sorted((math.hypot((at - a + 8) % 16 - 8, (y - b + 8) % 16 - 8), color, k) for a, b, color, k in SHARDS)
    if slip and x in (3, 12): return (*rgb(CYAN if slip > 0 else 0xFF3FA4), 255)
    if noise(x // 2 + 3, y, 61) > .86 and noise(x // 2, y + 5 * (f // 2), 62) > .45: return shade(GREEN, 1.15 if x % 2 else .75)
    if far[1][0] - far[0][0] < .9: return shade(DARK, .9)
    return shade(far[0][1], far[0][2] * (1.25 if (at + y) % 7 == 0 else .88 if noise(at, y, 63) > .75 else 1))


def clockwork(x, y, f):
    """Mekhanite: brass wheels that turn each other, from one block on into the next, over something red hot."""
    def wheel(cx, cy, way, color, start):
        dx, dy = (x + .5 - cx + 8) % 16 - 8, (y + .5 - cy + 8) % 16 - 8
        r, t = math.hypot(dx, dy), math.atan2(dy, dx)
        if r > (6.2 if math.cos(8 * (t - start) - way * 4 * math.pi * f / WHEEL_FRAMES) > 0 else 4.8): return None
        if r < 1.2: return shade(0xFF5A2A, 1.35 + .2 * wave(f))
        if r < 2.2: return shade(color, .55)
        if r < 3.9 and math.cos(4 * (t - start) - way * 2 * math.pi * f / WHEEL_FRAMES) > .35: return None   # between the spokes
        return shade(color, (1.3 if color == BRASS else 1.1) if dx + dy < -2 else .7 if dx + dy > 2.5 else 1)
    return wheel(8, 8, 1, BRASS, 0) or wheel(0, 0, -1, BRONZE, math.pi / 8) or shade(0x8E2410, .36 + .1 * noise(x, y, 64) + .08 * wave(f, (x + y) / 16))


HULL = 48


def hull_plate(way):
    """What lies under everything on one side of the finished structure, three blocks square: steel plates, and in the middle a dark well for the gears or, on the side with the opening, more steel."""
    def px(x, y):
        dx, dy = x - 23.5, y - 23.5
        r = math.hypot(dx, dy)
        if r < 13.6 and way == "gears":
            if r > 12.4: return shade(STEEL, .5)
            return shade(DARK, .75 + .35 * (r / 13) if (x + y) % 4 else 1.02)
        if 18 <= r < 20: return shade(DARK, .8)
        if x % 12 == 0 or y % 12 == 0: return shade(CASE, .5)
        if x % 12 == 1 or y % 12 == 1: return shade(CASE, 1.12)
        return shade(CASE, .82 if noise(x, y, 74) > .8 else .68 if r < 14 else .95)
    return px


def worn_copper(x, y, edge=False):
    """Copper that has stood outdoors: green in the hollows, bright where hands and boots go."""
    green = noise(x // 3, y // 2, 72) * .6 + noise(x, y, 75) * .4
    if edge: return shade(COPPER, 1.3 if green < .7 else 1.1)
    return shade(VERDIGRIS, .8 + .25 * noise(x, y, 71)) if green > .74 else shade(COPPER, .8 if noise(x, y, 73) > .84 else .97)


def brace(x, y):
    """A cast corner: light along its rim, a groove inside that, worn in the middle."""
    d = min(x, y, 13 - x, 13 - y)
    if d < 0: return worn_copper(x, y)
    return shade(COPPER, (1.35 if x == 0 or y == 0 else .6)) if d == 0 else shade(0x9A4526, .8) if d == 2 and 2 < x + y < 24 else worn_copper(x, y)


def beam_bar(x, y):
    """Along an edge: a rim, two bands and a groove."""
    return shade(COPPER, 1.3) if y == 0 else shade(0x9A4526, .85) if y == 3 else shade(COPPER, .62) if x % 16 in (0,) and y < 6 else worn_copper(x, y)


def windings(x, y):
    """Thick wire wound across the coil, round on top: y runs from the outside of the ring to the inside."""
    k = (.7, 1.0, 1.24, 1.06)[x % 4]
    return shade(COPPER, k * (.9 if y in (0, 4) else 1.06 if y == 2 else 1)) if y < 5 else shade(COPPER, k * .62)


def bolt_head(x, y): return shade(0xC9AC88, (1.3, .95, .8, .55)[min(x, 1) + min(y, 1) if x + y < 3 else 3])


def clamp(x, y):
    """Forged steel that holds the coil down, with a bright edge."""
    return shade(STEEL, 1.4) if x == 0 else shade(STEEL, .6) if x == 2 or y % 7 == 6 else shade(STEEL, 1.05 if noise(x, y, 76) < .8 else .85)


def cogwheel(size, teeth, color, spokes, tooth):
    """A gear seen from the front, in a picture 32 pixels square, with a hole for its square axle. Lit the same all round, as it turns."""
    def px(x, y):
        dx, dy = x - 15.5, y - 15.5
        r, t = math.hypot(dx, dy), math.atan2(dy, dx)
        if max(abs(dx), abs(dy)) < 2: return T
        if r > (size if math.cos(teeth * t) > -.05 else size - tooth): return T
        if spokes and 4.6 < r < size - tooth - 2.2 and math.cos(spokes * t) < .35: return T
        if r > size - tooth: return shade(color, 1.42 if r < size - .8 else 1.15)
        if r > size - tooth - 1: return shade(color, .7)
        return shade(color, 1.3 if 3 < r < 4 else .8 if r < 3 else 1.08 if noise(x, y, 77) < .8 else .92)
    return px


def frame_bar(x, y):
    """The deep frame round the opening: dark steel with a bright lip to the inside (down)."""
    return shade(STEEL, 1.5) if y else shade(DARK, 1.1) if x % 8 == 7 else shade(CASE, 1.05)


def lining(x, y):
    """The walls of the opening, ribbed; y runs inward."""
    return shade(STEEL, .95) if y % 5 == 0 else shade(DARK, 1.18 if y % 5 == 1 or noise(x, y, 78) > .85 else 1.05)


def feed(x, y):
    """Round the hole for the power: arrows of electronum that point to it (down)."""
    d, v = abs((x % 8) - 3.5), 3 - y % 4
    return shade(ELECTRONUM, 1.25 if v == int(d) else .85) if v in (int(d), int(d) + 1) and d < 3 else shade(DARK, 1.15)


HULLS = {"processing_hull_plate": (hull_plate("gears"), HULL), "processing_hull_plate_open": (hull_plate("open"), HULL),
    "processing_hull_gear": (cogwheel(11.6, 12, 0xA9B0BA, 5, 2.4), 32), "processing_hull_pinion": (cogwheel(6.8, 8, BRASS, 0, 1.7), 32)}
BLOCKS |= {"processing_hull_brace": brace, "processing_hull_beam": beam_bar, "processing_hull_coil": windings, "processing_hull_bolt": bolt_head, "processing_hull_clamp": clamp,
    "processing_hull_copper": worn_copper, "processing_hull_frame": frame_bar, "processing_hull_lining": lining, "processing_hull_feed": feed, "processing_hull_light": lambda x, y: (255, 255, 255, 255)}


# ---- the Iron Heart: its frames, its core, and the hull over the finished one (five blocks square) ----

CAST, ROT = 0x84878C, (0x8E4A22, 0xB5622C, 0x6B3418, 0xC98243)
HEART_TEETH, HEART_PITCH = (20, 8), (20, 8)   # of the great gear and the small ones; pitch radius in pixels


def sheet_frame(rusted):
    """Thin sheets folded into a frame: a rim, two crossed braces with a plate where they meet, and shallow panels between."""
    def clean(x, y):
        i, j = min(x, 15 - x), min(y, 15 - y)
        d, far = min(i, j), x == 15 or y == 15
        if d == 0: return shade(IRON, .62 if far else 1.08)
        if (i, j) == (1, 1): return shade(IRON, .5)
        if d == 1: return shade(IRON, 1.2 if x == 1 or y == 1 else .84)
        if d == 2: return shade(IRON, .55 if x == 2 or y == 2 else .74)
        if max(abs(x - 7.5), abs(y - 7.5)) < 2: return shade(IRON, .6 if (x, y) in ((7, 7), (8, 8), (7, 8), (8, 7)) else 1.15 if x + y < 15 else .8)
        for k in (x - y, x + y - 15):
            if k in (0, 1): return shade(IRON, 1.16 if k == 0 else .78)
        return shade(0x9A9DA3, .86 if noise(x, y, 91) > .7 else .95)
    def px(x, y):
        light = sum(clean(x, y)[:3]) / 3 / 208
        n = .7 * noise(x // 3, y // 3, 92) + .3 * noise(x, y, 93)
        if n < .2: return shade(0xA39A92, light)                                             # a little of the metal is left
        return shade(ROT[2] if n > .78 else ROT[1] if n < .42 else ROT[0], (.5 + .72 * light) * (1.25 if noise(x, y, 90) > .9 else 1))
    return px if rusted else clean


def cast(x, y, seed=94, color=CAST):
    """Cast iron: grainy, with a few pits."""
    n = noise(x, y, seed)
    return shade(color, .7 if n > .93 else .9 if n > .7 else 1.07 if n < .12 else 1)


def heart_plate(x, y):
    """One side of it: riveted plates, a deep well for the great gear and four for the small ones."""
    dx, dy = x - 39.5, y - 39.5
    r, q = math.hypot(dx, dy), math.hypot(abs(dx) - 19.8, abs(dy) - 19.8)
    if r < 23 or q < 10.6:
        if (r > 21.8 or r >= 23) and q > 9.4: return shade(CAST, .42)
        return shade(DARK, .62 if (x + y) % 4 else .8)
    if r < 24 or q < 11.6: return shade(CAST, 1.2 if dx + dy < 0 else .74)
    u, v = (x + 8) % 16, (y + 8) % 16
    if u == 0 or v == 0: return shade(CAST, .48)
    if u == 1 or v == 1: return shade(CAST, .98)
    if u in (3, 13) and v in (3, 13): return shade(IRON, 1.05)
    return cast(x, y, 95, 0x686B71)


def heart_brace(x, y):
    d = min(x, y, 13 - x, 13 - y)
    return cast(x, y) if d < 0 else shade(CAST, 1.45 if x == 0 or y == 0 else .58) if d == 0 else shade(CAST, .7) if d == 2 and 2 < x + y < 24 else cast(x, y)


def heart_beam(x, y): return shade(CAST, 1.4) if y == 0 else shade(CAST, .6) if y == 3 else shade(IRON, 1.1) if x % 8 == 4 and y == 2 else shade(CAST, .66) if x % 16 == 0 else cast(x, y, 96)


def heart_gear(size, teeth, n, tooth, hole, spokes, color):
    """Seen from the front, in a picture n pixels square: open in the middle up to {@code hole}, with holes between its spokes."""
    m = (n - 1) / 2
    def px(x, y):
        dx, dy = x - m, y - m
        r, t = math.hypot(dx, dy), math.atan2(dy, dx)
        if r < hole or r > (size if math.cos(teeth * t) > -.02 else size - tooth): return T
        if spokes and 6.4 < r < size - tooth - 3 and math.cos(spokes * t) < .5: return T
        if r > size - tooth: return shade(color, 1.35 if r < size - .9 else 1.12)
        if r > size - tooth - 1: return shade(color, .66)
        if r < hole + 1: return shade(color, 1.3)
        return shade(color, 1.28 if 4.5 < r < 5.6 else .78 if r < 4.5 else 1.02 if noise(x, y, 97) < .8 else .88)
    return px


def heart_glow(x, y):
    """What shines behind the great gear, to be tinted: brightest in the middle."""
    k = max(.1, 1 - math.hypot(x - 15.5, y - 15.5) / 17)
    return (*[min(255, int(255 * (k ** .8) * (.9 + .2 * noise(x, y, 98))))] * 3, 255)


def heart_flesh(x, y):
    """The heart itself: dark red iron, with seams that glow, in the shape everyone knows."""
    dx, dy = (x - 15.5) / 6.6, (16 - y) / 6.4
    if (dx * dx + dy * dy - 1) ** 3 - dx * dx * dy ** 3 > 0: return T
    u, v = x - 15.5, y - 15.5
    if abs(u + .35 * v - 1) < .55 or abs(v - .3 * u + 2) < .5 and u < 1: return shade(0xFF7A2E, 1.15)
    return shade(0xB3201C, 1.5 if (x, y) in ((11, 11), (12, 11), (11, 12)) else 1.2 if u + v < -5 else .66 if u + v > 4 or noise(x, y, 99) > .82 else .95)


HULLS |= {"iron_heart_plate": (heart_plate, 80), "iron_heart_gear": (heart_gear(21.5, 20, 48, 3, 0, 6, 0xA8ABB2), 48), "iron_heart_ring": (heart_gear(21.5, 20, 48, 3, 14.6, 0, 0xA8ABB2), 48),
    "iron_heart_pinion": (heart_gear(9.4, 8, 32, 2.8, 0, 0, 0xC2A878), 32), "iron_heart_glow": (heart_glow, 32), "iron_heart_flesh": (heart_flesh, 32)}
BLOCKS |= {"iron_sheet_frame": sheet_frame(False), "iron_sheet_frame_rusted": sheet_frame(True), "iron_heart_brace": heart_brace, "iron_heart_beam": heart_beam, "iron_heart_cast": cast,
    "iron_heart_bolt": lambda x, y: shade(IRON, (1.15, .9, .74, .5)[min(x, 1) + min(y, 1) if x + y < 3 else 3]), "iron_heart_core_frame": rim(CAST, IRON, lambda x, y: shade(DARK, .7 if (x + y) % 4 else .95))}

PORTS = {"item_bridge": (CASE, GOLD), "power_bridge": (0xC9B23C, BLURITE_BAR), "perpetual_motion_generator_1": (0x7F7F7F, ELECTRONUM), "perpetual_motion_generator_2": (STEEL, REDSTONE),
    "perpetual_motion_generator_3": (GOLD, REDSTONE), "perpetual_motion_generator_4": (0x4A4650, SCRANTONUM), "perpetual_motion_generator_5": (0xB8BCC4, COPPER), "perpetual_motion_generator_6": (SCRANTONUM, ELECTRONUM),
    "perpetual_motion_generator_7": (TNT, STEEL), "perpetual_motion_generator_8": (NETHERITE, ORANGE),
    "electronum_battery_bank": (STEEL, ELECTRONUM), "electronum_battery_bank_2": (CARBON, ELECTRONUM), "creative_generator": (CREATIVE, WHITE), "processing_experiment": (0xB8BCC4, ELECTRONUM), "processing_experiment_2": (COPPER, VERDIGRIS), "spawner_generator": (STEEL, ELECTRONUM),
    "gateway_experiment": (OAK, BLURITE_BAR), "thaumaturgy_experiment_2": (STEEL, BLURITE), "reconstitution_machine": (CASE, VIOLET)}

# Frames and other parts that keep still.
BLOCKS |= {
    "item_bridge_frame": rim(CASE, GOLD), "power_bridge_frame": rim(0xC9B23C, BLURITE_BAR), "perpetual_motion_generator_1_frame": stone,
    "perpetual_motion_generator_2_frame": rim(STEEL, REDSTONE), "perpetual_motion_generator_3_frame": rim(GOLD, REDSTONE), "perpetual_motion_generator_4_frame": rim(0x4A4650, SCRANTONUM),
    "perpetual_motion_generator_5_frame": rim(0xB8BCC4, COPPER), "perpetual_motion_generator_6_frame": rim(SCRANTONUM, ELECTRONUM, tint=RUST), "perpetual_motion_generator_7_frame": rim(TNT, STEEL),
    "perpetual_motion_generator_8_frame": rim(NETHERITE, ORANGE), "electronum_battery_bank_frame": rim(STEEL, ELECTRONUM), "electronum_battery_bank_2_frame": rim(CARBON, ELECTRONUM),
    "creative_generator_frame": rim(CREATIVE, WHITE), "processing_experiment_frame": rim(0xB8BCC4, ELECTRONUM), "spawner_generator_frame": rim(STEEL, ELECTRONUM),
    "steel": lambda x, y: shade(STEEL, 1.22 if noise(x, y, 14) > .82 else .82 if noise(x, y, 15) > .85 else 1), "obsidian": obsidian(), "thaumaturgy_experiment_star": obsidian(star, 0x2C4FA8), "thaumaturgy_experiment_books": pages,
    "thaumaturgy_experiment_crystal": crystal(0x4ECCE4, dull=True), "thaumaturgy_experiment_2_shell": fractured(False), "glyph_experiment_desk": ink(False), "glyph_experiment_eye": eye(False),
    "spawner_generator_beam": lambda x, y: beam(y), "spawner_generator_post": lambda x, y: beam(x), "spawner_generator_bars": bars, "spawner_generator_core": ember(False), "reconstitution_grid": grid, "processing_experiment_core": well("idle"), "processing_experiment_core_dormant": well("dormant"),
    "processing_experiment_gear": cogs(1), "processing_experiment_gear_back": cogs(-1),
    "processing_experiment_2_frame": rim(COPPER, VERDIGRIS), "processing_experiment_2_block": guess(""), "processing_experiment_2_loop": loop(False),
    "gateway_experiment_top": rings, "gateway_experiment_side": bark,
    **{f"{name}_port": port(*colors) for name, colors in PORTS.items()}, "port_pipe": pipe, "port_copper": contact,
}
ANIMATED = {
    "electronum_winding": frames(winding), "electronum_hoop": frames(hoop), "electronum_hoop_top": frames(hoop_top), "blurite_crystal": crystal(BLURITE_BAR), "power_bridge_arcs": frames(arcs),
    "perpetual_motion_generator_1_wheel": frames(waterwheel), "perpetual_motion_generator_2_wheel": frames(overbalanced), "perpetual_motion_generator_2_weights": frames(weight),
    "perpetual_motion_generator_3_gear": frames(gear(5, 5, 4.4, 8, 1, ELECTRONUM)), "perpetual_motion_generator_3_gear_2": frames(gear(10, 10, 4.4, 8, -1, STEEL, math.pi / 8)), "perpetual_motion_generator_3_sparks": frames(sparks),
    "perpetual_motion_generator_4_core": core(VIOLET), **{f"perpetual_motion_generator_4_orbit_{i + 1}": frames(orbit(i / 3)) for i in range(3)},
    "perpetual_motion_generator_5_balls": frames(balls), "perpetual_motion_generator_5_clicks": frames(clicks), "perpetual_motion_generator_5_strings": frames(strings), "perpetual_motion_generator_6_board": frames(board), "perpetual_motion_generator_6_chip": frames(chip),
    "perpetual_motion_generator_7_blast": frames(blast(0)), "perpetual_motion_generator_7_burst": frames(blast(1)), "perpetual_motion_generator_7_spark": frames(spark), "perpetual_motion_generator_7_shock": frames(shock), "perpetual_motion_generator_7_charge": frames(charge),
    "perpetual_motion_generator_8_core": frames(furnace_heart), "perpetual_motion_generator_8_element": frames(element), "perpetual_motion_generator_8_haze": frames(haze), "perpetual_motion_generator_8_slag": frames(slag),
    "electronum_battery_bank_cell": frames(cell), "electronum_battery_bank_2_cell": frames(cell_2), "creative_generator_light": frames(endless),
    "thaumaturgy_experiment_crystal_on": crystal(0xA8DCFF), "thaumaturgy_experiment_flare": frames(flare), "thaumaturgy_experiment_star_on": frames(lambda x, y, f: shade(0x7FB4FF, 1.35 + .2 * wave(f)) if star(x, y) else obsidian()(x, y)),
    "thaumaturgy_experiment_2_shell_on": fractured(True), "thaumaturgy_experiment_2_core": core(ORANGE, ELECTRONUM), "thaumaturgy_experiment_2_core_on": core(0xFFC46A), "thaumaturgy_experiment_2_blaze": frames(blaze(False)), "thaumaturgy_experiment_2_blaze_on": frames(blaze(True)),
    "thaumaturgy_experiment_2_mote": crystal(0x3E7BFF), "glyph_experiment_desk_on": ink(True), "glyph_experiment_eye_on": eye(True), "glyph_experiment_nib": crystal(0x4EDDD2),
    "spawner_generator_core_on": ember(True), "violet_crystal": crystal(VIOLET), "reconstitution_light": frames(rebuilt),
    "processing_experiment_core_working": well("working"), "processing_experiment_core_source": well("source"),
    "processing_experiment_gear_on": cogs(1), "processing_experiment_gear_back_on": cogs(-1),
    "processing_experiment_2_block_formed": guess("formed"), "processing_experiment_2_block_charged": guess("charged"), "processing_experiment_2_loop_charged": loop(True), "mekhanite_block": frames(clockwork),
    "gateway_experiment_portal": frames(portal), "gateway_experiment_shard": crystal(0x59E2A0),
}


def small_heart(x, y, f):
    """Dark red iron that glows brighter with each beat, from a seam across it."""
    beat = (.1, .9, .6, .35, .8, .5, .3, .2, .1, .05, 0, 0)[f % WHEEL_FRAMES]
    if y == 7 + (x > 6) - (x > 10) or x == 9 and y > 8: return shade(0xFF6A24, .8 + .5 * beat)
    return shade(0xA81C18, (.72 if noise(x, y, 89) > .75 else 1.15 if x + y < 13 else .9) + .3 * beat)


ANIMATED |= {"iron_heart_core_flesh": frames(small_heart)}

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


# ---- armor -----------------------------------------------------------------------------------------------------------
# Tones as in INGOT; "v" is the inlay's color, lit, and "w" the same in the shade.

HELMET = """
................
................
.....001100.....
....16554310....
...1665554321...
..167655443321..
..156655443321..
..15541111-321..
..1541....1321..
..1541....0221..
..1431....0210..
..1110....0110..
................
................
................
................"""
CHESTPLATE = """
................
................
.11110....01110.
.176410..016431.
.16643100146421.
.15447655554310.
.11216655443110.
...1466554431...
...1333333321...
...1465554431...
...1455544321...
...1222222210...
...0344443210...
....03443210....
.....000000.....
................"""
LEGGINGS = """
................
................
...0111111100...
..16543334430...
..16765554430...
..16554443320...
..1544111-430...
..1541...1430...
..1331...1320...
..1431...1320...
..1431...1320...
..1431...1320...
..1321...1210...
..1000...0000...
................
................"""
BOOTS = """
................
................
................
....010..010....
...1650..1641...
...1640..1631...
...1330..1331...
...1540..1531...
..11530..153010.
.165430..143321.
.133210..123210.
.00000....00000.
................
................
................
................"""
# Scrantonum's are heavier, in vented plates with a violet seam.
SCRANTONUM_ARMOR = {"helmet": """
................
................
......1111......
....1165v311....
...1665vw4321...
..16655vw44321..
..15544vw33321..
..153111111321..
..1541....1321..
..1331....1221..
..15410..01321..
..14310..01210..
...110....010...
................
................
................""", "chestplate": """
................
.0110......0110.
017641....166410
0166431111654310
0133376655443310
0011555544431100
...1665vw4431...
...155v55w431...
...143v44w321...
...155v55w431...
...1443vw4321...
...1222222210...
...0554444310...
....03333210....
.....000000.....
................""", "leggings": """
................
................
...0111111100...
..167655444310..
..13333vw33210..
..165544443310..
..15541111-430..
..1v41....1w30..
..1v31....1w20..
..1221....1220..
..1541....1430..
..1431....1320..
..1221....1210..
..1000....0000..
................
................""", "boots": """
................
................
................
...0110..0110...
...1761..1641...
...1vv1..1ww1...
...1221..1221...
...1541..1531...
..116430.1543010
.1765430.1544321
.1332210.1233210
.1111100.0011110
.000000...000000
................
................
................"""}


def pixels(shape, color, inlay=VIOLET, tint=(0, 0, 0)):
    """A pixel map in eight tones and an inlay."""
    rows = [r.ljust(16, ".") for r in shape.strip("\n").split("\n")]
    plain = bar(color, "\n".join(r.replace("v", "0").replace("w", "0").replace("-", "1") for r in rows), tint)
    return lambda x, y: shade(inlay, 1.2 if rows[y][x] == "v" else .75) if rows[y][x] in "vw" else plain(x, y)


HUMAN = {"head": (0, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4), "arm": (40, 16, 4, 12, 4), "leg": (0, 16, 4, 12, 4)}


def worn(color, legs, heavy=False, inlay=VIOLET, tint=(0, 0, 0)):
    """What a set looks like on a body, laid out as vanilla's armor is: helmet, chestplate and boots, or with {@code legs} the leggings. {@code heavy}: Scrantonum's cut."""
    def on(at):
        if not at: return False
        part, face, a, b = at
        if part == "head":
            if legs or face == "bottom": return False
            if face == "top": return True
            if face == "front": return b < 3 or (a in (0, 7) or heavy and a in (1, 6) and b > 4) and b < (7 if heavy else 5)
            return b < (6 if heavy else 5) or heavy and face == "back" and b < 7
        if part == "arm": return not legs and (face == "top" or face != "bottom" and b < (6 if heavy else 5))
        if part == "body":
            if face in ("top", "bottom"): return False
            if legs: return b > 7
            return b < 10 + (face in ("front", "back") and 0 < a < 7) and not (face == "front" and b == 0 and 2 < a < 5)
        return face != "bottom" and b < 10 if legs and face != "top" else legs if face == "top" else face == "bottom" or b > (5 if heavy else 6)
    def px(x, y):
        at = unwrap(HUMAN, x, y)
        if not on(at): return T
        part, face, a, b = at
        wide = {"head": 8, "body": 8 if face in ("front", "back") else 4}.get(part, 4)
        rim = face not in ("top", "bottom") and not (on((part, face, a, b + 1)) if b + 1 < HUMAN[part][3] else True)
        if heavy and (part == "head" and (face == "top" and a in (3, 4) or face == "front" and a in (3, 4) and b < 2)
                or part == "body" and not legs and face == "front" and (b in (3, 9) and 2 < a < 5 or a in (2, 5) and 3 < b < 9) or part == "leg" and not legs and b == 7 and face in ("front", "left", "right")):
            return shade(inlay, 1.25 if (a + b) % 2 else .95)
        k = {"top": 1.25, "bottom": .5, "front": 1.08, "back": .92}.get(face, 1)
        if rim: k *= .58                                                            # the edge of a plate
        elif b == 0 and face != "top" or part == "leg" and not legs and b == (6 if heavy else 7): k *= 1.22
        elif part == "body" and b in ((8, 11) if legs else (5,) if heavy else (4, 7)): k *= .66    # seams between plates
        elif part == "leg" and legs and b in (4, 5): k *= 1.2 if b == 4 else .7       # knees
        elif part == "head" and face == "top" and not heavy and a in (3, 4): k *= 1.18    # a ridge
        elif part == "arm" and b == 2 and face != "top": k *= .72
        if a == 0: k *= 1.1
        if a == wide - 1: k *= .84
        if not heavy and (part == "body" and b in (2, 6) and a in (1, 6) or part == "arm" and b == 1 and a == 1): k = 1.6      # rivets
        return shade(color, k * (.95 + .1 * noise(x, y, 91)), tint)
    return px


ARMOR = {"carbon_steel": (STEEL, False, (0, 0, 10)), "scrantonum": (SCRANTONUM, True, (70, 5, 0))}
for name, (color, heavy, tint) in ARMOR.items():
    for piece, shape in (SCRANTONUM_ARMOR if heavy else {"helmet": HELMET, "chestplate": CHESTPLATE, "leggings": LEGGINGS, "boots": BOOTS}).items():
        ITEMS[f"{name}_{piece}"] = pixels(shape, color, tint=(30, 8, 4) if heavy else tint)


# ---- Scrantonum tools ------------------------------------------------------------------------------------------------
# Cut like the armor, with its violet seam; "a" to "c" are the carbon steel handle, dark to light.
SCRANTONUM_TOOLS = {"sword": """
............1111
...........17750
..........176v40
.........175v420
........176v420.
.......175v420..
......176v420...
.11..165v420....
.151165v420.....
.13515w420......
..1343420.......
...133310.......
..cb003330......
.cba..0130......
150....000......
100.............""", "pickaxe": """
................
.....111111.....
....17665431....
.....11134v430..
........1cw4v0..
.........cbw430.
........cba0340.
.......cba..040.
......cba...030.
.....cba....030.
....cba.....020.
...cba......020.
..cba........0..
.cba............
.ba.............
................""", "axe": """
................
.......11.......
......1751......
.....17641cb....
....17654v1ba...
...17654v4310...
...1654v444330..
...03330a34320..
....000ca0220...
......cba.00....
.....cba........
....cba.........
...cba..........
..cba...........
.cba............
.ba.............""", "shovel": """
................
...........1111.
.........117750.
........1765v40.
.......1765v420.
.......155v4320.
.......14w4320..
.......0cw320...
.......cba00....
......cba.......
.....cba........
....cba.........
..ccba..........
.cbba...........
.cba............
..a.............""", "hoe": """
................
.......1111.....
......176541....
.......01v4430..
.........0w4v0..
.........cb430..
........cba20...
.......cba.0....
......cba.......
.....cba........
....cba.........
...cba..........
..cba...........
.cba............
.ba.............
................"""}


def tool(shape):
    rows = [r.ljust(16, ".") for r in shape.strip("\n").split("\n")]
    head = pixels("\n".join("".join("." if c in "abc" else c for c in r) for r in rows), SCRANTONUM, tint=(30, 8, 4))
    return lambda x, y: shade(STEEL, {"a": .38, "b": .8, "c": 1.3}[rows[y][x]], (0, 0, 10)) if rows[y][x] in "abc" else head(x, y)


for name, shape in SCRANTONUM_TOOLS.items(): ITEMS[f"scrantonum_{name}"] = tool(shape)


ENTITIES = {"fastfoot": (fastfoot, 128, 64), "type_blue_being": (being, 64, 64), "orange_mote": (big_mote, 32, 32)}
GUI = {"blind_spot": (blind_spot, 16), "cognitohazard_blocker": (blocker, 16), "blind_spot_overlay": (blind_spot_overlay, 128)}
# Those that break up as the encoded items do, and how many ticks each picture stays.
RESIDUE = {"glitched_residue": (glitched_residue, 3), "thaumic_residue": (thaumic_residue, 6), "encoded_scrap": (frames(scrap), 4)}


# ---- paintings ------------------------------------------------------------------------------------------------------
# Scenes in the manner of vanilla's: 16 pixels a block, a one-pixel frame, muted colors and brush marks. Each hints at something in the mod and explains nothing.
# A scene gives the color (three numbers, 0 to 255) at any point of the picture, in pixels; paint() samples it, smears it and frames it.

def mix(a, b, t):
    t = min(1, max(0, t))
    return tuple(p + (q - p) * t for p, q in zip(a, b))


def smooth(x, y, s=0):
    """Noise without edges, 0 to 1: noise() at whole points and a blend between them."""
    i, j = math.floor(x), math.floor(y)
    u, v = x - i, y - j
    u, v = u * u * (3 - 2 * u), v * v * (3 - 2 * v)
    n = lambda a, b: noise(a + 50, b + 50, s)
    return (n(i, j) * (1 - u) + n(i + 1, j) * u) * (1 - v) + (n(i, j + 1) * (1 - u) + n(i + 1, j + 1) * u) * v


def paint(w, h, scene, frame, seed=0, rough=.16, wander=.7):
    """The scene as brush strokes of about two pixels: edges wander a little and the paint is uneven."""
    def px(x, y):
        if x in (0, w - 1) or y in (0, h - 1): return shade(frame, (1.15 if y == 0 or x == 0 else .8) * (.88 + .2 * noise(x, y, seed)))
        c = [0, 0, 0]
        for i in range(9):
            sx, sy = x + (i % 3 + .5) / 3, y + (i // 3 + .5) / 3
            sx, sy = sx + wander * (smooth(sx / 2, sy / 2, seed + 1) - .5), sy + wander * (smooth(sx / 2, sy / 2, seed + 2) - .5)
            c = [a + b / 9 for a, b in zip(c, scene(sx, sy))]
        k = 1 + rough * 2 * (smooth(x / 2.6, y / 1.4, seed + 3) - .5) + .07 * (noise(x, y, seed + 4) - .5)
        return tuple(max(0, min(255, round(v * k / 5) * 5)) for v in c) + (255,)
    return px


def ball(x, y, cx, cy, rx, ry): return math.hypot((x - cx) / rx, (y - cy) / ry)


def limb(x, y, a, b, r):
    """Whether a point is on a stroke from a to b, r wide to each side."""
    dx, dy = b[0] - a[0], b[1] - a[1]
    t = min(1, max(0, ((x - a[0]) * dx + (y - a[1]) * dy) / (dx * dx + dy * dy)))
    return math.hypot(x - a[0] - t * dx, y - a[1] - t * dy) < r


def stairwell(x, y):
    """A flight of stairs down to a doorway, and in the doorway a flight of stairs down to a doorway."""
    u, v, depth = x / 32, y / 32, 0
    while .33 < u < .67 and .24 < v < .6 and depth < 4: u, v, depth = (u - .33) / .34, (v - .24) / .36, depth + 1
    if .29 < u < .71 and .19 < v < .6: c = (44, 47, 52)                # the door frame
    else:
        t = (v - .6) / .4
        wide = .21 + .27 * t
        if t > 0 and abs(u - .5) < wide:
            step = t ** .62 * 5
            c = (222, 214, 192) if step % 1 > .68 else mix((58, 60, 66), (140, 138, 130), step % 1 * 1.2)
        elif v < .19 and abs(u - .5) < .21 + (.19 - v) * 1.6: c = (76, 80, 84)
        else:
            c = (128, 128, 122) if u < .5 else (92, 95, 98)
            if abs(v - .46 - (abs(u - .5) - .21) * .9) < .025: c = (52, 46, 42)   # handrails
    c = mix(c, (250, 190, 104), .42 * max(0, 1 - ball(u, v, .5, .1, .55, .5)))
    return mix((8, 10, 16), c, (1, .74, .46, .2, 0)[depth])


def hill_drone(x, y):
    """A dome with a rim, sunk crooked into a green hill, with one leg over the grass. Sheep near it."""
    ground = 21 - 5 * math.exp(-((x - 38) / 17) ** 2) + 1.2 * math.sin(x / 7)
    c = mix((116, 142, 160), (226, 206, 168), y / 19)
    c = mix(c, (238, 228, 204), .7 * max(0, smooth(x / 9, y / 2.6, 5) - .45) * 2)
    far = 15 + 2.2 * math.sin(x / 9 + 1) + math.sin(x / 3.7)
    if y > far: c = mix((104, 128, 124), (120, 140, 112), (y - far) / 6)
    tx, ty = (x - 39) + .22 * (y - 14), (y - 14) - .22 * (x - 39)       # tilted
    if ty < 4 and ball(tx, ty, 0, 4, 12, 11) < 1:
        c = mix((206, 188, 148), (74, 66, 60), (tx + 9) / 20 + ty / 40)
        if abs(tx % 5 - 2.5) < .5: c = mix(c, (50, 44, 44), .55)
        if ball(tx, ty, -3, -2, 2.2, 1.6) < 1: c = (40, 36, 42)
    if 3 < ty < 6 and abs(tx) < 14: c = mix((172, 154, 118), (62, 54, 50), (tx + 12) / 26)
    if limb(x, y, (52, 19), (57, 11), 1.1) or limb(x, y, (57, 11), (61, 21), .9): c = (92, 82, 70) if x < 57 else (66, 58, 54)
    if y > ground:
        c = mix((126, 142, 70), (58, 78, 44), (y - ground) / 13)
        if smooth(x / 1.6, y / 1.1, 8) > .72: c = mix(c, (176, 172, 92), .5)
        if y < ground + 2.2 and 24 < x < 54: c = mix(c, (70, 56, 40), .6)
    for sx, sy in ((10, 24), (15, 22.4), (20, 26)):
        if ball(x, y, sx, sy, 1.9, 1.2) < 1: c = (228, 222, 206)
        if ball(x, y, sx - 2, sy - .3, .8, .8) < 1: c = (52, 46, 44)
    return c


def picnic(x, y):
    """A clearing in a forest, three people at a picnic, and behind the trees something black that fills the sky. Nobody looks."""
    c = mix((196, 206, 196), (232, 224, 190), y / 30)
    if 13 < x < 37 and y > 3.5:
        c = mix((62, 62, 70), (34, 34, 42), (x - 13) / 18)
        if x > 30: c = (26, 26, 33)
        path = (y + (x - 13) * .3) % 8
        if path < 1.1: c = mix(c, (104, 102, 108), .7)
        c = mix(c, (196, 202, 188), max(0, (y - 14) / 40))
    for i in range(13):
        tx = i * 4 + 1.6 * noise(i, 3) - 1
        top = 19 + 5 * noise(i, 9) - (4 if i < 3 or i > 9 else 0)
        if y > top and abs(x - tx) < (y - top) * .32 + .4 and y < 34: c = mix((62, 92, 60), (34, 58, 46), noise(i, 5) * .8 + (x - tx) / 8)
    if y > 31 + math.sin(x / 8):
        c = mix((150, 164, 84), (88, 112, 56), (y - 31) / 16)
        if smooth(x / 2, y / 1.2, 3) > .75: c = mix(c, (206, 196, 110), .5)
    if 17 < x + (y - 40) * .6 < 32 and 38 < y < 42.5: c = (206, 96, 78) if (int(x + (y - 40) * .6) // 2 + int(y) // 2) % 2 else (236, 226, 208)
    for px, face, coat in ((13.5, 1, (76, 92, 134)), (34.5, -1, (164, 124, 62)), (25, 1, (134, 66, 70))):
        base = 41 if px != 25 else 37.5
        if ball(x, y, px, base - 1.2, 2.5, 3) < 1 and y < base + 1: c = mix(coat, (30, 28, 34), (x - px) / 6 + .1)
        if ball(x, y, px + face * .4, base - 5.2, 1.5, 1.6) < 1: c = (222, 180, 146) if (x - px) * face > -.2 and y > base - 5.9 else (78, 54, 40)
    return c


def reading_room(x, y):
    """Down an aisle of shelves to a lamp on a table. One book is missing."""
    u, v = (x - 32) / 30, (y - 21) / 30
    wall, floor = 1 / max(abs(u), 1e-3), (.95 if v > 0 else .75) / max(abs(v), 1e-3)
    z = min(wall, floor, 5.2)
    light = .34 + .75 * max(0, 1 - ball(x, y, 32, 23, 27, 22))
    if z == 5.2:
        c = (158, 124, 78) if y > 18 else (190, 162, 112)
        if 28 < x < 36 and 15.5 < y < 20: c = (250, 226, 158)            # a window or a lamp, whichever
        if limb(x, y, (32, 20), (32, 25), .6): c = (70, 48, 30)
        return mix((30, 20, 16), c, light + .2)
    if z == floor and v > 0:
        c = mix((150, 58, 52), (112, 40, 44), smooth(u * z * 6, z * 5, 4)) if abs(u * z) < .55 else (92, 64, 40)
    elif z == floor:
        c = (104, 76, 48) if (z * 2) % 1 < .75 else (62, 42, 28)
    else:
        up, along = (v * z + .75) / 1.7 * 5, z * 5.5
        shelf, book = math.floor(up), math.floor(along * 1.9)
        c = (128, 92, 54)
        if (z * 1.15) % 1 > .1 and .16 < up % 1:
            tall = .22 + .26 * noise(book, shelf, 7)
            hues = ((122, 48, 42), (62, 84, 66), (54, 66, 98), (150, 116, 60), (92, 58, 78), (178, 158, 120), (84, 60, 42))
            c = hues[int(noise(book, shelf, 3 if u < 0 else 11) * 7)] if up % 1 > tall else (40, 27, 20)
            if u > 0 and shelf == 2 and 1.27 < z < 1.42: c = (12, 8, 8)
        c = mix(c, (24, 16, 14), .25 if u < 0 else .1)
    return mix((26, 17, 15), c, min(1.05, light + .1 / z))


def neighbor(x, y):
    """Winter, evening, a house with a light on, and a blue figure behind it, taller than its roof."""
    c = mix((92, 98, 122), (214, 176, 150), y / 10)
    if y > 9.6 + .7 * math.sin(x / 5): c = mix((206, 206, 212), (142, 148, 172), (y - 10) / 7)
    if 21.2 < x < 22.9 and 2.8 < y < 11: c = (38, 58, 142) if x < 22 else (24, 38, 104)
    if ball(x, y, 22, 2.4, .8, 1.1) < 1: c = (52, 76, 164)
    if limb(x, y, (21, 4.4), (20.2, 9), .42) or limb(x, y, (23, 4.4), (23.8, 9), .42): c = (30, 48, 124)
    if 7 < x < 13 and 7.5 < y < 11.2: c = (92, 66, 54) if x < 11 else (66, 48, 46)
    if 5 < y < 8 and abs(x - 10) < (y - 4.6) * 1.35: c = (222, 220, 224) if y < 7 else (120, 104, 104)
    if 8.2 < x < 9.6 and 8.3 < y < 9.8: c = (250, 204, 98)
    for tx, top in ((3, 5.6), (28.6, 4.8)):
        if abs(x - tx) < .35 and top < y < 11.4 or limb(x, y, (tx, top + 2.4), (tx + 1.6, top + .6), .25) or limb(x, y, (tx, top + 3), (tx - 1.5, top + 1.2), .25): c = (62, 54, 62)
    return c


def passerby(x, y):
    """Something big and shaggy, half out of the picture between the trees, looking back."""
    c = mix((168, 170, 132), (206, 190, 138), y / 11)
    if y > 7: c = mix(c, (118, 126, 82), .45 * smooth(x / 2, y / 2, 2) + .2)
    if y > 11.4 + .5 * math.sin(x / 3): c = mix((150, 128, 76), (92, 82, 52), (y - 11) / 4)
    for tx, r in ((4, .9), (11.5, .6), (28.5, 1.1)):
        if abs(x - tx) < r + (y > 11) * .3 and y < 13: c = mix((112, 90, 68), (62, 50, 44), (x - tx + r) / (2 * r))
    fur, dark = (72, 46, 32), (46, 29, 22)
    if limb(x, y, (20.4, 8.6), (17.4, 13), .95) or limb(x, y, (20.6, 5), (17.6, 9), .65): c = dark
    if limb(x, y, (20.8, 8.6), (23.6, 11), .95) or limb(x, y, (23.6, 11), (24.4, 13.2), .7): c = fur
    if limb(x, y, (20.4, 5), (20.8, 8.6), 1.65): c = mix(fur, dark, (x - 19) / 4)
    if limb(x, y, (21.2, 5), (24, 8.4), .65): c = fur
    if ball(x, y, 20, 2.9, 1.35, 1.45) < 1: c = (134, 104, 82) if 18.6 < x < 19.9 and 2.4 < y < 3.7 else fur
    return c


def afterglow(x, y):
    """An orange light above black ground. The middle of the picture isn't there."""
    dx, dy = x - 16, y - 14.5
    r, t = math.hypot(dx, dy), math.atan2(dy, dx)
    c = mix((255, 214, 140), (206, 96, 40), (r - 6) / 6)
    c = mix(c, (84, 40, 58), (r - 10) / 9)
    if math.cos(8 * t) > .88: c = mix(c, (255, 206, 130), max(0, .75 - r / 26))
    ground = 24.5 + 1.3 * math.sin(x / 3.1) + .6 * math.sin(x / 1.3)
    if y > ground: c = mix((74, 44, 40), (22, 17, 24), (y - ground) / 4 + abs(dx) / 30)
    if r < 6.4 + .8 * math.sin(5 * t + 1) + .7 * math.sin(3 * t): c = (8, 6, 10)
    return c


def mill(x, y):
    """A water wheel on a stone wall, with the stream that turns it running round below and back up to the top."""
    dx, dy = x - 15, y - 16
    r, t = math.hypot(dx, dy), math.atan2(dy, dx)
    c = mix((150, 142, 124), (96, 92, 88), smooth(x / 4, y / 3, 2))
    row = math.floor(y / 3.4)
    if y % 3.4 < .6 or (x + row % 2 * 2.8) % 5.6 < .5: c = mix(c, (70, 66, 66), .75)
    c = mix(c, (52, 48, 52), .45 * max(0, 1 - ball(x, y, 17, 18, 13, 13)) * 2)
    water = mix((74, 118, 146), (178, 208, 210), smooth(x / 1.2, y / 3, 6) ** 2 * 1.3)
    if y > 27.5 or x > 26.6 or (y < 4.6 and x > 13): c = water if y > 27.5 or y < 4.6 else mix(water, (214, 226, 222), .25)
    lit = .45 + (dx + dy) / 24
    board = ((t / math.tau * 10 + .1) % 1 - .5) / 10 * math.tau * r     # ten wide paddles on the rim
    spoke = min(abs(dx), abs(dy), abs(dx + dy) / 1.41, abs(dx - dy) / 1.41)
    if 9 < r < 13.4 and abs(board) < 1.25: c = mix((206, 158, 98), (104, 70, 44), lit)
    elif 9.6 < r < 11 or r < 9.6 and spoke < .55: c = mix((150, 106, 62), (66, 44, 32), lit)
    if r < 2: c = (58, 50, 50)
    return c


def turned(x, y):
    """The back of a picture, leaned against the wall face in: bare canvas, a wooden stretcher, the slack wire, and a glow round the edges."""
    c = mix((136, 138, 122), (98, 102, 98), y / 26)
    if y > 25.5: c = mix((122, 88, 58), (72, 50, 38), (y - 25.5) / 6) if (x + y * .4) % 7 > .6 else (62, 44, 34)
    a, b = x - 16 + .06 * (y - 16), y - 15.6 - .06 * (x - 16)
    out = max(abs(a) - 10, abs(b) - 11)
    if out > 0: return mix(mix(c, (40, 34, 34), .35 if a > 0 and b > 0 else 0), (232, 78, 60), .8 - out * .17)
    if abs(b + 5.4 - 1.5 * (1 - (a / 8) ** 2)) < .35 and abs(a) < 8.6: return (52, 44, 42)   # the wire
    if abs(a) > 7.8 or abs(b) > 8.8 or abs(b - 2) < .9:
        lit = mix((190, 142, 86), (120, 82, 48), .5 + (a + b) / 30)
        return mix(lit, (70, 46, 30), .7) if abs(abs(a) - abs(b) + 1) < .4 and abs(a) > 7.8 else lit
    return mix((226, 212, 176), (178, 162, 128), .5 + (a + b) / 30 + (.35 if b < -7.6 or a < -6.8 or 2.8 < b < 3.8 else 0))


def candle(x, y):
    """A night light on a sill, and in the window behind it an eye."""
    c = mix((44, 42, 58), (30, 28, 42), y / 16)
    if 2.5 < x < 13.5 and 2 < y < 10.5:
        c = (12, 13, 22)
        d = ball(x, y, 9.4, 5.6, 2.9, 1.8)
        if d < 1: c = (206, 122, 62) if d > .45 else (14, 10, 14)
    if 2 < x < 14 and (1.6 < y < 2.4 or 10 < y < 11) or 1.9 < x < 2.8 and 2 < y < 11 or 13.2 < x < 14.1 and 2 < y < 11: c = (104, 82, 62)
    if y > 11.6: c = mix((138, 102, 70), (78, 54, 42), (y - 11.6) / 3)
    if 3.6 < x < 5.6 and 8 < y < 12.4: c = (226, 216, 190)
    if ball(x, y, 4.6, 6.6, .75, 1.4) < 1: c = (255, 216, 120)
    return mix(c, (240, 168, 84), .4 * max(0, 1 - ball(x, y, 4.6, 7, 5.5, 5.5)))


PAINTINGS = {   # blocks wide and high, scene, frame
    "stairwell": (2, 2, stairwell, 0x4A4640), "hill_drone": (4, 2, hill_drone, 0x5A3E28), "picnic": (3, 3, picnic, 0x4C3322),
    "reading_room": (4, 3, reading_room, 0x3A2418), "neighbor": (2, 1, neighbor, 0x3E3A44), "passerby": (2, 1, passerby, 0x6A4A2C),
    "afterglow": (2, 2, afterglow, 0x2E2226), "mill": (2, 2, mill, 0x5E4028), "turned": (2, 2, turned, 0x4A3626), "candle": (1, 1, candle, 0x3A3028),
}


if __name__ == "__main__":
    for i, (n, (w, h, scene, frame)) in enumerate(PAINTINGS.items()): save(f"painting/{n}", paint(16 * w, 16 * h, scene, frame, 10 * i, *((.08, .25) if n in ("stairwell", "mill", "turned", "candle") else ())), 16 * h, 16 * w)
    for n, (f, w, h) in ENTITIES.items(): save(f"entity/{n}", f, h, w)
    for n, (color, heavy, tint) in ARMOR.items():
        for layer in ("humanoid", "humanoid_leggings"): save(f"entity/equipment/{layer}/{n}", worn(color, layer != "humanoid", heavy, tint=tint), 32, 64)
    for n, (f, size) in GUI.items(): save(f"gui/{n}", f, size, size)
    for n, (f, ticks) in RESIDUE.items():
        save(f"block/{n}", f, 16 * GLITCH_FRAMES)
        (TEX / f"block/{n}.png.mcmeta").write_text('{ "animation": { "frametime": %d } }\n' % ticks)
    for n, (f, size) in HULLS.items(): save(f"block/{n}", f, size, size)
    for n, f in ITEMS.items(): save(f"item/{n}", f)
    for n, f in HANDHELDS.items():
        save(f"item/{n}", lambda x, y: f(x, y % 16, y // 16), 16 if n in STILL else 16 * handhelds.FRAMES)
        if n not in STILL: (TEX / f"item/{n}.png.mcmeta").write_text('{ "animation": { "frametime": %d } }\n' % handhelds.TICKS)
    for n, f in BLOCKS.items(): save(f"block/{n}", f)
    for n, f in ANIMATED.items():
        save(f"block/{n}", f, 16 * WHEEL_FRAMES)
        (TEX / f"block/{n}.png.mcmeta").write_text('{ "animation": { "frametime": 2 } }\n')
    for n, f in ({n: glitch(f, i) for i, (n, f) in enumerate(ENCODED.items())} | ENCODED_OVER).items():
        save(f"item/encoded_{n}", f, 16 * GLITCH_FRAMES)
        (TEX / f"item/encoded_{n}.png.mcmeta").write_text('{ "animation": { "frametime": 3 } }\n')
    print(f"{len(ITEMS) + len(HANDHELDS) + len(ENCODED) + len(ENCODED_OVER)} item and {len(BLOCKS) + len(ANIMATED)} block textures")
