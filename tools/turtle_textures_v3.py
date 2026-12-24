"""Second playtest pass: reworked variants, animation frames, item icons and the surfaces for the 3D parts.
Used by gen_turtle_textures.py (run that, not this)."""
import math, struct, zipfile, zlib

from turtle_textures_v2 import TOP, decode_png, shade, average

ANIMATED = ("lava", "fire", "water")
FRAMES = 8


def png(path, px):
    h, w = len(px), len(px[0])
    raw = b"".join(b"\x00" + b"".join(bytes(p) for p in row) for row in px)
    def ch(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)) + ch(b"IDAT", zlib.compress(raw, 9)) + ch(b"IEND", b""))


def build(g, palettes, details):
    """Overrides entries of palettes/details; returns {animated type: [detail per frame]}."""
    pal, put, shell, speckle, clumps, hexc, h01, inside, blob = (g[k] for k in
        ("pal", "put", "shell", "speckle", "clumps", "hexc", "h01", "inside", "blob"))
    jar = zipfile.ZipFile(g["minecraft_jar"]())
    SHELL, HEAD = g["SHELL"], g["HEAD"]

    def load(path): return decode_png(jar.read(f"assets/minecraft/textures/{path}.png"))
    def tile(path, frame=0):
        px = load(path)
        top = (frame % max(1, len(px) // 16)) * 16
        return [r[:16] for r in px[top:top + 16]]
    def region(path, x, y, w, h): return [r[x:x + w] for r in load(path)[y:y + h]]
    def opaque(px): return [p[:3] for r in px for p in r if p[3] > 200]
    def base_of(rgb): return pal(shade(rgb, 1.2), shade(rgb, 0.45), shade(rgb, 1.45), shade(rgb, 0.8))

    def tiled(tex, shaded=True, head=True):
        th, tw = len(tex), len(tex[0])
        def f(out, cls, p):
            for x, y, i in shell(cls):
                if not head and inside(x, y, HEAD): continue
                c = tex[y % th][x % tw]
                put(out, x, y, shade(c[:3], 1.12 - 0.06 * i if shaded else 1.0))
        return f

    def both(*fs):
        def f(out, cls, p):
            for each in fs: each(out, cls, p)
        return f

    def centered(sprite, scale=1):
        """Stamp a texture region onto the top of the shell."""
        h, w = len(sprite) * scale, len(sprite[0]) * scale
        x0, y0 = TOP[0] + (TOP[2] - TOP[0] - w) // 2, TOP[1] + (TOP[3] - TOP[1] - h) // 2
        def f(out, cls, p):
            for dy in range(h):
                for dx in range(w):
                    c = sprite[dy // scale][dx // scale]
                    if c[3] > 100: put(out, x0 + dx, y0 + dy, tuple(c[:3]))
        return f

    def define(name, rgb, *layers, eye=0xFFFFFF):
        palettes[name] = {**base_of(rgb), "eye": eye}
        details[name] = both(*layers)

    # wooden: bark plates with straight grain, no rings
    bark, planks = tile("block/oak_log"), tile("block/oak_planks")
    def wood(out, cls, p):
        for x, y, i in shell(cls):
            plank = TOP[0] + 3 <= x < TOP[2] - 3 and TOP[1] + 2 <= y < TOP[3] - 2
            c = planks[x % 16][y % 16] if plank else bark[y % 16][x % 16]  # planks run head to tail
            put(out, x, y, shade(c[:3], 1.1 - 0.05 * i))
    define("wooden", average([[c[:3] for c in r] for r in planks]), wood)

    # animated: lava, water, fire
    frames = {}
    def animated(name, rgb, make, eye):
        palettes[name] = {**base_of(rgb), "eye": eye}
        frames[name] = [make(k) for k in range(FRAMES)]
        details[name] = frames[name][0]
    crust = tile("block/blackstone")
    def lava_frame(k):
        lava = tile("block/lava_still", k * 2)
        def f(out, cls, p):
            for x, y, i in shell(cls):
                molten = not blob(x, y, "lavacrust", cell=5, p=0.35)
                put(out, x, y, shade((lava if molten else crust)[y % 16][x % 16][:3], 1.08 - 0.03 * i))
        return f
    animated("lava", (220, 90, 10), lava_frame, 0xFFF080)

    def water_frame(k):
        water = tile("block/water_still", k * 3)
        def f(out, cls, p):
            for x, y, i in shell(cls):
                c = water[y % 16][x % 16]
                put(out, x, y, shade((c[0] * 0x3F // 255, c[0] * 0x76 // 255, min(255, c[0] * 0xE4 // 170)), 1.15 - 0.05 * i))
        return f
    animated("water", (48, 96, 200), water_frame, 0xE0F4FF)

    def fire_frame(k):
        flow = tile("block/lava_still", k * 2)  # the lava's slow churn, recolored into flame
        lums = sorted(sum(c[:3]) for r in flow for c in r)
        ramp = [(150, 30, 0), (214, 66, 0), (250, 120, 8), (255, 176, 30), (255, 228, 90)]
        def f(out, cls, p):
            for x, y, i in shell(cls):
                c = flow[(y + 7) % 16][(x + 5) % 16]
                put(out, x, y, shade(ramp[min(4, lums.index(sum(c[:3])) * 5 // len(lums))], 1.06 - 0.03 * i))
        return f
    animated("fire", (230, 110, 10), fire_frame, 0xFFF060)

    # a smattering of the nether
    parts = [tile("block/netherrack"), tile("block/lava_still"), tile("block/nether_bricks"), tile("block/blackstone"),
             tile("block/netherrack"), tile("block/polished_blackstone_bricks")]
    def nether(out, cls, p):
        for x, y, i in shell(cls):
            k = int(h01("neth", (x + int(h01("nj", y // 3) * 3)) // 5, (y + int(h01("ni", x // 4) * 3)) // 5) * len(parts))
            put(out, x, y, shade(parts[k][y % 16][x % 16][:3], 1.12 - 0.05 * i))
    define("nether", (110, 36, 36), nether, eye=0xFFB040)

    ice = tile("block/ice")
    define("ice", average([[c[:3] for c in r] for r in ice]), tiled([[(*c[:3], 255) for c in r] for r in ice]), eye=0xF0FCFF)

    # hide: a sea turtle's own scales, made of leather
    def leather(out, cls, p):
        def seed(cx, cy): return (cx * 5 + h01("sx", cx, cy) * 3 + (cy % 2) * 2.5, cy * 5 + h01("sy", cx, cy) * 3)
        for x, y, i in shell(cls):
            near = sorted((math.hypot(x - sx, y - sy), cx, cy) for cx in range(x // 5 - 2, x // 5 + 2) for cy in range(y // 5 - 2, y // 5 + 2) for sx, sy in [seed(cx, cy)])
            edge = near[1][0] - near[0][0] < 0.8
            tone = 0.92 + h01("cell", near[0][1], near[0][2]) * 0.22 + (h01("grain", x, y) - 0.5) * 0.1
            rgb = (82, 48, 24) if edge else tuple(min(255, int(v * tone)) for v in (146, 96, 54))
            put(out, x, y, shade(rgb, 1.14 - 0.06 * i))
    palettes["fur"] = pal(0xB8844C, 0x4A2A10, 0xD8B884, 0x8C6C44, 0x2A1808)
    details["fur"] = leather

    # meat: patchwork of the raw meats
    meats = [opaque(load(f"item/{n}")) for n in ("beef", "porkchop", "chicken", "mutton", "rabbit")]
    meats = [sorted(m, key=sum)[len(m) // 6: -len(m) // 8] for m in meats]  # drop outlines and glints
    def meat(out, cls, p):
        for x, y, i in shell(cls):
            cx, cy = (x + (y // 6) * 3) // 6, y // 6
            m = meats[(cx + cy * 2) % len(meats)]
            band = ((x + y // 2) // 2) % 4
            put(out, x, y, shade(m[int((band / 4 + h01("meat", x, y) * 0.22) * len(m)) % len(m)], 1.08 - 0.03 * i))
    define("meat", (204, 90, 90), meat)

    # undead: zombie skin with a torn shirt
    zhead, zbody = region("entity/zombie/zombie", 8, 8, 8, 8), region("entity/zombie/zombie", 20, 20, 8, 12)
    def undead(out, cls, p):
        for x, y, i in shell(cls):
            shirt = blob(x, y, "shirt", cell=7, p=0.45) and not inside(x, y, HEAD)
            c = zbody[y % 8][x % 8] if shirt else zhead[y % 3][x % 8]
            put(out, x, y, shade(c[:3], 1.1 - 0.04 * i))
    define("undead", (80, 125, 62), undead, eye=0x101010)

    wskull = region("entity/skeleton/wither_skeleton", 8, 8, 8, 8)
    def wither_head(out, cls, p):
        for y in range(11):
            for x in range(28):
                if cls[y][x]: put(out, x, y, shade(wskull[y % 3][x % 8][:3], 1.0))
    define("wither", (52, 52, 54), speckle("wi", 0x48484A, 0x1C1C1E, 0.12, 0.12), wither_head, centered(wskull, 2), eye=0xB0B0B0)

    rod = sorted(opaque(region("entity/blaze", 0, 16, 8, 10)), key=sum)
    def blaze(out, cls, p):  # the blaze's palette in rising streaks, with embers and smoke; no face
        for x, y, i in shell(cls):
            streak = (h01("col", x // 2) * 7 + y) % 9 / 9
            c = rod[min(len(rod) - 1, int((streak * 0.75 + h01("blz", x, y) * 0.25) * len(rod)))]
            if h01("smoke", x // 2, y // 3) < 0.07: c = (70, 52, 40)
            put(out, x, y, shade(c, 1.1 - 0.04 * i))
    define("blazing", (230, 170, 30), blaze, eye=0x402000)

    ghast = load("entity/ghast/ghast")  # only its pale skin is used
    s = len(ghast) // 32
    face = [[ghast[(16 + y) * s][(16 + x) * s] for x in range(16)] for y in range(16)]
    skin = [[ghast[y * s][(16 + x) * s] for x in range(16)] for y in range(16)]
    def tears(out, cls, p):
        mid_y = TOP[1] + (TOP[3] - TOP[1] - 16) // 2
        x0 = TOP[0] + (TOP[2] - TOP[0] - 16) // 2
        for ex in (x0 + 3, x0 + 12):  # streams running from both eyes down the face
            for k, y in enumerate(range(mid_y + 8, TOP[3] - 1)):
                put(out, ex, y, 0x4C9CE8 if k % 3 else 0xA8E0FF)
                if k % 4 == 3: put(out, ex + 1, y, 0x70B8F4)
    define("crying", (222, 222, 222), tiled(skin), tears, eye=0x4C9CE8)

    ender = [[(16, 16, 20)] * 16 for _ in range(16)]
    def end_skin(out, cls, p):
        for x, y, i in shell(cls):
            r = h01("ender", x, y)
            put(out, x, y, 0x0C0C10 if r < 0.45 else 0x161618 if r < 0.92 else 0x2A1C34)
    def eyes(out, cls, p):  # the turtle's own eyes, glowing
        for y in range(11):
            for x in range(28):
                if out[y][x][:3] == g["EYE_DARK"]: put(out, x, y, 0xCC00FA)
    define("ender", (22, 22, 26), end_skin, eyes, eye=0xE079FA)

    flat = lambda n, hi, lo: speckle(n, hi, lo, 0.06, 0.06)
    define("large", (98, 160, 86), flat("lg", 0x84C878, 0x2C6C34), clumps("lgp", [0x4C8C44, 0x3C7434], 6, 0.5))
    define("small", (170, 224, 150), flat("sm", 0xE0FCD0, 0x7CB070))

    def yin(x, y):
        """Color of the symbol at top-of-shell pixel (x, y); it fills the whole top."""
        cx, cy = (TOP[0] + TOP[2]) / 2, (TOP[1] + TOP[3]) / 2
        rx, ry = (TOP[2] - TOP[0]) / 2, (TOP[3] - TOP[1]) / 2
        dx, dy = (x + 0.5 - cx) / rx, (y + 0.5 - cy) / ry
        white = dx < 0
        if math.hypot(dx, dy + 0.5) <= 0.5: white = True
        if math.hypot(dx, dy - 0.5) <= 0.5: white = False
        if math.hypot(dx, dy + 0.5) <= 0.17: white = False
        if math.hypot(dx, dy - 0.5) <= 0.17: white = True
        return (238, 238, 238) if white else (24, 24, 30)
    def order(out, cls, p):
        x0, y0, x1, y1 = TOP
        for x, y, i in shell(cls):
            if inside(x, y, HEAD): continue
            # ModelPart's box layout: texture column x0 is the +x edge of the top, x1-1 the -x edge
            if 7 <= x < 13 and y >= y0: tx, ty, depth = x1 - 1, y, x - 7                  # -x wall
            elif 32 <= x < x0 and y >= y0: tx, ty, depth = x0, y, x0 - 1 - x              # +x wall
            elif 13 <= x < 32 and 37 <= y < y0: tx, ty, depth = x1 - 1 - (x - 13), y0, y0 - y   # head end
            elif 32 <= x < 51 and 37 <= y < y0: tx, ty, depth = x1 - 1 - (x - 32), y1 - 1, y0 - y  # tail end
            else: tx, ty, depth = min(max(x, x0), x1 - 1), min(max(y, y0), y1 - 1), 0
            put(out, x, y, shade(yin(tx, ty), 1.0 - 0.04 * depth))
        # left flippers are on the +x (white) half, right flippers on the -x (black) half
        for boxes, rgb in (([(27, 24, 63, 30), (1, 12, 27, 23)], (238, 238, 238)), ([(27, 30, 63, 36), (1, 23, 27, 34)], (24, 24, 30))):
            for y in range(64):
                for x in range(128):
                    if cls[y][x] and inside(x, y, boxes): put(out, x, y, shade(rgb, 1.0 - 0.02 * cls[y][x][1]))
    define("order", (150, 150, 156), order)

    # the world turtle: an old sea turtle; the elephants and the disc are 3D parts
    define("world", (74, 104, 92), clumps("wld", [0x4C6C5C, 0x6C8474, 0x3C5448], 5, 0.45))

    def suit(out, cls, p):
        for x, y, i in shell(cls):
            if inside(x, y, HEAD): continue
            put(out, x, y, shade((36, 40, 56), 1.12 - 0.05 * i))
            if x % 4 == 0 and inside(x, y, [TOP]): put(out, x, y, 0x30364C)  # pinstripes
    palettes["employed"] = pal(0x9CC490, 0x24442C, 0xE8E8E8, 0x98A0A8)
    details["employed"] = suit

    # the fighters wear their gear as 3D parts, so no emblem on the shell
    define("barbarian", (160, 100, 46), clumps("barb", [0x8C5424, 0xA86C30], 4, 0.35))
    define("warrior", (112, 118, 132), clumps("war", [0x5C6270, 0x747A88], 5, 0.4), eye=0xFF8030)
    define("knight", (160, 170, 190), flat("kn", 0xE0E8F8, 0x6C7488), eye=0x80C0FF)
    define("ranger", (70, 110, 46), clumps("rng", [0x3C6420, 0x6C9844, 0x4C3C1C], 4, 0.4))
    define("winged_knight", (190, 198, 222), flat("wk", 0xF4F8FF, 0x8C98B8), eye=0x80C0FF)
    define("winged_ranger", (136, 170, 100), clumps("wr", [0x6C9844, 0xC8E0A8], 4, 0.35))
    palettes["pegasus"] = pal(0xF4F0FF, 0x8478B0, 0xFFF8E8, 0xC8BCA8, 0x90C8FF)
    details["pegasus"] = both(flat("peg", 0xFFFFFF, 0xC8C0E8), details["_saddle_shadow"])
    del details["_saddle_shadow"]
    del palettes["mount_saddled"], details["mount_saddled"]
    def miner(out, cls, p):
        for x, y, i in shell(cls):
            if inside(x, y, HEAD): continue
            rim = inside(x, y, [TOP]) and min(x - TOP[0], TOP[2] - 1 - x, y - TOP[1], TOP[3] - 1 - y) < 2
            if rim: c = (240, 184, 24) if (x + y) // 2 % 2 == 0 else (34, 34, 36)  # hazard band
            else:
                c = (128, 118, 104) if h01("ore", x // 2, y // 2) > 0.08 else (92, 220, 212)
                if (x - TOP[0]) % 6 == 2 and (y - TOP[1]) % 6 == 2: c = (206, 208, 214)  # rivets
            put(out, x, y, shade(c, 1.08 - 0.05 * i))
    palettes["mining"] = pal(0x8CAC5C, 0x2C4418, 0xD0B888, 0x846C44)
    details["mining"] = both(miner, details["_chest_shadow"])

    # farmer: an ordinary turtle shell wearing denim overalls on its hind end: the overalls cover the back half of the shell
    # (top, sides and rear face) and both hind legs, with a stitched waistband, a back pocket and turned-up cuffs; the straps
    # over the front "shoulders", the brass buttons and the straw hat are 3D parts. UVs are the vanilla turtle model's.
    def overalls(out, cls, p):
        def denim(x, y, k=1.0):
            c = (60, 92, 150) if (x + y) % 3 else (48, 76, 128)      # twill
            if h01("den", x, y) > 0.86: c = (84, 116, 172)            # faded threads
            put(out, x, y, shade(c, k))
        stitch = (226, 150, 52)
        top0, half = 43, 53                       # shell rows run head (43) to tail (63); the overalls start halfway
        for y in range(half, 63):
            for x in range(38, 57): denim(x, y, 1.08)                  # top of the shell
            for x in list(range(7, 13)) + list(range(32, 38)): denim(x, y, 0.95)  # its sides
        for x in list(range(7, 13)) + list(range(32, 38)) + list(range(38, 57)):
            put(out, x, half, (40, 62, 104))                           # waistband
            if x % 2 == 0: put(out, x, half + 1, stitch)
        for y in range(37, 43):
            for x in range(32, 51): denim(x, y, 0.95)                  # the shell's rear face
        for x in range(43, 52):                                        # back pocket, stitched round
            for y in range(56, 62):
                edge = x in (43, 51) or y in (56, 61)
                if edge and (x + y) % 2 == 0: put(out, x, y, stitch)
        for v in (12, 23):                                             # hind legs (4x1x10 boxes at u=1)
            for y in range(v, v + 10):
                for x in range(11, 19): denim(x, y, 1.0 if x < 15 else 0.85)
                for x in range(11, 19):
                    if y >= v + 8: put(out, x, y, (96, 128, 184) if y == v + 8 else (84, 116, 172))  # cuffs
            for x in range(1, 29):
                denim(x, v + 10, 0.9)
    palettes["farmer"] = pal(0x8CAC5C, 0x2C4418, 0xD0B888, 0x846C44)
    details["farmer"] = both(details["_chest_shadow"], overalls)
    del details["_chest_shadow"]

    # storage: the turtle IS a chest (the shell is drawn as a vanilla chest), so head, flippers and belly are chest wood too,
    # with the chest's dark trim along every edge
    chest = load("entity/chest/normal")
    wood = [[tuple(c[:3]) for c in r[30:40]] for r in chest[2:12]]   # the lid's outside, inside its rim: plain grain
    trim = (58, 38, 16)
    def storage(out, cls, p):
        for y in range(64):
            for x in range(128):
                if not cls[y][x]: continue
                kind, i = cls[y][x]
                edge = any(not (0 <= x + dx < 128 and 0 <= y + dy < 64) or out[y + dy][x + dx][3] == 0
                           for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                c = trim if edge else wood[y % len(wood)][x % len(wood[0])]
                put(out, x, y, shade(c, (1.1 - 0.05 * i) if kind == "green" else (1.2 - 0.05 * i)))
    define("storage", (160, 116, 60), storage)

    # multicolor block turtles: one look each, a patchwork of all sixteen colors (they drop any of them, like the rainbow)
    dyes = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple",
            "blue", "brown", "green", "red", "black"]
    top_texel = g["top_texel"]
    def patchwork(kind, seed, cell):
        texes = [tile(f"block/{d}_{kind}") for d in dyes]
        def f(out, cls, p):
            for x, y, i in shell(cls):
                tx, ty = top_texel(x, y) or (x, y)  # walls continue the patch above them
                cx, cy = (tx - TOP[0]) // cell, (ty - TOP[1]) // cell
                # every one of the 16 colors shows on the shell top, and no two neighbors match
                k = (5 * cx + 3 * cy) % 16 if cell == 4 else (4 * cy + (cx + cy) % 4) % 16
                put(out, x, y, shade(texes[k][y % 16][x % 16][:3], 1.08 - 0.04 * i))
        return f
    define("wool", (220, 200, 180), patchwork("wool", "woolp", 4))
    define("stained_terracotta", (160, 90, 60), patchwork("terracotta", "terp", 5))
    define("stained_glass", (170, 190, 170), patchwork("stained_glass", "sgp", 5), eye=0xF0FCFF)
    for name, tex in (("terracotta", "terracotta"), ("clay", "clay")):
        define(name, average([[c[:3] for c in r] for r in tile(f"block/{tex}")]), tiled(tile(f"block/{tex}")))

    # glass: pale panes with the block's white frame and glints, each pane outlined
    pane = [[c[:3] if c[3] > 100 else (206, 232, 238) for c in r] for r in tile("block/glass")]
    define("glass", (200, 228, 236), tiled(pane), eye=0xF0FCFF)

    # slime: the slime block's green jelly, with a darker core showing through the shell's top
    jelly = tile("block/slime_block")
    def slime(out, cls, p):
        for x, y, i in shell(cls):
            rim = min(x - TOP[0], TOP[2] - 1 - x, y - TOP[1], TOP[3] - 1 - y) if inside(x, y, [TOP]) else 0
            put(out, x, y, shade(jelly[y % 16][x % 16][:3], (0.72 if rim >= 5 else 0.86 if rim == 4 else 1.1) - 0.04 * i))
    define("slime", (112, 192, 92), slime)

    # arthropod: a spider's hide with red eyes and a red hourglass on its back
    spider = region("entity/spider/spider", 13, 14, 8, 8)  # the top of its abdomen
    def arthropod(out, cls, p):
        for x, y, i in shell(cls): put(out, x, y, shade(spider[y % 8][x % 8][:3], 1.16 - 0.05 * i))
        x0, x1 = TOP[0], TOP[2] - 1
        for k in range(4):  # the hourglass
            for y in (TOP[1] + 6 + k, TOP[1] + 13 - k):
                for x in range(x0 + 6 + k, x1 - 5 - k): put(out, x, y, shade((150, 24, 24), 1.0 - 0.05 * k))
    define("arthropod", (74, 62, 54), arthropod, eye=0xE01010)

    # barrel: like the storage turtle, all barrel (the shell is drawn as the vanilla block); its own staves and iron hoops
    staves, hoop = tile("block/barrel_side"), (62, 62, 66)
    def barrel(out, cls, p):
        for y in range(64):
            for x in range(128):
                if not cls[y][x]: continue
                kind, i = cls[y][x]
                c = hoop if x % 8 == 0 and inside(x, y, [(0, 0, 63, 36)]) else staves[y % 16][x % 16][:3]
                put(out, x, y, shade(c, (1.12 if kind == "green" else 1.2) - 0.05 * i))
    define("barrel", (126, 92, 52), barrel)
    palettes["large_storage"], details["large_storage"] = palettes["storage"], storage

    # warehouse: concrete with a painted yellow edge; the building on top is 3D parts
    concrete = tile("block/light_gray_concrete")
    def yard(out, cls, p):
        for x, y, i in shell(cls):
            if inside(x, y, HEAD): continue
            edge = inside(x, y, [TOP]) and min(x - TOP[0], TOP[2] - 1 - x, y - TOP[1], TOP[3] - 1 - y) == 0
            put(out, x, y, shade((240, 184, 24) if edge else concrete[y % 16][x % 16][:3], 1.0 - 0.04 * i))
    define("warehouse", (140, 148, 156), yard)
    return frames


def extras(g, assets):
    """Item icons and the little textures the 3D parts are drawn with."""
    h01 = g["h01"]
    jar = zipfile.ZipFile(g["minecraft_jar"]())
    def load(path): return decode_png(jar.read(f"assets/minecraft/textures/{path}.png"))
    clear = (0, 0, 0, 0)

    def raw(fluid, tint, name):
        """A stone lump (raw iron's silhouette) with pockets of liquid that flows."""
        shape, stone, strip = load("item/raw_iron"), load("block/stone"), load(fluid)
        out = []
        for frame in range(16):
            top = (frame * 2 % (len(strip) // 16)) * 16
            for y in range(16):
                row = []
                for x in range(16):
                    if shape[y][x][3] < 100: row.append(clear); continue
                    lum = sum(shape[y][x][:3]) / 3 / 160
                    pocket = g["blob"](x, y, name, cell=5, p=0.7)
                    c = strip[top + y][x][:3] if pocket else stone[y][x][:3]
                    if tint and pocket: c = tuple(min(255, c[0] * k // 170) for k in tint)
                    row.append((*(max(0, min(255, int(v * (0.55 + 0.5 * lum)))) for v in c), 255))
                out.append(row)
        png(assets / f"textures/item/{name}.png", out)
        (assets / f"textures/item/{name}.png.mcmeta").write_text('{"animation": {"frametime": 4}}\n')

    raw("block/lava_still", None, "raw_lava")
    raw("block/water_still", (0x3F, 0x76, 0xE4), "raw_water")
    bone = load("item/bone")
    png(assets / "textures/item/wither_bone_fragment.png",
        [[(*(v * 2 // 7 for v in bone[y][x][:3]), 255) if bone[y][x][3] > 100 and abs(x - y) % 16 >= 0 and 4 <= x < 13 and 3 <= y < 13 else clear
          for x in range(16)] for y in range(16)])
    rod = load("item/blaze_rod")
    png(assets / "textures/item/blaze_splinter.png",
        [[tuple(rod[y][x]) if 4 <= x < 12 and 4 <= y < 12 else clear for x in range(16)] for y in range(16)])

    pearl = load("item/ender_pearl")
    png(assets / "textures/item/ender_fragment.png",
        [[tuple(pearl[y][x]) if x + y < 15 and abs(x - y) < 6 else clear for x in range(16)] for y in range(16)])

    def block16(n, tint=None, frame=0):
        px = load(f"block/{n}")
        top = frame % (len(px) // 16) * 16
        rows = [r[:16] for r in px[top:top + 16]]
        return [[(*((c[k] * (tint >> (16 - 8 * k) & 255) // 255 for k in range(3)) if tint else c[:3]), 255 if c[3] > 40 else 0) for c in r] for r in rows]
    def surface(name, tex): png(assets / f"textures/entity/gear/{name}.png", [[tex[y % 16][x % 16] for x in range(64)] for y in range(64)])
    for k in range(8):  # water flows; it is grayscale in the jar, so give it the ocean tint
        surface(f"ocean_f{k}", [[(*c[:3], 255) for c in r] for r in block16("water_still", 0x4C86F8, k * 3)])
    surface("land", block16("grass_block_top", 0x7CBD6B))
    surface("mountain", block16("stone"))
    surface("snow", block16("snow"))
    surface("trunk", block16("oak_log"))
    surface("leaves", [[c if c[3] else (30, 70, 20, 255) for c in r] for r in block16("oak_leaves", 0x59AE30)])

    # the empty chest slot's silhouette, in the grays vanilla uses for slot outlines
    art = ["", "", "  ############  ", "  #          #  ", "  #          #  ", "  #          #  ", "  #####  #####  ",
           "  #   #  #   #  ", "  #   ####   #  ", "  #          #  ", "  #          #  ", "  #          #  ", "  #          #  ", "  ############  "]
    png(assets / "textures/gui/sprites/container/slot/chest.png",
        [[(85, 85, 85, 255) if y < len(art) and x < len(art[y]) and art[y][x] == "#" else clear for x in range(16)] for y in range(16)])

    colors = dict(skin=(92, 150, 72), elephant=(132, 132, 142), hazard=(240, 184, 24), gold=(246, 204, 64), leather=(122, 74, 38), steel=(190, 196, 208), iron=(110, 116, 128), wood=(120, 84, 44),
                  white=(240, 240, 244), red=(176, 30, 44), green=(54, 92, 36), black=(26, 26, 30), feather=(236, 238, 250),
                  straw=(226, 192, 104), denim=(60, 92, 150))
    for name, c in colors.items():
        tex = []
        for y in range(64):
            row = []
            for x in range(64):
                f = 1 + (h01(name, x, y) - 0.5) * 0.28
                if name == "gold" and x % 3 == 0: f *= 0.78  # strands
                if name == "hazard" and (x + y) // 2 % 2 == 0: c_ = (30, 30, 32)
                else: c_ = c
                if name == "feather" and (x + y) % 4 == 0: f *= 0.85
                if name == "straw" and (x // 2 + y // 2) % 2 == 0: f *= 0.84  # plaited
                if name == "denim" and (x + y) % 3 == 0: f *= 0.82  # twill
                row.append((*(max(0, min(255, int(v * f))) for v in c_), 255))
            tex.append(row)
        png(assets / f"textures/entity/gear/{name}.png", tex)
