#!/usr/bin/env python3
"""Generate Gunner's flat textures: the lead set (vanilla's iron and Rubies' dust, recolored), gun parts, ammunition and grenades. Stdlib only; needs
vanilla's textures from the Minecraft jar in .gradle (any Gradle run fetches it). The guns themselves: gen_gunner_models.py.

    python3 tools/gen_gunner_textures.py [--preview build/gunner_items.png]
"""
import glob, math, sys, zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_item_textures import read_png
from gen_gunner_models import beside, below, grow, png

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "mods/gunner/src/main/resources/assets/gunner/textures"
CLEAR = (0, 0, 0, 0)

# outline, dark, middle, light, glint
RAMPS = {
    "lead": (0x23273A, 0x3F4760, 0x5B6582, 0x7F8BA9, 0xB4BFD6),
    "steel": (0x1D1F24, 0x3A3D44, 0x555A63, 0x7C838E, 0xB3BAC4),
    "black": (0x0D0E11, 0x202227, 0x2F3238, 0x474B54, 0x6C727D),
    "brass": (0x4A2A12, 0x8C4F22, 0xC4783A, 0xE39C5A, 0xFFD09A),
    "wood": (0x2E1A0C, 0x5A3519, 0x7D4E28, 0xA06A3A, 0xC08A54),
    "green": (0x1B220F, 0x343F1E, 0x4D5C2C, 0x6B7D40, 0x93A760),
    "red": (0x3E0F0C, 0x7C1F18, 0xB03026, 0xD5544A, 0xF59A90),
    "glass": (0x12304A, 0x2C5C88, 0x3C78A8, 0x6DB2DC, 0xC4EBFF),
}


def rgb(h): return (h >> 16 & 255, h >> 8 & 255, h & 255, 255)


class Sprite:
    """Sixteen by sixteen, of (ramp, shade) pixels; the outline is drawn round whatever is there at the end."""
    def __init__(self): self.px = {}

    def set(self, x, y, ramp, shade):
        if 0 <= x < 16 and 0 <= y < 16: self.px[x, y] = (ramp, shade)
        return self

    def art(self, x0, y0, rows, **ramps):
        """Rows of letter and digit pairs: the letter a ramp, the digit a shade; '.' leaves a pixel alone."""
        for y, row in enumerate(rows):
            for x, cell in enumerate(row.split()):
                if cell != ".": self.set(x0 + x, y0 + y, ramps[cell[0]], int(cell[1]))
        return self

    def rod(self, a, b, width, ramp, shades="3421"):
        """A round bar from a to b, lit from the upper left."""
        (ax, ay), (bx, by) = a, b
        long = math.dist(a, b)
        dx, dy = (bx - ax) / long, (by - ay) / long
        nx, ny = (-dy, dx) if (-dy) + dx > 0 else (dy, -dx)     # toward the lower right
        for y in range(16):
            for x in range(16):
                px, py = x + .5 - ax, y + .5 - ay
                along, off = px * dx + py * dy, px * nx + py * ny
                if 0 <= along <= long and abs(off) <= width / 2:
                    self.set(x, y, ramp, int(shades[min(len(shades) - 1, int((off / width + .5) * len(shades)))]))
        return self

    def rows(self):
        out = [[CLEAR] * 16 for _ in range(16)]
        for (x, y), (ramp, shade) in self.px.items(): out[y][x] = rgb(RAMPS[ramp][shade])
        for y in range(16):
            for x in range(16):
                if (x, y) in self.px: continue
                near = [self.px[q] for q in ((x, y - 1), (x - 1, y), (x + 1, y), (x, y + 1)) if q in self.px]
                if near: out[y][x] = rgb(RAMPS[near[0][0]][0])
        return out


def round_shape(sprite, cx, cy, r, ramp, squash=1):
    for y in range(16):
        for x in range(16):
            dx, dy = (x + .5 - cx) / r, (y + .5 - cy) / (r * squash)
            if dx * dx + dy * dy > 1: continue
            lit = -(dx + dy * 1.2) / 2.2
            sprite.set(x, y, ramp, 4 if lit > .5 else 3 if lit > .16 else 2 if lit > -.25 else 1)
    return sprite


def bullet(s, x, top, case, length, tip="brass", body="brass", width=2, head=3):
    """One standing round: tip, case and rim."""
    for i in range(width):
        shade = (4, 2, 1)[i] if width == 3 else (3, 1)[i]
        for y in range(length):
            if y == 0 and width == 3 and i != 1: continue
            s.set(x + i, top + y, tip if y < head else body, shade if y != length - 2 else max(1, shade - 1))
    return s


def parts():
    out = {}
    out["gun_stock"] = Sprite().art(1, 4, [
        ".  .  .  .  .  .  .  .  .  w4 w3 w3 s3 s2",
        ".  .  .  .  .  .  w4 w3 w3 w3 w2 w2 s2 s1",
        ".  .  .  w4 w3 w3 w3 w2 w2 w2 w2 w1 . .",
        "w4 w3 w3 w3 w2 w2 w2 w3 w2 w1 w1 . . .",
        "w3 w2 w2 w3 w2 w2 w2 w1 w1 . . . . .",
        "w3 w2 w2 w2 w2 w1 w1 . . . . . . .",
        "w2 w2 w1 w1 w1 . . . . . . . . .",
        "b2 b1 . . . . . . . . . . . ."], w="wood", s="steel", b="black").rows()
    out["short_barrel"] = Sprite().rod((4.5, 11.5), (11.5, 4.5), 3.2, "steel").set(11, 3, "black", 1).set(12, 4, "black", 1).rows()
    out["long_barrel"] = Sprite().rod((1.6, 14.4), (14.2, 1.8), 2.9, "steel").rod((2, 14), (5, 11), 3.6, "steel").rows()
    out["trigger"] = Sprite().art(2, 2, [
        "s4 s3 s3 s3 s3 s3 s3 s3 s2 .",
        "s3 s2 k1 s2 s2 s2 s2 k1 s2 s1",
        "s3 s2 s2 s2 s2 s2 s2 s2 s1 s1",
        ". s1 s1 s3 s2 s1 s1 s1 s1 .",
        ". . . s4 s2 s1 . . . .",
        ". . s4 s3 s1 . . . . .",
        ". . s4 s2 s1 . . . . .",
        ". . s4 s2 s1 . . . . .",
        ". . s3 s3 s2 s1 . . . .",
        ". . . s3 s2 s2 s1 . . .",
        ". . . . s2 s1 s1 . . ."], s="steel", k="black").rows()
    out["receiver"] = Sprite().art(1, 4, [
        ". s4 s4 s3 s3 s3 s3 s3 s3 s3 s3 s3 s2 .",
        "s3 s3 s2 s2 s2 s2 s2 s2 s2 s2 s2 s2 s2 s1",
        "s3 s2 b1 b1 b1 b1 b2 s2 s2 s3 s2 s2 s2 s1",
        "s3 s2 b1 b1 b1 b2 b3 s2 s2 s1 s1 s2 s2 s1",
        "s2 s2 s2 s2 s2 s2 s2 s2 s2 s2 s2 s2 s1 s1",
        "s2 s1 s1 s1 s1 s1 s1 s1 s1 s1 s1 s1 s1 s1",
        ". s2 s2 s1 . . . . . s2 s2 s1 . .",
        ". s1 s1 s1 . . . . . s1 s1 s1 . ."], s="steel", b="black").rows()
    out["magazine"] = Sprite().art(4, 1, [
        ". b4 b3 b3 b2 b1 . .",
        "s4 s3 s3 s3 s2 s2 s1 .",
        "s3 s2 s2 s2 s2 s1 s1 .",
        "s3 s1 s1 s1 s1 s1 s1 .",
        "s3 s2 s2 s2 s2 s1 s1 .",
        "s3 s2 s2 s2 s2 s1 s1 .",
        "s3 s1 s1 s1 s1 s1 s1 .",
        "s3 s2 s2 s2 s2 s2 s1 .",
        ". s3 s2 s2 s2 s2 s1 s1",
        ". s3 s1 s1 s1 s1 s1 s1",
        ". s3 s2 s2 s2 s2 s2 s1",
        "k3 k2 k2 k2 k2 k2 k1 k1",
        "k2 k1 k1 k1 k1 k1 k1 k1"], s="steel", b="brass", k="black").rows()
    cyl = round_shape(Sprite(), 8, 8, 6.3, "steel")
    for i in range(6):
        a = math.radians(60 * i + 30)
        x, y = round(8 + 3.9 * math.cos(a) - 1), round(8 + 3.9 * math.sin(a) - 1)
        for j, shade in enumerate((1, 1, 1, 2)): cyl.set(x + j % 2, y + j // 2, "black", shade)
    for j in range(4): cyl.set(7 + j % 2, 7 + j // 2, "steel", 4 if j == 0 else 1)
    out["cylinder"] = cyl.rows()
    out["scope"] = Sprite().rod((3.4, 12.6), (12.6, 3.4), 2.9, "black", "4321").rod((2.4, 13.6), (5.4, 10.6), 5, "black", "43221").rod((9.8, 6.2), (13, 3), 5.4, "black", "43221").rod((12.6, 3.4), (13.9, 2.1), 4.6, "glass", "4321").rows()
    out["silencer"] = Sprite().rod((3, 13), (13, 3), 5.2, "black", "34321").rod((4.4, 11.6), (5.3, 10.7), 5.2, "steel", "34321").rod((10.6, 5.4), (11.5, 4.5), 5.2, "steel", "34321").rows()
    s = Sprite()
    for x, y in ((3, 7), (7, 3), (10, 8)): s.art(x, y, [". l4 .", "l4 l3 l2", "l3 l2 l1", "l3 l2 l1", "l2 l1 l1"], l="lead")
    out["lead_bullets"] = s.rows()
    s = Sprite()
    for x, y in ((3, 6), (7, 3), (10, 7)): s.art(x, y, ["k1 k1 k1", "b4 b3 b1", "b4 b2 b1", "b4 b2 b1", "b3 b2 b1", "b2 b1 b1"], b="brass", k="black")
    out["copper_casings"] = s.rows()
    s = Sprite()
    for x in (3, 7, 11): bullet(s, x, 6, "brass", 7, "lead", width=3, head=3)
    out["pistol_round"] = s.rows()
    s = Sprite()
    for x in (4, 7, 10): bullet(s, x, 3, "brass", 11, "lead", width=2, head=4)
    out["rifle_round"] = s.rows()
    s = Sprite()
    for x in (4, 9): bullet(s, x, 1, "brass", 14, "lead", width=3, head=5)
    out["heavy_round"] = s.rows()
    s = Sprite()
    for x in (3, 9): s.art(x, 3, ["r4 r3 r2 r1", "r3 r1 r2 r1", "r4 r3 r2 r1", "r4 r3 r2 r1", "r4 r3 r2 r1", "r4 r3 r2 r1", "b4 b3 b2 b1", "b4 b3 b2 b1", "b2 b2 b1 b1"], r="red", b="brass")
    out["shotgun_shell"] = s.rows()
    frag = round_shape(Sprite(), 7.5, 9.6, 4.9, "green", 1.08)
    for y in range(6, 15):
        for x in range(3, 13):
            if (x, y) in frag.px and (x in (5, 8, 11) or y in (8, 11)): frag.set(x, y, "green", max(1, frag.px[x, y][1] - 1))
    out["frag_grenade"] = frag.art(6, 1, ["s4 s3 s3 s2 s2 .", "s3 s2 s1 . . s2", "s2 s2 s1 . . s2", "s2 s2 s1 . s2 ."], s="steel").set(12, 5, "steel", 3).set(12, 6, "steel", 2).set(13, 7, "steel", 2).rows()
    hit = round_shape(Sprite(), 7.5, 9.4, 4.7, "lead")
    for x in range(3, 13):
        for y in (9, 10):
            if (x, y) in hit.px: hit.set(x, y, "red", max(1, hit.px[x, y][1]))
    out["impact_grenade"] = hit.art(6, 2, [". s4 s2 .", "s3 s2 s1 .", "s3 s2 s1 ."], s="steel").rows()
    return out


def recolor(px, ramp, floor=0):
    colors = [rgb(c) for c in RAMPS[ramp]]
    lum = lambda p: 0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2]
    all_ = [lum(p) for row in px for p in row if p[3]]
    lo, hi = min(all_), max(all_)
    def one(p):
        if not p[3]: return CLEAR
        t = (lum(p) - lo) / max(1, hi - lo) * (len(colors) - 1 - floor) + floor
        i = min(len(colors) - 2, int(t))
        return (*(round(colors[i][k] + (colors[i + 1][k] - colors[i][k]) * (t - i)) for k in range(3)), p[3])
    return [[one(p) for p in row] for row in px]


def ore(iron, stone):
    """Vanilla's iron specks turned half round, so that lead isn't told from iron by its color alone."""
    specks = [[iron[15 - y][15 - x] if iron[15 - y][15 - x][0] > iron[15 - y][15 - x][2] + 14 else CLEAR for x in range(16)] for y in range(16)]
    lead = recolor(specks, "lead", 0.6)
    return [[lead[y][x] if lead[y][x][3] else stone[y][x] for x in range(16)] for y in range(16)]


def lead():
    jar = glob.glob(str(ROOT / ".gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged-*/*/minecraft-merged-*-v2.jar"))
    if not jar: sys.exit("Minecraft jar not found; run ./gradlew :gunner:compileJava once first")
    z = zipfile.ZipFile(jar[0])
    def vanilla(path):
        w, h, px = read_png(z.read(f"assets/minecraft/textures/{path}.png"))
        return [[tuple(p) for p in row] for row in px]
    dust = [[tuple(p) for p in row] for row in read_png((ROOT / "mods/rubies/src/main/resources/assets/rubies/textures/item/iron_dust.png").read_bytes())[2]]
    return {"item/raw_lead": recolor(vanilla("item/raw_iron"), "lead"), "item/lead_ingot": recolor(vanilla("item/iron_ingot"), "lead"), "item/lead_nugget": recolor(vanilla("item/iron_nugget"), "lead"),
            "item/lead_dust": recolor(dust, "lead"), "block/lead_block": recolor(vanilla("block/iron_block"), "lead", 0.7),
            "block/lead_ore": ore(vanilla("block/iron_ore"), vanilla("block/stone")), "block/deepslate_lead_ore": ore(vanilla("block/deepslate_iron_ore"), vanilla("block/deepslate"))}


if __name__ == "__main__":
    made = {**lead(), **{f"item/{n}": px for n, px in parts().items()}}
    for name, px in made.items(): png(TEX / f"{name}.png", px)
    print("wrote", len(made), "textures")
    if "--preview" in sys.argv:
        slot = (139, 139, 139, 255)
        big = [grow([[p if p[3] else slot for p in row] for row in px], 8) for px in made.values()]
        png(Path(sys.argv[sys.argv.index("--preview") + 1]), below([beside(big[i:i + 8]) for i in range(0, len(big), 8)]))
