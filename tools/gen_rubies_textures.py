#!/usr/bin/env python3
"""Generate the Rubies textures the artist hasn't drawn yet (stdlib only): the lithium battery item and the battery
buffer block (casing, top, and a front whose charge bars light up with the `charge` blockstate, 0-4), ruby, sapphire
and lithium dust (iron dust recolored) and ruby and sapphire ore (gem chips set into vanilla stone and deepslate).

    python3 tools/gen_rubies_textures.py [--sheet out.png]    # sheet needs ImageMagick

Replace any of these by dropping a hand-drawn PNG over it and deleting its entry here.
"""
import struct, subprocess, sys, zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "mods/rubies/src/main/resources/assets/rubies/textures"
T = (0, 0, 0, 0)


def c(h): return ((h >> 16) & 255, (h >> 8) & 255, h & 255, 255)


def write_png(path, px, w=16, h=16):
    raw = b"".join(b"\x00" + b"".join(bytes(px(x, y)) for x in range(w)) for y in range(h))
    def ch(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)) + ch(b"IDAT", zlib.compress(raw, 9)) + ch(b"IEND", b""))


def noise(x, y, s=0): return ((x * 73856093) ^ (y * 19349663) ^ (s * 83492791)) % 100 / 100.0


# palette: the machining table's dark slate casing + lithium's pale blue
EDGE, SLATE, SLATE_HI, SLATE_LO = 0x14172A, 0x262B45, 0x323855, 0x1D2138
LI, LI_HI, LI_LO = 0xB9C8E6, 0xE4ECFA, 0x8494B8
COPPER, COPPER_HI = 0xB4641E, 0xE39A52
GLOW, GLOW_DIM = 0x7FE3FF, 0x24324F


SLATE_TOP, SLATE_SHADE, WELL = 0x3F4669, 0x161A2C, 0x0D0F1D


def bevel(x, y, x0, y0, x1, y1, hi, lo):
    """A raised rim: light along the top and left, shadow along the bottom and right. None off the rim."""
    if not (x0 <= x <= x1 and y0 <= y <= y1): return None
    if y == y0 or x == x0: return c(lo) if (x, y) == (x0, y1) or (x, y) == (x1, y0) else c(hi)
    if y == y1 or x == x1: return c(lo)
    return None


def recess(x, y, x0, y0, x1, y1):
    """A window sunk into the casing: shadow on its top and left wall, a lit lip on the bottom and right."""
    if not (x0 <= x <= x1 and y0 <= y <= y1): return None
    if y == y0 or x == x0: return c(EDGE)
    if y == y1 or x == x1: return c(SLATE_TOP)
    return None


def casing(x, y, s=0):
    """The buffer's slate casing: dark outline, a two-step bevel (light top-left, shaded bottom-right), bolts, a plate."""
    if x in (0, 15) or y in (0, 15): return c(EDGE)
    r = bevel(x, y, 1, 1, 14, 14, SLATE_TOP, SLATE_SHADE) or bevel(x, y, 2, 2, 13, 13, SLATE_HI, SLATE_LO)
    if r: return r
    if (x, y) in ((3, 3), (12, 3), (3, 12), (12, 12)): return c(LI)                        # bolts, with a shadow below-right
    if (x, y) in ((4, 4), (13, 4), (4, 13), (13, 13)): return c(SLATE_LO)
    return c(SLATE) if noise(x, y, s) < 0.82 else c(SLATE_LO)


def side(x, y):
    r = recess(x, y, 3, 2, 12, 13)                                                     # window onto three lithium cells
    if r: return r
    if 4 <= x <= 11 and 3 <= y <= 12:
        if x in (6, 9) or y == 3: return c(WELL)                                       # gaps between cells, shadow over them
        left = x in (4, 7, 10)
        if y == 4: return c(COPPER_HI if left else COPPER)                              # copper caps
        if y == 12: return c(SLATE_LO)                                                 # cells stand in a tray
        if 8 <= y <= 9: return c(0x5D8BD6 if left else 0x3F66A8)                       # charge band
        return c(LI_HI if left else LI_LO)
    return casing(x, y, 1)


def top(x, y):
    if 4 <= x <= 11 and 4 <= y <= 11:                                                 # raised copper terminal plate
        if x == 11 or y == 11: return c(SLATE_SHADE)                                   # its drop shadow
        r = bevel(x, y, 4, 4, 10, 10, COPPER_HI, PORT_DARK)
        if r: return r
        if 6 <= x <= 8 and 6 <= y <= 8: return c(PORT_HOLE) if (x, y) == (7, 7) else c(PORT_DARK)   # contact socket
        return c(COPPER)
    return casing(x, y, 2)


def front(level):
    def px(x, y):
        r = recess(x, y, 3, 1, 12, 14)                                                 # gauge window, 4 bars bottom-up
        if r: return r
        if 4 <= x <= 11 and 2 <= y <= 13:
            if y == 2: return c(WELL)
            k = 13 - y                                                                # 0..10 from the bottom
            if k % 3 == 2: return c(WELL)                                             # dividers
            bar = k // 3
            if bar >= level: return c(GLOW_DIM) if k % 3 == 1 else c(0x1B2640)
            if k % 3 == 1: return c(0xD6F6FF) if x in (5, 6) else c(GLOW)              # lit bar: bright top row
            return c(0x4FB8E0)
        return casing(x, y, 3)
    return px


# the machining table: a steel workbench. Top: a framed work plate with the 4x2 grid sunk into it. Side: a thick lip
# under the top, a drawer with a pull between two legs, a stretcher bar near the floor. Bottom: legs and a plate.
ST_HI, ST_LIT, ST, ST_LO, ST_SHADE, ST_DARK = 0xA7A2A6, 0x8A8489, 0x6C666B, 0x55505A, 0x3E3A44, 0x232029


def steel(x, y, s):
    return c(ST) if noise(x, y, s) < 0.85 else c(ST_LIT)


def plate(x, y):
    """The table top's steel: one shade with a few bright flecks, matching the side's top rows."""
    return c(ST_HI) if hashed(x, y, 41) > 0.9 else c(ST_LIT)


def table_top(x, y):
    # plain steel up to the edge, the same shade as the side's top row, so the slab reads as one piece at the corners
    if 2 <= x <= 13 and 2 <= y <= 13:                                                 # the grid: 4x2 sunk cells
        lx, ly = (x - 2) % 3, (y - 2) % 6
        if ly == 0 or lx == 0: return c(ST_DARK)                                      # shadowed wall
        if ly == 5 or lx == 2: return c(ST_LIT)                                       # lit lip
        return c(ST_LO)
    return plate(x, y)


def table_side(x, y):
    if y <= 1: return plate(x, y)                                                     # the top's thick lip, same steel as the top
    if y == 2: return c(ST_LO)
    if y == 3: return c(ST_DARK)                                                      # shadow under the lip
    if x in (1, 2, 13, 14):                                                           # legs, round-ish
        return c({1: ST_LIT, 2: ST_LO, 13: ST_LIT, 14: ST_LO}[x]) if y < 15 else c(ST_DARK)
    if x in (0, 15): return c(ST_DARK)
    if 4 <= y <= 9 and 3 <= x <= 12:                                                  # drawer
        r = bevel(x, y, 3, 4, 12, 9, ST_HI, ST_SHADE)
        if r: return r
        if 6 <= x <= 9 and y == 6: return c(ST_DARK)                                  # pull: a dark slot with a bright bar
        if 6 <= x <= 9 and y == 7: return c(COPPER_HI) if x == 6 else c(COPPER)
        return steel(x, y, 5)
    if y in (12, 13) and 3 <= x <= 12: return c(ST_LIT if y == 12 else ST_LO)        # stretcher bar
    if y == 10: return c(ST_DARK)                                                     # under the drawer
    return c(ST_DARK if y == 15 else 0x2C2933)                                        # the open frame behind


def table_bottom(x, y):
    if 1 <= x <= 3 and 1 <= y <= 3 or 12 <= x <= 14 and 1 <= y <= 3 or 1 <= x <= 3 and 12 <= y <= 14 or 12 <= x <= 14 and 12 <= y <= 14:
        return c(ST_LIT) if x in (1, 12) or y in (1, 12) else c(ST_LO)                # leg feet
    if x in (0, 15) or y in (0, 15): return c(ST_DARK)
    return c(0x2C2933) if noise(x, y, 6) < 0.85 else c(ST_DARK)


# the auto machining table: the same bench with a copper rail and a tool head over the grid, and on each side, where the drawer
# was, a window on the works between two lamps, lit while it runs
def auto_top(x, y):
    if 5 <= x <= 10 and 5 <= y <= 10:                                                 # the tool head, riding the rail
        if x == 10 or y == 10: return c(ST_DARK)                                      # its drop shadow
        r = bevel(x, y, 5, 5, 9, 9, ST_HI, ST_SHADE)
        if r: return r
        return c(GLOW) if (x, y) == (7, 7) else c(ST_LO)
    if y in (7, 8) and 1 <= x <= 14: return c(EDGE) if x in (1, 14) else c(COPPER_HI if y == 7 else COPPER)
    if y == 9 and 2 <= x <= 13: return c(PORT_DARK)                                   # the rail's shadow
    return table_top(x, y)


WHEEL = [".##.", "#..#", "#..#", ".##."]


def auto_side(lit):
    def px(x, y):
        if 4 <= y <= 9 and 3 <= x <= 12:
            r = bevel(x, y, 3, 4, 12, 9, ST_HI, ST_SHADE)
            if r: return r
            if x in (4, 11): return c((0xD6F6FF if y == 5 else GLOW) if lit else GLOW_DIM) if y in (5, 6) else c(ST_LO)
            if x in (5, 10): return c(ST_LO)
            return c(WELL) if WHEEL[y - 5][x - 6] == "." else c(COPPER_HI if y in (5, 6) else COPPER)
        return table_side(x, y)
    return px


def battery(x, y):
    """A standing lithium cell: copper cap on top, silver body with a blue band, dark outline."""
    if not (5 <= x <= 10 and 1 <= y <= 14): return T
    if y == 1: return c(EDGE) if 7 <= x <= 8 else T                                    # terminal nub
    if y == 2: return c(EDGE) if 6 <= x <= 9 else T
    if y == 3: return c(EDGE) if x in (5, 10) else c(COPPER_HI) if x == 6 else c(COPPER)
    if y == 14: return c(EDGE) if 6 <= x <= 9 else T
    if x in (5, 10): return c(EDGE)
    if 8 <= y <= 10: return c(0x5D8BD6) if x != 6 else c(0x9CC0F2)                       # charge band
    return c(LI_HI) if x == 6 else c(LI) if x in (7, 8) else c(LI_LO)


# copper dust: grayscale (the block color provider tints it by POWER). Loose metal grains like redstone's flecks, but
# a little denser and with bright glints so it reads as copper. Lines run north-south down the middle like vanilla's;
# the dot is a small heap.
def hashed(x, y, seed):
    """A well-mixed 0..1 per pixel (noise() shows patterns at this density)."""
    h = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65536.0


def grain(x, y, seed):
    n = hashed(x, y, seed)
    return (255, 255, 255, 255) if n < 0.12 else (150, 150, 150, 255) if n > 0.8 else (205, 205, 205, 255)


def dust_line(seed):
    def px(x, y):
        core = x in (7, 8)
        edge = x in (6, 9)
        keep = hashed(x, y, seed + 7)
        if (core and keep < 0.72) or (edge and keep < 0.3): return grain(x, y, seed)
        return (0, 0, 0, 0)
    return px


def dust_dot(x, y):
    dx, dy = x - 7.5, y - 7.5
    r = (dx * dx + dy * dy) ** 0.5
    keep = hashed(x, y, 31)
    if r < 2.2 and keep < 0.85 or r < 3.7 and keep < 0.45: return grain(x, y, 5)
    return (0, 0, 0, 0)


# the copper port a machine shows where dust touches it: a flat overlay drawn right on the machine's face (port_side
# model, cutout layer), transparent elsewhere. A socket sunk into the casing: dark outline, shadowed top-left
# wall, copper ring lit on the bottom-right, a dark contact hole. Bottom middle, x5..10 y10..15.
PORT_DARK, PORT_HOLE = 0x6B3510, 0x14172A


def socket(lx, ly, w, h):
    if lx in (0, w - 1) or ly in (0, h - 1): return c(EDGE)
    if lx == 1 or ly == 1: return c(PORT_DARK)                                         # wall in shadow
    if 2 <= lx <= w - 3 and 2 <= ly <= h - 3: return c(PORT_HOLE)
    return c(COPPER_HI) if lx == w - 2 and ly == h - 2 else c(COPPER)                   # lit copper lip


def port(x, y):
    if 5 <= x <= 10 and 10 <= y <= 15: return socket(x - 5, y - 10, 6, 6)
    return T


FILES = {
    "block/port.png": port,
    "block/copper_dust_line0.png": dust_line(1),
    "block/copper_dust_line1.png": dust_line(2),
    "block/copper_dust_dot.png": dust_dot,
    "item/lithium_battery.png": battery,
    "block/battery_buffer_side.png": side,
    "block/machining_table_top.png": table_top,
    "block/machining_table_side.png": table_side,
    "block/machining_table_bottom.png": table_bottom,
    "block/auto_machining_table_top.png": auto_top,
    "block/auto_machining_table_side.png": auto_side(False),
    "block/auto_machining_table_side_on.png": auto_side(True),
    "block/battery_buffer_top.png": top,
    **{f"block/battery_buffer_front_{n}.png": front(n) for n in range(5)},
}


# empty-slot silhouettes for the machine screens, like vanilla's empty armor slots: the alpha outline of an item
# texture in one flat gray a step darker than the slot (#8B8B8B). "mod:" sources are this mod's own item textures.
SLOT_GRAY = (0x6E, 0x6E, 0x6E, 255)
SILHOUETTES = {"gui/slot_fuel.png": "coal", "gui/slot_battery.png": "mod:lithium_battery", "gui/slot_ingot.png": "iron_ingot"}


def silhouettes():
    import glob, zipfile
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    from gen_item_textures import read_png  # handles vanilla's palette PNGs
    jar = glob.glob(str(ROOT / ".gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged-*/*/minecraft-merged-*-v2.jar"))
    if not jar: sys.exit("Minecraft jar not found; run ./gradlew :cheloniculture:genSources once first")
    z = zipfile.ZipFile(jar[0])
    for name, src in SILHOUETTES.items():
        data = (TEX / f"item/{src[4:]}.png").read_bytes() if src.startswith("mod:") else z.read(f"assets/minecraft/textures/item/{src}.png")
        w, h, px = read_png(data)
        (TEX / name).parent.mkdir(parents=True, exist_ok=True)
        write_png(TEX / name, lambda x, y, px=px: SLOT_GRAY if px[y][x][3] > 0 else (0, 0, 0, 0))
        print("wrote", name)


# gems: one ramp each from the outline to the glint, shared by the ore chips and the dust (the gems and their raw lumps
# come from tools/gen_item_textures.py)
RUBY = {"O": 0x4A0A1E, "d": 0x6A0E26, "g": 0x84122E, "m": 0xC22848, "M": 0xE03A5A, "H": 0xF0627A, "s": 0xFFC8D0}  # raw ruby's ramp
SAPPHIRE = {"O": 0x11104C, "d": 0x1A1A6C, "g": 0x2A2CA4, "m": 0x3A42D6, "M": 0x5664F2, "H": 0x98A4FF, "s": 0xE6EAFF}  # raw sapphire's

# ore chips: (x, y) of each chip's top-left and its shape; O is the dark rim the stone shows around a set gem
CHIP_SHAPES = {
    "big": [".Hm.", "HMmd", "mmgO", ".dO."],
    "mid": ["Hm.", "MgO", ".O."],
    "dot": ["Hd", "dO"],
}
RUBY_CHIPS = [(2, 2, "big"), (10, 3, "mid"), (6, 8, "big"), (12, 10, "dot"), (1, 11, "mid"), (11, 13, "dot")]

# sapphires sit as six-sided crystals, upright or lying, where rubies are round
CHIP_SHAPES |= {
    "tall": [".H.", "sMm", "HMg", "Mmg", "mgd", ".O."],
    "flat": [".HHM.", "sMmgO", ".dOO."],
    "chip": ["sm", "gO"],
}
SAPPHIRE_CHIPS = [(3, 1, "tall"), (9, 3, "flat"), (1, 9, "flat"), (9, 8, "tall"), (13, 12, "chip"), (5, 13, "chip"), (14, 7, "chip")]


def ore(base, chips, ramp):
    """Vanilla stone or deepslate with gem chips pressed into it."""
    grid = [[base[y][x] for x in range(16)] for y in range(16)]
    for cx, cy, shape in chips:
        for dy, row in enumerate(CHIP_SHAPES[shape]):
            for dx, ch in enumerate(row):
                if ch != "." and 0 <= cx + dx < 16 and 0 <= cy + dy < 16: grid[cy + dy][cx + dx] = c(ramp[ch])
    return lambda x, y: grid[y][x]


# scrantonum's olive gray with its ingot's violet in the shade (gen_paratech_textures.py); belongs to the synergy with Paratech
SCRANTONUM = [0x33242F, 0x54403F, 0x746453, 0x94855F, 0xB3A27A, 0xD2C49C, 0xF2EACC]
SYN_PARATECH = ROOT / "synergies/syn_paratech_rubies/src/main/resources/assets/syn_paratech_rubies/textures"
LITHIUM = [0x2E2F48, 0x4B4D6E, 0x6F7399, 0x989DC4, 0xBCC2E6, 0xDDE1F8, 0xFFFFFF]  # raw lithium's violet-gray


def recolor(px, ramp):
    """Map an item's brightness onto a ramp (dark outline to glint), keeping its alpha."""
    lum = [0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2] for row in px for p in row if p[3] > 0]
    lo, hi = min(lum), max(lum)
    def f(x, y):
        r, g, b, a = px[y][x]
        if a == 0: return T
        t = (0.299 * r + 0.587 * g + 0.114 * b - lo) / max(1, hi - lo)
        return (*c(ramp[min(len(ramp) - 1, round(t * (len(ramp) - 1)))])[:3], a)
    return f


def dusts_and_ores():
    import glob, zipfile
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    from gen_item_textures import read_png
    jar = glob.glob(str(ROOT / ".gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged-*/*/minecraft-merged-*-v2.jar"))
    if not jar: sys.exit("Minecraft jar not found; run ./gradlew :cheloniculture:genSources once first")
    z = zipfile.ZipFile(jar[0])
    iron_dust = read_png((TEX / "item/iron_dust.png").read_bytes())[2]
    out = {"item/ruby_dust.png": recolor(iron_dust, [RUBY[k] for k in "OdgmMHs"]), "item/sapphire_dust.png": recolor(iron_dust, [SAPPHIRE[k] for k in "OdgmMHs"]),
           "item/lithium_dust.png": recolor(iron_dust, LITHIUM), str(SYN_PARATECH / "item/scrantonum_dust.png"): recolor(iron_dust, SCRANTONUM)}
    for gem, chips, ramp in (("ruby", RUBY_CHIPS, RUBY), ("sapphire", SAPPHIRE_CHIPS, SAPPHIRE)):
        for prefix, base in (("", "stone"), ("deepslate_", "deepslate")):
            out[f"block/{prefix}{gem}_ore.png"] = ore(read_png(z.read(f"assets/minecraft/textures/block/{base}.png"))[2], chips, ramp)
    for name, px in out.items():
        write_png(TEX / name, px)
        print("wrote", name)
    return list(out)


if __name__ == "__main__":
    for name, px in FILES.items():
        write_png(TEX / name, px)
        print("wrote", name)
    silhouettes()
    made = dusts_and_ores()
    if "--sheet" in sys.argv:
        out = sys.argv[sys.argv.index("--sheet") + 1]
        subprocess.run(["magick", *[str(TEX / n) for n in [*FILES, *made]], "+append", "-filter", "point", "-resize", "1600%", out], check=True)
        print("sheet", out)
