"""Tree-v2 turtle variants, used by gen_turtle_textures.py (run that, not this).

Two styles: "material" types wear a vanilla block texture on the shell (shaded by the turtle's own shading), and "motif"
types get a palette, a background pattern and a small pixel emblem on top of the shell.
"""
import struct, zipfile, zlib

# The top of the shell in the 128x64 sheet (19x20 px); row 0 is the head end.
TOP = (38, 43, 57, 63)


def decode_png(data):
    """Any non-interlaced PNG up to 8 bits per channel -> rows of RGBA tuples."""
    pos, idat, plte, trns = 8, b"", b"", b""
    while pos < len(data):
        n, = struct.unpack(">I", data[pos:pos + 4]); tag = data[pos + 4:pos + 8]; body = data[pos + 8:pos + 8 + n]; pos += 12 + n
        if tag == b"IHDR": w, h, depth, ctype = struct.unpack(">IIBB", body[:10])
        elif tag == b"PLTE": plte = body
        elif tag == b"tRNS": trns = body
        elif tag == b"IDAT": idat += body
    chans = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ctype]
    raw, stride, bpp = zlib.decompress(idat), (w * depth * chans + 7) // 8, max(1, depth * chans // 8)
    rows, prev = [], bytearray(stride)
    for y in range(h):
        f = raw[y * (stride + 1)]; line = bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        for i in range(stride):
            a = line[i - bpp] if i >= bpp else 0; b = prev[i]; c = prev[i - bpp] if i >= bpp else 0
            if f == 1: line[i] = (line[i] + a) & 255
            elif f == 2: line[i] = (line[i] + b) & 255
            elif f == 3: line[i] = (line[i] + ((a + b) >> 1)) & 255
            elif f == 4:
                p = a + b - c; pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                line[i] = (line[i] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        rows.append(line); prev = line

    def sample(row, i):
        return row[i] if depth == 8 else (row[i * depth // 8] >> (8 - depth - i * depth % 8)) & ((1 << depth) - 1)

    out = []
    for row in rows:
        px = []
        for x in range(w):
            v = [sample(row, x * chans + c) for c in range(chans)]
            if ctype == 3:
                k = v[0]; px.append((*plte[k * 3:k * 3 + 3], trns[k] if k < len(trns) else 255))
                continue
            v = [s * 255 // ((1 << depth) - 1) for s in v]
            if ctype == 0: px.append((v[0], v[0], v[0], 255))
            elif ctype == 4: px.append((v[0], v[0], v[0], v[1]))
            elif ctype == 2: px.append((*v, 255))
            else: px.append(tuple(v))
        out.append(px)
    return out


def block(jar, name, tint=None, under=None):
    """The first 16x16 frame of a vanilla block texture, optionally tinted / laid over a flat color."""
    px = [r[:16] for r in decode_png(zipfile.ZipFile(jar).read(f"assets/minecraft/textures/block/{name}.png"))[:16]]
    out = []
    for row in px:
        line = []
        for r, g, b, a in row:
            if tint: r, g, b = (r * (tint >> 16 & 255) // 255, g * (tint >> 8 & 255) // 255, b * (tint & 255) // 255)
            if under is not None and a < 255:
                u = (under >> 16 & 255, under >> 8 & 255, under & 255)
                r, g, b = ((c * a + d * (255 - a)) // 255 for c, d in zip((r, g, b), u))
            line.append((r, g, b))
        out.append(line)
    return out


def average(tex):
    return tuple(sum(p[c] for row in tex for p in row) // 256 for c in range(3))


def shade(rgb, f):
    """f > 1 lightens toward white, f < 1 darkens."""
    if f <= 1: return sum(int(c * f) << s for c, s in zip(rgb, (16, 8, 0)))
    return sum(int(c + (255 - c) * (f - 1)) << s for c, s in zip(rgb, (16, 8, 0)))


# ---- emblems (X = main color, o = accent, . = leave) ---------------------------------------------------------------
E = {
    "neutral": """
......X......
.....XXX.....
XXXXXXXXXXXXX
.X....X....X.
X.X...X...X.X
X.X...X...X.X
XXX...X...XXX
......X......
......X......
....XXXXX....
..XXXXXXXXX..""",
    "hostile": """
XX.........XX
.XXX.....XXX.
...XX...XX...
.XXX.....XXX.
.XXX.....XXX.
.............
....XXXXX....
..XXX...XXX..
.XX.......XX.""",
    "barbarian": """
XXX...o...XXX
XXXX..o..XXXX
XXXXXXoXXXXXX
XXXXXXoXXXXXX
XXXX..o..XXXX
XXX...o...XXX
......o......
......o......
......o......
......o......""",
    "warrior": """
XX.........XX
XX.........XX
.XX.ooooo.XX.
..Xoooooooo..
..ooooooooo..
..o...o...o..
..oo..o..oo..
..ooo.o.ooo..
...oo.o.oo...""",
    "mount": """
..XXX........
.XXXXX....XX.
.XXXXXXXXXXXX
XXXXXXXXXXXXX
XXXXXXXXXXXXX
XX.XXXXXXX.XX
...o.....o...
...o.....o...
...o.....o...
..ooo...ooo..
..o.o...o.o..
..ooo...ooo..""",
    "large": """
XXXXX...XXXXX
XXXX.....XXXX
XXXXX...XXXXX
XX.XXX.XXX.XX
X...XX.XX...X
.............
X...XX.XX...X
XX.XXX.XXX.XX
XXXXX...XXXXX
XXXX.....XXXX
XXXXX...XXXXX""",
    "small": """
XX.........XX
XXX.......XXX
.XXX.X.X.XXX.
..XXXX.XXXX..
...XXX.XXX...
..XXXX.XXXX..
.............
..XXXX.XXXX..
...XXX.XXX...
..XXXX.XXXX..
.XXX.X.X.XXX.
XXX.......XXX
XX.........XX""",
    "pegasus": """
X...........X
XX.........XX
XXX..ooo..XXX
XXXX.ooo.XXXX
.XXXXoooXXXX.
.XXXXoooXXXX.
..XXXoooXXX..
...XXoooXX...
.....ooo.....
....oo.oo....""",
    "mining": """
...XXXXXXX...
.XXXXXXXXXXX.
XXX...o...XXX
XX....o....XX
X.....o.....X
......o......
......o......
......o......
......o......
......o......
......o......""",
    "knight": """
.....XXX.....
...XXXXXXX...
..XXXXXXXXX..
.XXXXXXXXXXX.
.ooooooooooo.
.XXXXXXXXXXX.
.XoXoXoXoXoX.
.XoXoXoXoXoX.
.XoXoXoXoXoX.
.XXXXXXXXXXX.
..XXXXXXXXX..
.XXXXXXXXXXX.""",
    "ranger": """
XXX...o....
..XX..o....
...XX.o....
....XXo....
....XXo...X
oooooooooXX
....XXo...X
....XXo....
...XX.o....
..XX..o....
XXX...o....""",
    "mob": """
X...........X
XX.........XX
.XXXXXXXXXXX.
XXXooooooXXXX
XXoooooooooXX
XXooo...oooXX
XXooo...oooXX
XXoooooooooXX
XXXooooooXXXX
XXXXXXXXXXXXX
.XX.XXXXX.XX.""",
    "monster": """
XX.........XX
.XX.......XX.
.XXX.....XXX.
.............
.ooo.....ooo.
..oo.....oo..
.............
X...........X
XXoXoXoXoXoXX
.XXXXXXXXXXX.
...XXXXXXX...""",
    "undead": """
...X.X.X.....
...X.X.X.X...
...X.X.X.X...
.X.XXXXXXX...
.XXXXXXXXX...
..XXXXXXXX...
...XXXXXX....
....XXXX.....
....XXXX.....
.ooooooooooo.
ooooooooooooo""",
    "wither": """
.XXXXXXXXXXX.
XXXXXXXXXXXXX
XooooXXXooooX
XooooXXXooooX
XXXXXXXXXXXXX
XXXXXoXoXXXXX
XXXXXXXXXXXXX
.XoXoXoXoXoX.
.XoXoXoXoXoX.""",
    "blazing": """
......X......
.....XX......
.....XXX..X..
..X.XXXX.XX..
..XXXXXXXXX..
.XXXXoXXXXXX.
.XXXoooXXXXX.
XXXXooooXXXXX
XXXooooooXXXX
.XXooooooXXX.
..XXXooXXXX..""",
    "creeper": """
XXXX.....XXXX
XXXX.....XXXX
XXXX.....XXXX
XXXX.....XXXX
.....XXX.....
.....XXX.....
...XXXXXXX...
...XXXXXXX...
...XXXXXXX...
...XX...XX...
...XX...XX...""",
    "ender": """
....XXXXX....
..XXXXXXXXX..
.XXXooooXXXX.
.XXoo..ooXXX.
XXXo....oXXXX
XXXo....oXXXX
XXXoo..ooXXXX
.XXXooooXXXX.
.XXXXXXXXXXX.
..XXXXXXXXX..
....XXXXX....""",
    "guardian": """
......o......
.o....o....o.
..o.XXXXX.o..
...XXXXXXX...
..XXX...XXX..
ooXX..o..XXoo
..XXX...XXX..
...XXXXXXX...
..o.XXXXX.o..
.o....o....o.
......o......""",
    "meat": """
.....XXXXX...
...XXXXXXXXX.
..XXXoooXXXXX
..XXoo.ooXXXX
..XXXoooXXXXX
..XXXXXXXXXX.
...XXXXXXXX..
...oXXXXX....
..oo.........
oooo.........
o.oo.........""",
    "resourceful": """
.....XXX.....
.X...XXX...X.
.XXXXXXXXXXX.
..XXX...XXX..
..XX..o..XX..
XXXX.ooo.XXXX
XXXX..o..XXXX
..XX.....XX..
..XXX...XXX..
.XXXXXXXXXXX.
.X...XXX...X.
.....XXX.....""",
    "missile": """
......o......
.....ooo.....
....ooooo....
....XXXXX....
....XXXXX....
....X...X....
....XXXXX....
....XXXXX....
..XXXXXXXXX..
.XXXXXXXXXXX.
.XX.XXXXX.XX.
.....ooo.....
......o......""",
    "employed": """
XXXXX...XXXXX
.XXXXoooXXXX.
..XXX.o.XXX..
...XXooo.X...
....Xooo.....
.....ooo.....
....ooooo....
....ooooo....
....ooooo....
.....ooo.....
......o......""",
    "ancient": """
XXXXXXXXXXXXX
.XXXXXXXXXXX.
XX..XXXXX..XX
X.X.......X.X
.XX.X.X.X.XX.
....X.X.X....
....X.X.X....
....X.X.X....
....X.X.X....
....X.X.X....
..XXXXXXXXX..
XXXXXXXXXXXXX""",
    "chaos": """
......X......
.....XXX.....
.XXX..X..XXX.
.XXX..X..XXX.
.XXXX.X.XXXX.
.X..XXXXX..X.
XXXXXXXXXXXXX
.X..XXXXX..X.
.XXXX.X.XXXX.
.XXX..X..XXX.
.XXX..X..XXX.
.....XXX.....
......X......""",
    "order": """
....XXXXXX...
..XXXXXXXXXX.
.XXX......XXX
XXX..oooo..XX
XX..oooooo...
XX..oo..oo..X
XX......oo..X
.....oooooo.X
XX...oooo..XX
XXX.......XXX
.XXXXXXXXXX..
...XXXXXX....""",
    "world": """
....XXXXX....
..XXoooXXXX..
.XXoooooXXXX.
.XXXooXXXooX.
XXXXoXXXooooX
XXXXXXXXooooX
XooXXXXXXooXX
XooooXXXXXXXX
.XoooXXXXXXX.
.XXooXXXoXXX.
..XXXXXooXX..
....XXXXX....""",
}


def top_texel(x, y):
    """
    For a texel on the shell box's walls (vanilla box UV at (7, 37), 19 x 20 x 6), the texel of the shell top (TOP) on the
    same edge, so patterns can continue down the sides; the top itself maps to itself. None for anything else.
    ModelPart's box layout: texture column TOP[0] is the +x edge of the top, TOP[2]-1 the -x edge; the 6-texel strip
    above (y 37..42) is the head end (x 13..31) and the tail end (x 32..50).
    """
    x0, y0, x1, y1 = TOP
    if 7 <= x < 13 and y0 <= y < y1: return x1 - 1, y              # -x wall
    if 32 <= x < x0 and y0 <= y < y1: return x0, y                 # +x wall
    if 13 <= x < 32 and 37 <= y < y0: return x1 - 1 - (x - 13), y0       # head end
    if 32 <= x < 51 and 37 <= y < y0: return x1 - 1 - (x - 32), y1 - 1   # tail end
    if x0 <= x < x1 and y0 <= y < y1: return x, y
    return None


def ramp_tools(g):
    """The helpers that live in gen_turtle_textures, passed in to avoid a circular import."""
    pal, put, shell, speckle, clumps, hexc, h01, inside = (g[k] for k in ("pal", "put", "shell", "speckle", "clumps", "hexc", "h01", "inside"))
    root = g["minecraft_jar"]()

    def stamp(name, main, accent):
        rows = E[name].strip("\n").split("\n")
        w, h = max(map(len, rows)), len(rows)
        x0, y0 = TOP[0] + (TOP[2] - TOP[0] - w) // 2, TOP[1] + (TOP[3] - TOP[1] - h) // 2

        def f(out, cls, p):
            for dy, row in enumerate(rows):
                for dx, ch in enumerate(row):
                    if ch != ".": put(out, x0 + dx, y0 + dy, main if ch == "X" else accent)
        return f

    def footprint(saddle=False, chest=False):
        """
        Marks on a bare back showing what can be put there, placed where TurtleGearFeature draws the real thing. One texel
        of the shell top is one model unit: x runs -9.5..9.5 across, z -7 (front)..13 (back).
        """
        def darken(out, x, y, k):
            r, g, b, a = out[y][x]
            out[y][x] = (int(r * k), int(g * k), int(b * k), a)

        def on_saddle(x, z):
            # pig_saddle.png's top face (10 x 16, rounded ends) on the saddle box: 1.98 wide per texel, from z -5
            tx, ty = int(x // 1.98 + 5), int((z + 5) // 1)
            if not (0 <= tx <= 9 and 3 <= ty <= 13): return False
            inset = {3: 2, 13: 2, 4: 1, 12: 1}.get(ty, 0)
            return inset <= tx <= 9 - inset

        def on_chest(x, z): return abs(x) <= 3.6 and 9 <= z <= 13       # the trunk is about 7 across, at the back end

        def f(out, cls, p):
            for v in range(TOP[1], TOP[3]):
                for u in range(TOP[0], TOP[2]):
                    x, z = u - TOP[0] - 9.0, v - TOP[1] - 6.5            # this texel's center in model units
                    for wanted, inside_of in ((saddle, on_saddle), (chest, on_chest)):
                        if not (wanted and inside_of(x, z)): continue
                        edge = not all(inside_of(x + dx, z + dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                        darken(out, u, v, 0.5 if edge else 0.72)
                        break
        return f

    def shadow(name, strength):
        """The emblem's outline as a darkening of whatever is already there."""
        rows = E[name].strip("\n").split("\n")
        w, h = max(map(len, rows)), len(rows)
        x0, y0 = TOP[0] + (TOP[2] - TOP[0] - w) // 2, TOP[1] + (TOP[3] - TOP[1] - h) // 2

        def f(out, cls, p):
            for dy, row in enumerate(rows):
                for dx, ch in enumerate(row):
                    if ch == ".": continue
                    x, y = x0 + dx, y0 + dy
                    r, g, b, a = out[y][x]
                    out[y][x] = (int(r * strength), int(g * strength), int(b * strength), a)
        return f

    def both(*fs):
        def f(out, cls, p):
            for each in fs: each(out, cls, p)
        return f

    def material(tex, head=True):
        def f(out, cls, p):
            for x, y, i in shell(cls):
                if not head and inside(x, y, HEAD): continue
                put(out, x, y, shade(tex[y % 16][x % 16], 1.12 - 0.06 * i))
        return f

    def wings(color, dark):
        """Feathered stripes along both long edges of the shell top."""
        def f(out, cls, p):
            for y in range(TOP[1] + 2, TOP[3] - 1):
                reach = 2 + (y - TOP[1]) % 4
                for k in range(reach):
                    for x in (TOP[0] + k, TOP[2] - 1 - k):
                        put(out, x, y, dark if k == reach - 1 else color)
        return f

    def rainbow(out, cls, p):
        bands = [0xE8283C, 0xFF8C1A, 0xFFD928, 0x3CC84A, 0x28B4E8, 0x3C50D8, 0x9C3CD0]
        for x, y, i in shell(cls):
            # the shell's side walls take the band of the top texel they hang from, so stripes run over the edge
            top = top_texel(x, y)
            tx, ty = top if top else (x, y)
            put(out, x, y, shade(hexc(bands[(tx + ty) // 3 % 7]), 1.1 - 0.04 * i))

    def mix(base, bits, seed, p=0.16):
        """Stone-like base with flecks taken from several ore textures."""
        flecks = [(block(root, n), average(block(root, "stone"))) for n in bits]

        def f(out, cls, pl):
            material(base)(out, cls, pl)
            for x, y, i in shell(cls):
                tex, stone = flecks[int(h01(seed, x // 4, y // 4) * len(flecks))]
                c = tex[y % 16][x % 16]
                if max(c) - min(c) > 30: put(out, x, y, shade(c, 1.1 - 0.05 * i))
        return f

    def from_tex(tex, belly=None):
        a, b = average(tex), average(belly or tex)
        return pal(shade(a, 1.2), shade(a, 0.45), shade(b, 1.45), shade(b, 0.8))

    palettes, details = {}, {}

    def mat(name, blockname, eye=0xFFFFFF, extra=None, **kw):
        tex = block(root, blockname, **kw)
        palettes[name] = {**from_tex(tex), "eye": eye}
        details[name] = both(material(tex), extra) if extra else material(tex)

    def motif(name, p, background, *layers):
        palettes[name] = p
        details[name] = both(*([background] if background else []), *layers)

    # --- color turtles
    for name, light, dark, bl, bd, hi, lo in (
            ("purple", 0xD070FF, 0x3C0C6A, 0xE8C8FF, 0x8C68A8, 0xE8A8FF, 0x4A107C),
            ("dark_green", 0x1E9A34, 0x043C10, 0xA8D0A0, 0x547C50, 0x38C050, 0x02300C),
            ("orange", 0xFFA844, 0x8A3C04, 0xFFE0B8, 0xBC8C5C, 0xFFD090, 0x9C4804),
            ("black", 0x4A4A52, 0x08080A, 0x8C8C94, 0x40404A, 0x70707C, 0x000000),
            ("white", 0xFFFFFF, 0xB4B4BE, 0xFFFFFF, 0xCCCCD4, 0xFFFFFF, 0xC8C8D4)):
        motif(name, pal(light, dark, bl, bd, 0xFFFFFF), speckle(name, hi, lo, 0.07, 0.05))
    motif("rainbow", pal(0xFF9CC8, 0x5C2C8A, 0xFFF4C8, 0xC8A0C8), rainbow)

    # --- material turtles
    mat("wooden", "oak_log", extra=stamp_ring(put))
    palettes["ore"] = from_tex(block(root, "stone"))
    details["ore"] = mix(block(root, "stone"), ["iron_ore", "gold_ore", "copper_ore", "diamond_ore", "redstone_ore"], "ore")
    mat("lapis", "lapis_ore")
    mat("redstone", "redstone_ore", eye=0xFF5040)
    mat("copper", "raw_copper_block")
    mat("coal", "coal_ore")
    mat("gold", "raw_gold_block")
    mat("iron", "iron_ore")
    mat("emerald", "emerald_ore", eye=0x40FF90)
    mat("diamond", "diamond_ore", eye=0xA0FFF8)
    mat("lava", "lava_still", eye=0xFFF080)
    mat("obsidian", "obsidian", eye=0xB070FF)

    def portal(out, cls, p):
        tex = block(root, "nether_portal")
        for y in range(TOP[1] + 3, TOP[3] - 3):
            for x in range(TOP[0] + 4, TOP[2] - 4): put(out, x, y, shade(tex[y % 16][x % 16], 1.15))
    mat("nether", "obsidian", eye=0xE080FF, extra=portal)
    mat("nether_wood", "warped_stem", eye=0x60FFE0)
    mat("soul_sand", "soul_sand")
    mat("netherrack", "netherrack")
    mat("ancient_debris", "ancient_debris_top")
    mat("quartz", "nether_quartz_ore", eye=0xFFE8E0)
    def waves(out, cls, p):
        for x, y, _ in shell(cls):
            if (y + (0, 0, 1, 2, 2, 1)[x % 6]) % 5 == 0: put(out, x, y, 0xB8E4FF)
    mat("water", "water_still", tint=0x3F76E4, under=0x1C3C8C, extra=waves)
    mat("ice", "blue_ice", extra=speckle("ice", 0xFFFFFF, 0xA8D0FF, 0.08, 0.05))
    mat("fire", "fire_0", under=0x7C1C04, eye=0xFFE860)
    mat("crying", "crying_obsidian", eye=0xD8F8FF, extra=speckle("cry", 0xD8F8FF, 0x8CD8F0, 0.05, 0.03))
    mat("end_stone", "end_stone")
    mat("chorus", "chorus_flower", eye=0xF0C0FF, extra=speckle("chorus", 0xE8D0F0, 0xA878B0, 0.07, 0.07))

    # --- motif turtles
    flat = lambda n, hi, lo: speckle(n, hi, lo, 0.05, 0.05)
    motif("neutral", pal(0xDCD8CC, 0x6C685C, 0xF0ECE0, 0xA8A498), flat("neu", 0xECE8DC, 0x908C80), stamp("neutral", 0x24221C, 0x24221C))
    motif("hostile", pal(0xB8B0B0, 0x483C3C, 0xD8CCCC, 0x887878, 0xFF3020), flat("hos", 0xC8C0C0, 0x706060), stamp("hostile", 0x200808, 0x200808))
    motif("barbarian", pal(0xC07C3C, 0x4C2408, 0xE0BC8C, 0x8C6440), clumps("barb", [0x8C5424, 0xA86C30], 4, 0.35), stamp("barbarian", 0xD0D4DC, 0x3C2008))
    motif("warrior", pal(0x8C92A0, 0x20242C, 0xB8A898, 0x6C5C50, 0xFF8030), clumps("war", [0x5C6270, 0x747A88], 5, 0.4), stamp("warrior", 0xE8D8B0, 0xD8DCE4))
    mount = pal(0x74A458, 0x24481C, 0xD8CCA0, 0x8C8058)
    motif("mount", mount, None, footprint(saddle=True, chest=True))  # where a saddle and a chest go
    motif("mount_saddled", mount, None, stamp("mount", 0x7C3C14, 0xE8C050))
    motif("large", pal(0x84C878, 0x1C5428, 0xDCE8B8, 0x8C9C68), flat("lg", 0xA8E098, 0x2C6C34), stamp("large", 0x0C2C10, 0x0C2C10))
    motif("small", pal(0xC8F0B8, 0x5C9458, 0xF4FCDC, 0xB4C490), flat("sm", 0xE0FCD0, 0x7CB070), stamp("small", 0x24542C, 0x24542C))
    motif("pegasus", pal(0xF4F0FF, 0x8478B0, 0xFFF8E8, 0xC8BCA8, 0x90C8FF), flat("peg", 0xFFFFFF, 0xC8C0E8), stamp("pegasus", 0xFFFFFF, 0x7060A0))
    motif("mining", pal(0x948C80, 0x383028, 0xD0B888, 0x846C44), clumps("mine", [0x78706A, 0x5C544C], 3, 0.4), stamp("mining", 0xC8CCD4, 0x8C5C24))
    motif("knight", pal(0xC8D0E0, 0x3C4458, 0xC0B0A0, 0x74645C, 0x80C0FF), flat("kn", 0xE0E8F8, 0x6C7488), stamp("knight", 0xE8ECF4, 0x20242C))
    motif("ranger", pal(0x5C8C38, 0x14300C, 0xC8A870, 0x7C5C38), clumps("rng", [0x3C6420, 0x6C9844, 0x4C3C1C], 4, 0.4), stamp("ranger", 0xD0A060, 0xF4F0E0))
    motif("winged_knight", pal(0xE4EAF8, 0x5C6890, 0xE8DCC8, 0x988C80, 0x80C0FF), None, wings(0xFFFFFF, 0x98A4C8), stamp("knight", 0xB8C0D4, 0x20242C))
    motif("winged_ranger", pal(0xA8CC84, 0x345424, 0xE0CC98, 0x907850), None, wings(0xF4FCE8, 0x84A868), stamp("ranger", 0x6C4018, 0x2C3C14))
    motif("mob", pal(0x6C6270, 0x18141C, 0x9C8CA0, 0x4C4050), clumps("mob", [0x4C4450, 0x5C5262], 3, 0.45), stamp("mob", 0x141018, 0xF0F0F0))
    motif("monster", pal(0x9C3C8C, 0x240828, 0xD090C0, 0x70406C, 0xFFE020), flat("mon", 0xB050A0, 0x3C1040), stamp("monster", 0x100410, 0xFFE020))
    motif("fur", pal(0xC89460, 0x4C2C10, 0xE8CCA0, 0x9C7850), fur_strokes(put, shell, h01))
    motif("meat", pal(0xE88890, 0x74202C, 0xFFD0C8, 0xB87870), clumps("meat", [0xF8C0C0, 0xC04C58], 4, 0.35), stamp("meat", 0xB02C3C, 0xFFF4E8))
    motif("undead", pal(0x6C9C5C, 0x1C3418, 0xA8A878, 0x585C3C, 0xFF3020), clumps("und", [0x4C6C3C, 0x7C8C54, 0x54442C], 3, 0.5), stamp("undead", 0xC8D8A8, 0x3C2818))
    motif("guardian", pal(0x74B4A4, 0x1C4C48, 0xE89850, 0x8C4C20, 0xFF4030), material(block(root, "prismarine_bricks")), stamp("guardian", 0xE8E0C8, 0xE87828))
    motif("wither", pal(0x48484C, 0x08080A, 0x5C5C60, 0x242428, 0xE8E8E8), flat("wi", 0x58585C, 0x141416), stamp("wither", 0x6C6C70, 0x040404))
    motif("blazing", pal(0xFFD030, 0xA83C00, 0xFFF098, 0xE09830, 0xFFFFFF), clumps("blz", [0xFFB018, 0xFF7C08, 0xFFE860], 4, 0.55), stamp("blazing", 0xD83C00, 0xFFF4A0))
    motif("ender", pal(0x1C7868, 0x04201C, 0x58A890, 0x185048, 0xE080FF), flat("end", 0x2CA088, 0x08342C), stamp("ender", 0x0C4038, 0x6CF0D0))
    motif("creeper", pal(0x58D050, 0x146018, 0xA8E098, 0x4C8C48, 0x101010), clumps("crp", [0x2CA028, 0x88E478, 0x40B838, 0xC8F0C0], 2, 0.6), stamp("creeper", 0x0C100C, 0x0C100C))
    motif("resourceful", pal(0xD8AC50, 0x5C3C0C, 0xE0D0A0, 0x8C7848), flat("res", 0xF0C868, 0x7C5818), stamp("resourceful", 0x4C3008, 0xFFF0B0))
    motif("missile", pal(0xD05040, 0x4C0C08, 0xC8C8C8, 0x707070, 0xFFE040), flat("mis", 0xE06858, 0x6C1410), stamp("missile", 0xE8E8E8, 0xFFB020))
    motif("employed", pal(0x688CAC, 0x1C3044, 0xE8E8E8, 0x98A0A8), None, stamp("employed", 0xF4F4F4, 0xB01C2C))
    motif("ancient", pal(0xD8C89C, 0x5C4C2C, 0xE8DCB8, 0x988864, 0x70F0C0), clumps("anc", [0xC0B084, 0x9C8C64, 0x7C8C5C], 4, 0.35), stamp("ancient", 0xFFF4D4, 0xFFF4D4))
    motif("chaos", pal(0xA830CC, 0x14002C, 0xE060A0, 0x5C1850, 0xFF40FF), clumps("cha", [0xE02880, 0x3010A0, 0x08000C, 0xFF7C20], 3, 0.7), stamp("chaos", 0xFFFFFF, 0xFFFFFF))
    motif("order", pal(0x80E0F0, 0x186078, 0xF8F8F8, 0xB0C8D0), None, stamp("order", 0x0C3448, 0xFFFFFF))
    motif("world", pal(0x5C8C54, 0x14301C, 0xC8B890, 0x786848, 0xFFE880), clumps("wld", [0x8C8070, 0x6C6258, 0x4C7C3C], 5, 0.4), stamp("world", 0x2C68C8, 0x58C050))
    details["_saddle_shadow"] = footprint(saddle=True, chest=True)
    details["_chest_shadow"] = footprint(chest=True)
    return palettes, details


def stamp_ring(put):
    """Growth rings on the shell top of the wooden turtle."""
    def f(out, cls, p):
        cx, cy = (TOP[0] + TOP[2] - 1) / 2, (TOP[1] + TOP[3] - 1) / 2
        for y in range(TOP[1] + 2, TOP[3] - 2):
            for x in range(TOP[0] + 2, TOP[2] - 2):
                d = int(((x - cx) ** 2 + (y - cy) ** 2) ** 0.5)
                if d <= 7: put(out, x, y, 0x6C4C24 if d % 3 == 1 else 0xC8A064)
    return f


def fur_strokes(put, shell, h01):
    def f(out, cls, p):
        for x, y, _ in shell(cls):
            start = int(h01("fur", x, y // 3) * 6)
            if start == 0: put(out, x, y, 0x5C3814)
            elif start == 1: put(out, x, y, 0xE0B078)
    return f
