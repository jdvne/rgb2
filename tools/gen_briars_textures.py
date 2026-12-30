#!/usr/bin/env python3
"""Generate Briars' textures (stdlib only): four stages for each briar bush (cross models), the four berries, the thistle,
kudzu (cover and sticking-out leaf), the jams and singed prickly pear, and quicksand (animated).

Everything is drawn procedurally from the palettes and shapes below with a fixed seed, so re-running gives the same
PNGs. Kudzu is drawn in grays: the game tints it with the biome's foliage color, like vanilla vines.
Edit here and re-run; don't hand-edit the PNGs.

    python3 tools/gen_briars_textures.py
"""
import math, random, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_item_textures import write_png  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "mods/briars/src/main/resources/assets/briars/textures"
ITEM, BLOCK = RES / "item", RES / "block"

# cane (dark, light), leaf (dark, mid, light), thorn, berry unripe (dark, light), berry ripe (dark, mid, light)
BUSHES = {
    "bramble": dict(cane=(0x5A2433, 0x86394A), leaf=(0x2E5220, 0x3F6E2A, 0x5A8E3C), thorn=0xE2D4B0,
                    unripe=(0x9A2C2C, 0xC84A40), ripe=(0x1E0E24, 0x3A1C44, 0x7A4A8C), berry="brambleberries"),
    "greenbrier": dict(cane=(0x3C6224, 0x5E8E36), leaf=(0x245A2C, 0x3E8240, 0x68AE5C), thorn=0x18200E,
                       unripe=(0x4A6A2C, 0x7A9A44), ripe=(0x141834, 0x262E5C, 0x6070A8), berry="greenbrier_berries"),
    "gooseberry_thorn": dict(cane=(0x6A5A44, 0x948066), leaf=(0x3B5E2C, 0x557E3C, 0x78A256), thorn=0xF2EAD2,
                             unripe=(0x7E9E52, 0xA8C878), ripe=(0x8A8A2E, 0xC2C04E, 0xF2EEA0), berry="gooseberries"),
}
PEAR = dict(edge=0x2C5020, dark=0x3E7030, mid=0x5A9442, light=0x7CB45A, spine=0xF4EECC,
            flower=(0xD8A820, 0xF6DC4C), fruit=(0x8A1638, 0xC42A56, 0xF07898))

T = (0, 0, 0, 0)


def rgba(c, a=255): return ((c >> 16) & 255, (c >> 8) & 255, c & 255, a)


class Canvas:
    def __init__(self): self.px = [[T] * 16 for _ in range(16)]

    def put(self, x, y, c):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < 16 and 0 <= y < 16: self.px[y][x] = rgba(c)

    def empty(self, x, y): return 0 <= x < 16 and 0 <= y < 16 and self.px[y][x][3] == 0

    def disc(self, cx, cy, r, color_at):
        for y in range(16):
            for x in range(16):
                dx, dy = x - cx, y - cy
                if dx * dx + dy * dy <= r * r + 0.3: self.put(x, y, color_at(dx, dy))

    def save(self, path): write_png(path, 16, 16, self.px)


def cane_path(rng, x0, top, bend):
    """Points of an arching cane from the bottom (y 15) up to `top`, leaning by `bend` columns."""
    pts, n = [], 15 - top
    for i in range(n + 1):
        t = i / max(n, 1)
        pts.append((x0 + bend * math.sin(t * math.pi * 0.8), 15 - i))
    return pts


def bush(name, p, stage, seed):
    rng = random.Random(seed * 31 + stage)
    c = Canvas()
    top = [8, 4, 2, 2][stage]
    canes = [(3, -1.5), (7, 1.5), (11, 2), (5, 3), (12, -2.5)][: [3, 4, 5, 5][stage]]
    leaves, tips = [], []
    for i, (x0, bend) in enumerate(canes):
        pts = cane_path(rng, x0 + rng.uniform(-0.5, 0.5), top + rng.randint(0, 3), bend)
        for j, (x, y) in enumerate(pts):
            c.put(x, y, p["cane"][1] if j % 3 else p["cane"][0])
            if j > 1 and j % 2 == 0 and rng.random() < 0.7:  # thorns stick out sideways
                c.put(x + (1 if (i + j) % 4 < 2 else -1), y, p["thorn"])
            if j > 1 and rng.random() < 0.6: leaves.append((x + rng.choice((-1, 1)), y))
        tips.append(pts[-1])
    for (x, y) in leaves:  # small leaves: a 2x2 cluster with a lit corner
        for dx, dy, k in ((0, 0, 1), (1, 0, 0), (0, -1, 2), (1, -1, 1)):
            if rng.random() < 0.85 and c.empty(int(round(x)) + dx, int(round(y)) + dy): c.put(x + dx, y + dy, p["leaf"][k])
    if stage >= 2:
        col = p["unripe"] if stage == 2 else p["ripe"]
        spots = [(int(round(x)), int(round(y))) for (x, y) in tips] + [(int(round(x)), int(round(y)) + 1) for (x, y) in leaves[::3]]
        for (x, y) in spots[: 4 + stage * 2]:
            if stage == 2:
                c.put(x, y, col[1]); c.put(x + 1, y, col[0])
            else:  # ripe: a 2x2 berry with a highlight
                c.put(x, y, col[2]); c.put(x + 1, y, col[1]); c.put(x, y + 1, col[1]); c.put(x + 1, y + 1, col[0])
    return c


def pad(c, cx, cy, rx, ry, rng, spines=True):
    for y in range(16):
        for x in range(16):
            d = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2
            if d <= 1.0:
                col = PEAR["edge"] if d > 0.7 else PEAR["light"] if (x - cx) + (y - cy) < -1.5 else PEAR["mid"] if d < 0.35 else PEAR["dark"]
                c.put(x, y, col)
    if spines:
        for _ in range(int(rx * ry / 2.5)):
            x, y = cx + rng.uniform(-rx + 0.8, rx - 0.8), cy + rng.uniform(-ry + 0.8, ry - 0.8)
            if ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 < 0.65: c.put(x, y, PEAR["spine"])


def prickly_pear(stage):
    rng = random.Random(400 + stage)
    c = Canvas()
    pads = [[(8, 11.5, 3, 3.5)],
            [(7, 12, 3, 3.5), (10.5, 7.5, 2.2, 3)],
            [(7, 12, 3, 3.5), (10.5, 7.5, 2.2, 3), (4.5, 6.5, 2.2, 2.8)],
            [(7, 12, 3, 3.5), (10.5, 7.5, 2.2, 3), (4.5, 6.5, 2.2, 2.8)]][stage]
    for (cx, cy, rx, ry) in pads: pad(c, cx, cy, rx, ry, rng)
    if stage >= 2:  # buds, then fruit, sitting on the top rims
        rims = [(10, 4), (12, 4), (4, 3), (6, 3)][: 2 + stage - 2 + 1]
        for (x, y) in rims:
            if stage == 2:
                c.put(x, y, PEAR["flower"][1]); c.put(x + 1, y, PEAR["flower"][0]); c.put(x, y - 1, PEAR["flower"][1])
            else:
                f = PEAR["fruit"]
                c.put(x, y, f[1]); c.put(x + 1, y, f[0]); c.put(x, y - 1, f[2]); c.put(x + 1, y - 1, f[1]); c.put(x, y - 2, PEAR["spine"])
    return c


# ---- berry items ------------------------------------------------------------------------------------------------------
def brambleberries():
    p, c = BUSHES["bramble"], Canvas()
    for (cx, cy) in ((6, 7), (10, 9)):  # two blackberries, each a cluster of drupelets
        for dy in range(-2, 3):
            for dx in range(-2, 3):
                if abs(dx) + abs(dy) <= 3:
                    k = 2 if (dx + dy) % 2 == 0 and dx + dy < 0 else 1 if (dx + dy) % 2 == 0 else 0
                    c.put(cx + dx, cy + dy, p["ripe"][k])
        c.put(cx - 1, cy - 3, p["leaf"][1]); c.put(cx, cy - 3, p["leaf"][2]); c.put(cx + 1, cy - 3, p["leaf"][0])
    for i in range(4): c.put(5 + i, 3 - (i % 2), p["cane"][1])
    c.put(4, 2, p["thorn"])
    return c


def round_berries(p, spots, r, stem):
    c = Canvas()
    for (sx, sy), (ex, ey) in stem:
        n = max(abs(ex - sx), abs(ey - sy))
        for i in range(n + 1): c.put(sx + (ex - sx) * i / n, sy + (ey - sy) * i / n, p["cane"][1])
    for (cx, cy) in spots:
        c.disc(cx, cy, r, lambda dx, dy: p["ripe"][2] if (dx, dy) == (-1, -1) or (r > 2 and dx + dy <= -2.5) else p["ripe"][0] if dx + dy >= r else p["ripe"][1])
    return c


def greenbrier_berries():
    p = BUSHES["greenbrier"]
    c = round_berries(p, [(5, 10), (10, 11), (8, 6)], 2, [((8, 1), (8, 4)), ((8, 3), (5, 8)), ((8, 3), (10, 9))])
    c.put(9, 1, p["leaf"][1]); c.put(10, 1, p["leaf"][2]); c.put(10, 2, p["leaf"][0])
    return c


def gooseberries():
    p = BUSHES["gooseberry_thorn"]
    c = round_berries(p, [(7, 9), (11, 6)], 3, [((9, 2), (7, 5)), ((9, 2), (11, 3))])
    for (cx, cy) in [(7, 9), (11, 6)]:  # the pale stripes
        for d in (-2, 0, 2):
            for t in (-1, 0, 1):
                if not c.empty(cx + d, cy + t) and abs(d) < 3: c.put(cx + d, cy + t, 0xA4A43C if d else 0xE4E08A)
    return c


def prickly_pear_item():
    f, c = PEAR["fruit"], Canvas()
    for y in range(3, 15):  # a barrel-shaped fruit, fatter at the bottom, flat top
        half = 2 + min(y - 3, 3) * 0.7 - max(y - 12, 0) * 1.2
        for x in range(16):
            d = abs(x - 7.5)
            if d <= half:
                c.put(x, y, f[0] if d > half - 1 else f[2] if x < 7 and y < 9 else f[1])
    for (x, y) in ((6, 6), (9, 7), (7, 10), (10, 11), (5, 12), (8, 13)): c.put(x, y, PEAR["spine"])
    for x in range(6, 10): c.put(x, 3, 0x6A1230)
    c.put(7, 2, PEAR["light"]); c.put(8, 2, PEAR["mid"])
    return c


# ---- kudzu ------------------------------------------------------------------------------------------------------------
def kudzu():
    rng = random.Random(77)
    c = Canvas()
    gray = (0x5C5C5C, 0x7E7E7E, 0xA2A2A2, 0xC4C4C4)
    # runners first, then trifoliate leaves (three oval leaflets around a point) over them
    for (sx, sy, ex, ey) in ((0, 12, 15, 3), (2, 0, 9, 15), (15, 11, 6, 1)):
        n = max(abs(ex - sx), abs(ey - sy))
        for i in range(n + 1): c.put(sx + (ex - sx) * i / n, sy + (ey - sy) * i / n, gray[0])
    for (cx, cy) in ((3, 3), (11, 3), (7, 8), (2, 12), (12, 12), (8, 15), (15, 7)):
        for k, ang in enumerate((-math.pi / 2, math.pi / 6, 5 * math.pi / 6)):
            ang += rng.uniform(-0.3, 0.3)
            lx, ly = cx + math.cos(ang) * 2, cy + math.sin(ang) * 2
            for y in range(16):
                for x in range(16):
                    # the plane wraps, so leaves at an edge carry over to the other side and tiles join up
                    for wx in (x, x - 16, x + 16):
                        for wy in (y, y - 16, y + 16):
                            u = (wx - lx) * math.cos(ang) + (wy - ly) * math.sin(ang)
                            v = -(wx - lx) * math.sin(ang) + (wy - ly) * math.cos(ang)
                            if (u / 2.1) ** 2 + (v / 1.4) ** 2 <= 1:
                                c.put(x, y, gray[3] if u < -0.8 and v < 0 else gray[0] if abs(v) < 0.35 else gray[2] if v < 0 else gray[1])
    return c


# ---- thistle ----------------------------------------------------------------------------------------------------------
THISTLE = dict(stem=(0x4A6A3C, 0x6E8E58), leaf=(0x3C5E34, 0x5E8450, 0x8AAE78), spine=0xE8E4C8,
               bract=(0x4E6A3A, 0x7A9A5A), flower=(0x8A2E8C, 0xB24CB4, 0xD884D6))


def thistle(stage):
    """0: a flat spiny rosette; 1: bolting, green buds; 2: flowering, purple tufts; 3: gone to seed, white fluff."""
    c, p = Canvas(), THISTLE
    if stage == 0:
        for (dx, dy) in ((-1, 0), (1, 0), (0, -1), (-1, -1), (1, -1)):  # lobed leaves lying flat-ish, radiating out
            for i in range(1, 6):
                x, y = 7.5 + dx * i * 1.2, 14 + dy * i * 0.9 - (i % 2) * 0.5
                c.put(x, y, p["leaf"][1 if i % 2 else 2]); c.put(x, y + 1, p["leaf"][0])
                if i % 2 == 0: c.put(x + dx, y - 1, p["spine"])
        c.put(7, 13, p["leaf"][2]); c.put(8, 13, p["leaf"][1])
        return c
    top = 3 if stage == 1 else 0
    for y in range(4 + top, 16): c.put(7, y, p["stem"][0] if y % 3 else p["stem"][1])  # main stem
    for y in range(7 + top, 12): c.put(10, y, p["stem"][1])  # a side stem
    c.put(9, 12, p["stem"][1]); c.put(8, 13, p["stem"][1])
    for (y, d, n) in ((14, -1, 5), (13, 1, 5), (10, -1, 4), (9, 1, 2), (6 + top, -1, 3)):  # spiny, lobed leaves
        for i in range(1, n + 1):
            x = 7 + d * i
            c.put(x, y - (i // 2), p["leaf"][1]); c.put(x, y - (i // 2) + 1, p["leaf"][0])
            if i % 2 == 0: c.put(x, y - (i // 2) - 1, p["spine"])
        c.put(7 + d * (n + 1), y - n // 2, p["spine"])
    for (cx, t) in ((7, top), (10, 4 + top)):  # heads: a spiny bract cup, then bud / flower / fluff on top
        for x in range(cx - 1, cx + 2): c.put(x, t + 3, p["bract"][0]); c.put(x, t + 2, p["bract"][1])
        c.put(cx - 2, t + 2, p["spine"]); c.put(cx + 2, t + 2, p["spine"])
        if stage == 1:
            c.put(cx, t + 1, p["bract"][1])
        elif stage == 2:
            for x in range(cx - 1, cx + 2): c.put(x, t + 1, p["flower"][1])
            c.put(cx - 1, t, p["flower"][2]); c.put(cx, t, p["flower"][0]); c.put(cx + 1, t, p["flower"][2])
        else:
            for (x, y) in ((cx - 2, t), (cx - 1, t + 1), (cx, t), (cx + 1, t + 1), (cx + 2, t), (cx - 1, t - 1), (cx + 1, t - 1), (cx, t + 1)):
                c.put(x, y, 0xF4F2EA if (x + y) % 2 else 0xD6D2C6)
    return c


def kudzu_leaf():
    """One big trifoliate kudzu leaf on a stalk, gray (tinted in game), for the leaves that stick out of the cover."""
    c = Canvas()
    gray = (0x5C5C5C, 0x7E7E7E, 0xA2A2A2, 0xC4C4C4)
    for y in range(10, 16): c.put(8, y, gray[0])
    for (lx, ly, ang) in ((8, 4.5, -math.pi / 2), (4.5, 9, math.pi * 0.9), (11.5, 9, math.pi * 0.1)):
        for y in range(16):
            for x in range(16):
                u = (x - lx) * math.cos(ang) + (y - ly) * math.sin(ang)
                v = -(x - lx) * math.sin(ang) + (y - ly) * math.cos(ang)
                if (u / 4.2) ** 2 + (v / 2.9) ** 2 <= 1:
                    c.put(x, y, gray[0] if abs(v) < 0.4 else gray[3] if u < -1.5 and v < 0 else gray[2] if v < 0 else gray[1])
    return c


# ---- foods --------------------------------------------------------------------------------------------------------------
def jam(fill):
    """A glass jar of jam: clear glass, a cloth lid tied with string, the jam inside."""
    c = Canvas()
    glass, glass_hi, cloth = 0xBFD8E0, 0xEAF6F8, (0xD8C8A0, 0xB8A478)
    for y in range(5, 15):
        for x in range(4, 12):
            edge = x in (4, 11) or y == 14
            c.put(x, y, glass if edge else fill[2] if (x == 5 and y < 12) else fill[1] if y > 7 else fill[0])
    for y in range(6, 12): c.put(5, y, glass_hi)
    for x in range(3, 13): c.put(x, 3, cloth[0]); c.put(x, 4, cloth[1] if x in (3, 12) else cloth[0])
    for x in range(4, 12): c.put(x, 2, cloth[0])
    for x in range(3, 13): c.put(x, 5, 0x8A6A44)  # the string
    return c


def singed_prickly_pear():
    c = prickly_pear_item()
    for y in range(16):
        for x in range(16):
            r, g, b, a = c.px[y][x]
            if a and (r, g, b) == rgba(PEAR["spine"])[:3]: c.put(x, y, 0x3A2018)  # spines burnt to dots
    for (x, y) in ((6, 8), (9, 10), (7, 12), (8, 5)): c.put(x, y, 0x6A2A1E)  # scorch marks
    return c


# ---- quicksand --------------------------------------------------------------------------------------------------------
QUICKSAND = (0x9C8A60, 0xA8966A, 0xB4A276, 0xC0AF84, 0xCDBE94)  # sand's colors, wetter and darker


def quicksand(frames=4):
    """Wet sand: sand's grain, but darker and smeared into slow ripples that drift (an animation strip, frames stacked)."""
    rng = random.Random(1912)
    grain = [[rng.uniform(-0.7, 0.7) for _ in range(16)] for _ in range(16)]
    px = []
    for f in range(frames):
        drift = f / frames * math.pi * 2
        for y in range(16):
            row = []
            for x in range(16):
                # every wave fits 16 pixels a whole number of times, and the drift a whole turn: tiles and loops join up
                u, v = x / 16 * math.pi * 2, y / 16 * math.pi * 2
                wave = math.sin(2 * v + 1.3 * math.sin(u + drift) + drift) + 0.5 * math.sin(u - v - drift)
                row.append(rgba(QUICKSAND[max(0, min(4, round(2 + wave * 0.95 + grain[y][x])))]))
            px.append(row)
    return px


def main():
    for name, p in BUSHES.items():
        for stage in range(4): bush(name, p, stage, sum(map(ord, name))).save(BLOCK / f"{name}_stage{stage}.png")
    for stage in range(4): prickly_pear(stage).save(BLOCK / f"prickly_pear_cactus_stage{stage}.png")
    brambleberries().save(ITEM / "brambleberries.png")
    greenbrier_berries().save(ITEM / "greenbrier_berries.png")
    gooseberries().save(ITEM / "gooseberries.png")
    prickly_pear_item().save(ITEM / "prickly_pear.png")
    kudzu().save(BLOCK / "kudzu.png")
    kudzu_leaf().save(BLOCK / "kudzu_leaf.png")
    for stage in range(4): thistle(stage).save(BLOCK / f"thistle_stage{stage}.png")
    jam((0x2A1030, 0x3E1A48, 0x6E3A80)).save(ITEM / "bramble_jam.png")
    jam((0x7A7A28, 0xA4A43C, 0xD6D27A)).save(ITEM / "gooseberry_jam.png")
    singed_prickly_pear().save(ITEM / "singed_prickly_pear.png")
    sand = quicksand()
    write_png(BLOCK / "quicksand.png", 16, len(sand), sand)
    print(f"wrote textures under {RES}")


if __name__ == "__main__":
    main()
