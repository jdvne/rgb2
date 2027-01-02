#!/usr/bin/env python3
"""Generate the models and block states of the Paratech blocks you can see into (stdlib only).

    python3 tools/gen_paratech_textures.py && python3 tools/gen_paratech_models.py

A model is a list of boxes in pixels. Nothing here needs a block entity renderer: what moves is an animated texture, and {@code extrude}
gives such a texture a thickness, so a turning wheel is a solid one. What glows is drawn at its own light level (light_emission) and
without the shading of its side. No ambient occlusion: these blocks count as full cubes, so it would darken their own insides.
"""
import json
import gen_paratech_textures as art

OUT = art.TEX.parent
SIDES = ("north", "south", "west", "east", "up", "down")
AXIS = {"west": (0, 0), "east": (0, 16), "down": (1, 0), "up": (1, 16), "north": (2, 0), "south": (2, 16)}
FRAMES = art.WHEEL_FRAMES


def auto(side, a, b):
    """The part of the texture that lies where the face does, as Minecraft works it out."""
    (x1, y1, z1), (x2, y2, z2) = a, b
    return {"north": [16 - x2, 16 - y2, 16 - x1, 16 - y1], "south": [x1, 16 - y2, x2, 16 - y1], "west": [z1, 16 - y2, z2, 16 - y1], "east": [16 - z2, 16 - y2, 16 - z1, 16 - y1],
        "up": [x1, z1, x2, z2], "down": [x1, 16 - z2, x2, 16 - z1]}[side]


def box(a, b, tex, sides=SIDES, glow=0, lift=0, middle=False, **special):
    """A box from a to b. {@code lift}: take the sides' texture from that many pixels lower; {@code middle}: from its middle, wherever the box is.
    {@code special}: another texture for some sides."""
    faces = {}
    for side in sides:
        axis, edge = AXIS[side]
        uv = auto(side, a, b)
        if lift and side not in ("up", "down"): uv[1] += lift; uv[3] += lift
        if middle: w, h = uv[2] - uv[0], uv[3] - uv[1]; uv = [8 - w / 2, 8 - h / 2, 8 + w / 2, 8 + h / 2]
        faces[side] = {"uv": uv, "texture": "#" + special.get(side, tex)}
        if (b if edge else a)[axis] == edge: faces[side]["cullface"] = side
    return lit({"from": list(a), "to": list(b), "faces": faces}, glow)


def lit(element, glow): return element | ({"shade": False, "light_emission": glow} if glow else {})


def plane(axis, at, a, b, tex, glow=0, lift=0):
    """A sheet seen from both sides, square to x, y or z; a and b are its corners in the other two."""
    i = "xyz".index(axis)
    lo, hi = list(a), list(b)
    lo.insert(i, at); hi.insert(i, at)
    out = box(lo, hi, tex, [s for s in SIDES if AXIS[s][0] == i], glow, lift)
    back = {"x": "east", "y": "down", "z": "south"}[axis]                          # the same picture, not its mirror image, seen from behind
    uv = out["faces"][back]["uv"]
    front = out["faces"][{"x": "west", "y": "up", "z": "north"}[axis]]["uv"]
    out["faces"][back]["uv"] = [front[2], front[1], front[0], front[3]] if axis != "y" else [uv[0], uv[3], uv[2], uv[1]]
    return out


def picture(name):
    """Which pixels of a texture are there in any frame: (column, row) -> the frames it is there in."""
    f, n = (art.ANIMATED[name], FRAMES) if name in art.ANIMATED else (art.BLOCKS[name], 1)
    return {(x, y): there for x in range(16) for y in range(16) if (there := {k for k in range(n) if f(x, y + 16 * k)[3]})}


# How a picture's columns and rows lie in the world: the corners of a box around some of them, and which sides are front, back, left, right, top and bottom.
WAYS = {
    "z": (lambda c1, c2, r1, r2, d1, d2: ([16 - c2, 16 - r2, d1], [16 - c1, 16 - r1, d2]), ("north", "south", "east", "west", "up", "down")),
    "x": (lambda c1, c2, r1, r2, d1, d2: ([d1, 16 - r2, c1], [d2, 16 - r1, c2]), ("west", "east", "north", "south", "up", "down")),
    "y": (lambda c1, c2, r1, r2, d1, d2: ([c1, d1, r1], [c2, d2, r2]), ("up", "down", "west", "east", "north", "south")),
}


def extrude(name, tex, d1, d2, glow=0, axis="z", shift=0):
    """A cutout texture made solid from d1 to d2 along an axis, moving parts and all: its front and back, and between them the edges of
    every row and column of pixels, each showing its own row or column, so an edge is there just when its pixel is."""
    seen = picture(name)
    edge = lambda x, y, dx, dy: bool(seen[x, y] - seen.get((x + dx, y + dy), set()))
    xs, ys = [x for x, _ in seen], [y for _, y in seen]
    x1, x2, y1, y2 = min(xs), max(xs) + 1, min(ys), max(ys) + 1
    place, (front, back, left, right, top, bottom) = WAYS[axis]
    def part(c1, c2, r1, r2, faces):
        a, b = place(c1, c2, r1, r2, d1, d2)
        a[0] += shift; b[0] += shift
        return ({"from": a, "to": b, "faces": {s: {"uv": uv, "texture": "#" + tex} | ({"rotation": turn} if turn else {}) for s, uv, turn in faces}} | ({"light_emission": glow} if glow else {}))
    # which way round each picture goes on each side, so that all agree
    upright, flat = lambda c1, c2, r1, r2: [c1, r1, c2, r2], lambda c1, c2, r1, r2: [c2, r1, c1, r2]
    backs = (lambda c1, c2, r1, r2: [c1, r2, c2, r1]) if axis == "y" else flat
    tops = {"z": (flat, flat, 0), "x": (upright, flat, 90), "y": (flat, upright, 0)}[axis]
    lefts = (lambda c1, c2, r1, r2: [c1, r2, c2, r1], upright, 90) if axis == "y" else (upright, upright, 0)
    out = [part(x1, x2, y1, y2, [(front, upright(x1, x2, y1, y2), 0), (back, backs(x1, x2, y1, y2), 0)])]
    for r in range(y1, y2):
        for side, dy, uv in ((top, -1, tops[0]), (bottom, 1, tops[1])):
            on = [x for x, y in seen if y == r and edge(x, y, 0, dy)]
            if on: cells = min(on), max(on) + 1, r, r + 1; out.append(part(*cells, [(side, uv(*cells), tops[2])]))
    for c in range(x1, x2):
        for side, dx, uv in ((left, -1, lefts[0]), (right, 1, lefts[1])):
            on = [y for x, y in seen if x == c and edge(x, y, dx, 0)]
            if on: cells = c, c + 1, min(on), max(on) + 1; out.append(part(*cells, [(side, uv(*cells), lefts[2])]))
    return out


def corners(f):
    """f(x, z) mirrored to the four corners: called with functions that place a span of a corner's x and z."""
    out = []
    for fx in (False, True):
        for fz in (False, True):
            def at(x1, y1, z1, x2, y2, z2, fx=fx, fz=fz):
                X, Z = ((16 - x2, 16 - x1) if fx else (x1, x2)), ((16 - z2, 16 - z1) if fz else (z1, z2))
                return (X[0], y1, Z[0]), (X[1], y2, Z[1])
            out += f(at)
    return out


# ---- the frame most of them share -----------------------------------------------------------------------------------

ENDS = {0: ("west", "east"), 1: ("down", "up"), 2: ("north", "south")}


def frame(tex="frame", floor=True):
    """Twelve bars two pixels thick between blocks of three in the corners, open on every side; most have a floor."""
    out = []
    for axis in range(3):
        for i in (0, 14):
            for j in (0, 14):
                a, b = [i, j], [i + 2, j + 2]
                a.insert(axis, 3); b.insert(axis, 13)
                out.append(box(a, b, tex, [s for s in SIDES if s not in ENDS[axis]]))
    out += [box((x, y, z), (x + 3, y + 3, z + 3), tex) for x in (0, 13) for y in (0, 13) for z in (0, 13)]
    return out + ([box((2, .5, 2), (14, 1, 14), tex, ("up", "down"))] if floor else [])


def stone(tex, foot, *steps, glow=15):
    """A cut stone standing on its point: square steps from y = foot, each (how far in from the middle, how high)."""
    out, y = [], foot
    for half, high in steps:
        out.append(box((8 - half, y, 8 - half), (8 + half, y + high, 8 + half), tex, glow=glow))
        y += high
    return out


def ring(tex, half, wide, y1, y2, glow=0, **special):
    """A square hoop round the middle, its outside {@code half} from it."""
    a, b, i, o = 8 - half, 8 + half, 8 - half + wide, 8 + half - wide
    sides = ("west", "east", "up", "down")
    return [box((a, y1, a), (b, y2, i), tex, glow=glow, **special), box((a, y1, o), (b, y2, b), tex, glow=glow, **special), box((a, y1, i), (i, y2, o), tex, sides, glow, **special), box((o, y1, i), (b, y2, o), tex, sides, glow, **special)]


# ---- the blocks: textures, then boxes -------------------------------------------------------------------------------

MODELS = {}


def model(name, particle, boxes, **textures):
    textures = {"particle": particle} | textures
    MODELS[name] = {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": {k: v if ":" in v else f"paratech:block/{v}" for k, v in textures.items()}, "elements": boxes}


# A tall blurite crystal hanging in two hoops of coil.
model("item_bridge", "item_bridge_frame", frame() + stone("crystal", 2, (1, 2), (2, 2), (3, 4), (2, 2), (1, 2))
    + ring("hoop", 5, 1, 4, 6, 12, up="top", down="top") + ring("hoop", 5, 1, 10, 12, 12, up="top", down="top") + corners(lambda at: [box(*at(2, y, 2, 4, y + 1, 4), "steel") for y in (4, 11)]),
    frame="item_bridge_frame", crystal="blurite_crystal", hoop="electronum_hoop", top="electronum_hoop_top", steel="steel")

# A small one held between two coils by nothing but the lightning.
model("power_bridge", "power_bridge_frame", frame() + stone("crystal", 5, (1, 1), (2, 4), (1, 1))
    + [box((4, 1, 4), (12, 2, 12), "steel"), box((5, 2, 5), (11, 4, 11), "coil", glow=12, up="top"), box((5, 12, 5), (11, 14, 11), "coil", glow=12, up="top", down="top"),
       box((2, 14.2, 7), (7, 15, 9), "steel"), box((9, 14.2, 7), (14, 15, 9), "steel"), box((7, 14.2, 2), (9, 15, 14), "steel"), plane("z", 8, (2, 4), (14, 12), "arcs", 15), plane("x", 8, (4, 2), (12, 14), "arcs", 15)],
    frame="power_bridge_frame", crystal="blurite_crystal", coil="electronum_winding", top="electronum_hoop_top", steel="steel", arcs="power_bridge_arcs")

def stream(a, b, runs=False):
    """Vanilla's flowing water, in the color of the biome (tint 1: client/ParatechClient, and the item model; 0 would color the bits that fly off, too). Its picture runs down its v axis and is
    two blocks wide. It falls down the sides; one that {@code runs} goes east along the top and the two sides beside it."""
    out = box(a, b, "water", ("north", "south", "west", "east", "up"))
    for side, face in out["faces"].items():
        turn = {"up": 270, "south": 270, "north": 90}.get(side, 0) if runs else 0
        u1, v1, u2, v2 = face["uv"]
        if turn: u1, v1, u2, v2 = v1, a[0], v2, b[0]                               # v goes with x, whichever way the side is seen
        face |= {"uv": [n / 2 for n in (u1, v1, u2, v2)], "tintindex": 1} | ({"rotation": turn} if turn else {})
    return out


# The first one's wheel turns clockwise, seen from its front (north): its west side goes down and its bottom goes east. So the water falls on the
# paddles in the west, and runs off to the east under the wheel. The front turns with the block, and all of it with that.
# On one stand, at the back, so nothing is in the way of the wheel.
AXLE = [box((7, 7, 4), (9, 9, 14), "steel"), box((7, 1, 13), (9, 7, 14), "steel")]
model("perpetual_motion_generator_1", "perpetual_motion_generator_1_frame", frame() + AXLE + [stream((2, 1, 2), (14, 4, 14), runs=True), stream((2, 4, 5), (4, 14, 11))] + extrude("perpetual_motion_generator_1_wheel", "wheel", 6, 10),
    frame="perpetual_motion_generator_1_frame", steel="steel", water="minecraft:block/water_flow", wheel="perpetual_motion_generator_1_wheel")
model("perpetual_motion_generator_2", "perpetual_motion_generator_2_frame", frame() + AXLE + extrude("perpetual_motion_generator_2_wheel", "wheel", 7, 9) + extrude("perpetual_motion_generator_2_weights", "weights", 5, 11, 9),
    frame="perpetual_motion_generator_2_frame", steel="steel", wheel="perpetual_motion_generator_2_wheel", weights="perpetual_motion_generator_2_weights")
model("perpetual_motion_generator_3", "perpetual_motion_generator_3_frame", frame() + [box((10, 10, 4), (12, 12, 14), "steel"), box((5, 5, 4), (7, 7, 14), "steel")]
    + extrude("perpetual_motion_generator_3_gear", "gear", 6, 9) + extrude("perpetual_motion_generator_3_gear_2", "gear2", 6, 9) + [plane("z", z, (2, 2), (14, 14), "sparks", 15) for z in (5, 10)],
    frame="perpetual_motion_generator_3_frame", steel="steel", gear="perpetual_motion_generator_3_gear", gear2="perpetual_motion_generator_3_gear_2", sparks="perpetual_motion_generator_3_sparks")
model("perpetual_motion_generator_4", "perpetual_motion_generator_4_frame", frame() + [box((6, 6, 6), (10, 10, 10), "core", glow=15)]
    + [e for i, axis in enumerate("zxy", 1) for e in extrude(f"perpetual_motion_generator_4_orbit_{i}", f"orbit{i}", 7.5, 8.5, 13, axis)],
    frame="perpetual_motion_generator_4_frame", core="perpetual_motion_generator_4_core", **{f"orbit{i}": f"perpetual_motion_generator_4_orbit_{i}" for i in (1, 2, 3)})
model("perpetual_motion_generator_5", "perpetual_motion_generator_5_frame", frame() + [box((2, 13, 7), (14, 15, 9), "steel")] + extrude("perpetual_motion_generator_5_balls", "balls", 6.5, 9.5, shift=-.5)
    + extrude("perpetual_motion_generator_5_strings", "strings", 7.5, 8.5, shift=-.5) + extrude("perpetual_motion_generator_5_clicks", "clicks", 7, 9, 15, shift=-.5),
    frame="perpetual_motion_generator_5_frame", steel="steel", balls="perpetual_motion_generator_5_balls", strings="perpetual_motion_generator_5_strings", clicks="perpetual_motion_generator_5_clicks")
model("perpetual_motion_generator_6", "perpetual_motion_generator_6_frame", frame(floor=False) + [box((2, .5, 2), (14, 2, 14), "board", ("up", "down"), 9), box((5, 5, 5), (11, 11, 11), "chip", glow=13)] + ring("hoop", 5, 1, 7, 9, 12, up="top", down="top")
    + corners(lambda at: [box(*at(5, 2, 5, 6, 5, 6), "pin")]),
    frame="perpetual_motion_generator_6_frame", board="perpetual_motion_generator_6_board", chip="perpetual_motion_generator_6_chip", hoop="electronum_hoop", top="electronum_hoop_top", pin="minecraft:block/gold_block")

# Two plates of dynamite, and an explosion between them: a spark, fire that grows out of it, and a ring going outward.
model("perpetual_motion_generator_7", "perpetual_motion_generator_7_frame", frame() + [box((4, 1, 4), (12, 2, 12), "steel"), box((5, 2, 5), (11, 4, 11), "charge"), box((4.1, 14.05, 4.1), (11.9, 14.95, 11.9), "steel", up="charge"), box((5, 12, 5), (11, 14, 11), "charge"),
    box((6, 6, 6), (10, 10, 10), "spark", glow=15), box((5, 5, 5), (11, 11, 11), "blast", glow=15), box((4, 4.1, 4), (12, 11.9, 12), "burst", glow=15), plane("y", 8, (2, 2), (14, 14), "shock", 15)],
    frame="perpetual_motion_generator_7_frame", steel="steel", charge="perpetual_motion_generator_7_charge", spark="perpetual_motion_generator_7_spark", blast="perpetual_motion_generator_7_blast", burst="perpetual_motion_generator_7_burst", shock="perpetual_motion_generator_7_shock")
# Something white hot over lava, between four heating elements.
model("perpetual_motion_generator_8", "perpetual_motion_generator_8_frame", frame(floor=False) + [box((2, .5, 2), (14, 2.2, 14), "slag", ("up", "down"), 15), box((6, 5, 6), (10, 11, 10), "core", glow=15), box((5, 6, 6), (11, 10, 10), "core", glow=15),
    box((6, 6, 5), (10, 10, 11), "core", glow=15), plane("z", 8, (2, 2.2), (14, 14), "haze", 15), plane("x", 8, (2.2, 2), (14, 14), "haze", 15)] + corners(lambda at: [box(*at(3, 2, 3, 5, 14, 5), "element", glow=14)]),
    frame="perpetual_motion_generator_8_frame", slag="perpetual_motion_generator_8_slag", core="perpetual_motion_generator_8_core", haze="perpetual_motion_generator_8_haze", element="perpetual_motion_generator_8_element")

model("electronum_battery_bank", "electronum_battery_bank_frame", frame() + corners(lambda at: [box(*at(2, 1, 2, 7, 15, 7), "cell", ("north", "south", "west", "east"), 11), box(*at(2, 14, 2, 7, 15, 7), "steel", ("up",)), box(*at(3.2, 15, 3.2, 4.2, 15.7, 4.2), "pole")]),
    frame="electronum_battery_bank_frame", cell="electronum_battery_bank_cell", steel="steel", pole="electronum_block")
# The same with slimmer cells, in the corners of a great coil.
model("electronum_battery_bank_2", "electronum_battery_bank_2_frame", frame() + [box((6, 1, 6), (10, 15, 10), "coil", ("north", "south", "west", "east"), 12), box((6, 14, 6), (10, 15, 10), "top", ("up",), 12)]
    + corners(lambda at: [box(*at(2, 1, 2, 6, 15, 6), "cell", ("north", "south", "west", "east"), 11), box(*at(2, 14, 2, 6, 15, 6), "steel", ("up",)), box(*at(3.5, 15, 3.5, 4.5, 15.7, 4.5), "pole")]),
    frame="electronum_battery_bank_2_frame", cell="electronum_battery_bank_2_cell", coil="electronum_winding", top="electronum_hoop_top", steel="steel", pole="electronum_block")
model("creative_generator", "creative_generator_frame", frame() + extrude("creative_generator_light", "light", 6, 10, 15),
    frame="creative_generator_frame", light="creative_generator_light")

for on in ("", "_on"):
    # An altar on stacks of books: a diamond jewel hangs between four horns, and burns like a star while it runs.
    model("thaumaturgy_experiment" + on, "obsidian", [box((0, 0, 0), (16, 1, 16), "obsidian"), box((1, 1, 1), (15, 4, 15), "books", ("north", "south", "west", "east")), box((0, 4, 0), (16, 6, 16), "obsidian", up="star")]
        + corners(lambda at: [box(*at(0, 6, 0, 3, 11, 3), "obsidian"), box(*at(1, 11, 1, 4, 14, 4), "obsidian"), box(*at(2, 14, 2, 4, 16, 4), "tip", glow=15 if on else 0, middle=True)])
        + stone("crystal", 7, (1, 1), (2, 1), (3, 3), (2, 2), (1, 1), glow=15 if on else 0) + ([plane("z", 8, (1, 6), (15, 16), "flare", 15, 3), plane("x", 8, (6, 1), (16, 15), "flare", 15, 3)] if on else []),
        obsidian="obsidian", books="thaumaturgy_experiment_books", star="thaumaturgy_experiment_star" + on, tip="blurite_crystal", crystal="thaumaturgy_experiment_crystal" + on, **({"flare": "thaumaturgy_experiment_flare"} if on else {}))
    # A spark that wants out, held down by four claws and ringed by motes.
    model("thaumaturgy_experiment_2" + on, "thaumaturgy_experiment_2_shell", [box((0, 0, 0), (16, 3, 16), "shell", glow=8 if on else 0)]
        + [box(a, b, "steel") for a, b in (((7, 3, 0), (9, 13, 2)), ((7, 3, 14), (9, 13, 16)), ((0, 3, 7), (2, 13, 9)), ((14, 3, 7), (16, 13, 9)),
            ((7, 13, 1), (9, 15, 5)), ((7, 13, 11), (9, 15, 15)), ((1, 13, 7), (5, 15, 9)), ((11, 13, 7), (15, 15, 9)), ((7, 11, 4), (9, 13, 5)), ((7, 11, 11), (9, 13, 12)), ((4, 11, 7), (5, 13, 9)), ((11, 11, 7), (12, 13, 9)))]
        + [box((6, 5, 6), (10, 12, 10), "core", glow=15), box((5, 6, 6), (11, 11, 10), "core", glow=15), box((6, 6, 5), (10, 11, 11), "core", glow=15)]
        + [plane("z", 8, (1, 3), (15, 16), "blaze", 15), plane("x", 8, (3, 1), (16, 15), "blaze", 15)] + corners(lambda at: [box(*at(1, 5, 1, 3, 7, 3), "mote", glow=15, middle=True), box(*at(2, 10, 2, 4, 12, 4), "mote", glow=15, middle=True)]),
        shell="thaumaturgy_experiment_2_shell" + on, steel="steel", core="thaumaturgy_experiment_2_core" + on, blaze="thaumaturgy_experiment_2_blaze" + on, mote="thaumaturgy_experiment_2_mote")
    # A scribe's desk on books. Over its ink hangs a slate with an eye on every side, and a diamond nib under it.
    model("glyph_experiment" + on, "glyph_experiment_desk", [box((1, 0, 1), (15, 4, 15), "books", ("north", "south", "west", "east", "down")), box((0, 4, 0), (16, 6, 16), "desk", glow=6 if on else 0), box((7, 5, 7), (9, 8, 9), "nib", glow=15),
        box((4, 8, 4), (12, 16, 12), "eye", glow=15 if on else 0, middle=True)],
        books="thaumaturgy_experiment_books", desk="glyph_experiment_desk" + on, nib="glyph_experiment_nib", eye="glyph_experiment_eye" + on)

HOLOGRAM = lambda y: [box((5, y, 5), (11, y + 6, 11), "light", glow=15, middle=True)] + [plane(axis, at, *((5, y), (11, y + 6)) if axis == "z" else ((y, 5), (y + 6, 11)), "light", 15, y - 5) for axis in "zx" for at in (5.01, 10.99)]
model("reconstitution_table", "machine_bottom", [box((0, 7, 0), (16, 10, 16), "case", up="grid"), box((2, 2, 2), (14, 3, 14), "steel")] + corners(lambda at: [box(*at(1, 0, 1, 4, 7, 4), "steel"), box(*at(0, 10, 0, 3, 12, 3), "copper"), box(*at(1, 12, 1, 3, 16, 3), "crystal", glow=15, middle=True)]) + HOLOGRAM(10),
    case="machine_bottom", grid="reconstitution_grid", steel="steel", copper="minecraft:block/copper_block", crystal="violet_crystal", light="reconstitution_light")
model("reconstitution_machine", "machine_bottom", [box((0, 0, 0), (16, 3, 16), "case", up="grid"), box((0, 13, 0), (16, 16, 16), "case", up="grid"), box((0, 3, 14), (16, 13, 16), "case", ("north", "south", "west", "east")),
    box((0, 3, 0), (2, 13, 2), "case"), box((14, 3, 0), (16, 13, 2), "case")] + corners(lambda at: [box(*at(3, 3, 3, 5, 5, 5), "crystal", glow=15, middle=True), box(*at(3, 11, 3, 5, 13, 5), "crystal", glow=15, middle=True)]) + HOLOGRAM(5),
    case="machine_bottom", grid="reconstitution_grid", crystal="violet_crystal", light="reconstitution_light")

# A block that can't settle on what it is, floating between two loops of copper on four posts.
for stage in ("", "_formed", "_charged"):
    lively = stage if stage == "_charged" else ""
    model("processing_experiment_2" + stage, "processing_experiment_2_frame", frame() + corners(lambda at: [box(*at(3.2, 1, 3.2, 4.8, 14, 4.8), "steel", ("north", "south", "west", "east"))])
        + ring("loop", 5.5, 1.5, 3, 5, 12 if lively else 0) + ring("loop", 5.5, 1.5, 11, 13, 12 if lively else 0) + [box((5, 5, 5), (11, 11, 11), "block", glow={"_formed": 9, "_charged": 15}.get(stage, 0))],
        frame="processing_experiment_2_frame", steel="steel", loop="processing_experiment_2_loop" + lively, block="processing_experiment_2_block" + stage)

# ---- the hull round Processing Experiment 2's structure ----------------------------------------------------------------
# One side, three blocks square, drawn by client/HullRenderer over the real blocks for each of the six. In the pixels of that side: a to the right, b down (0 to 48),
# d outward from the blocks. Models may not be as big as that, so these are half size. No face may lie on a block's border outside, where a neighbor's own face would flicker with it.
# What is more than 48 wide goes round an edge of the cube, and its flat ends there are in a box of their own: two sides have them, and HullMesh draws one.

PANEL = {"front": "north", "right": "west", "left": "east", "up": "up", "down": "down"}


def slab(a1, b1, a2, b2, d1, d2, tex, faces=("front", "left", "right", "up", "down"), angle=0, uv=None, size=16, turn=0, glow=0, lie=None):
    """A box on a side. {@code uv}: where in the texture its front begins; {@code size}: of the texture; {@code turn}: the front's picture, by 90 degrees."""
    u, v = uv or (0, 0)
    w, h, deep = a2 - a1, b2 - b1, d2 - d1
    k = 16 / size
    fit = lambda *r: [x * k for x in r]
    of = {"front": fit(u, v, u + (h if turn % 2 else w), v + (w if turn % 2 else h)), "left": fit(u, v, u + deep, v + h), "right": fit(u, v, u + deep, v + h), "up": fit(u, v, u + w, v + deep), "down": fit(u, v, u + w, v + deep)}
    out = {"from": [20 - a2 / 2, 20 - b2 / 2, 8 - d2 / 2], "to": [20 - a1 / 2, 20 - b1 / 2, 8 - d1 / 2], "faces": {PANEL[f]: {"uv": of[f], "texture": "#" + tex} | ({"rotation": 90 * turn} if turn and f == "front" else {}) for f in faces}}
    if angle: out["rotation"] = {"origin": [8, 8, 8], "axis": "z", "angle": angle}
    return lit(out, glow)


def round_about(r1, r2, half, d1, d2, tex, angles, faces=("front", "up", "down"), **more):
    """Boxes that lie across the way from the middle, at r1 to r2 from it, at each of these angles in all four quarters. Down in the texture is toward the middle."""
    out = []
    swap = {"up": "right", "down": "left", "left": "up", "right": "down", "front": "front"}
    for angle in angles:
        for q in range(4):
            lo, hi = (24 - r2, 24 - r1) if q in (0, 3) else (24 + r1, 24 + r2)
            if q % 2 == 0: out.append(slab(24 - half, lo, 24 + half, hi, d1, d2, tex, faces, angle, turn=q, **more))
            else: out.append(slab(lo, 24 - half, hi, 24 + half, d1, d2, tex, tuple(swap[f] for f in faces), angle, turn=q, **more))
    return out


def quarters(f):
    """f(span) in all four corners: span(a1, b1, a2, b2) gives a box there, and which of its sides look to the middle."""
    out = []
    for fa in (0, 1):
        for fb in (0, 1):
            def at(a1, b1, a2, b2, fa=fa, fb=fb): return ((48 - a2, 48 - a1) if fa else (a1, a2)) + ((48 - b2, 48 - b1) if fb else (b1, b2))
            out += f(lambda *r: (lambda q: (q[0], q[2], q[1], q[3]))(at(*r)), "left" if fa else "right", "up" if fb else "down")
    return out


def corner(span, across, along):
    """One brace: a cast block over the corner of the cube, an arm along both edges, and bolts."""
    out = [slab(*span(-2.5, -2.5, 11, 11), 0, 2.5, "brace", ("front",)), slab(*span(-2.5, 0, 11, 11), 0, 2.5, "brace", (across,)), slab(*span(0, -2.5, 11, 11), 0, 2.5, "brace", (along,)),
        slab(*span(0, -2.5, 11, 0), 0, 2.5, "brace", (across,)), slab(*span(-2.5, 0, 0, 11), 0, 2.5, "brace", (along,)),
        slab(*span(11, -2, 14.7, 6.5), 0, 2, "brace", ("front",)), slab(*span(11, 0, 14.7, 6.5), 0, 2, "brace", (across, along)), slab(*span(11, -2, 14.7, 0), 0, 2, "brace", (across,)),
        slab(*span(-2, 11, 6.5, 14.7), 0, 2, "brace", ("front",)), slab(*span(0, 11, 6.5, 14.7), 0, 2, "brace", (across, along)), slab(*span(-2, 11, 0, 14.7), 0, 2, "brace", (along,))]
    for a, b, d, w in ((3.1, 3.1, 2.5, 3), (11.9, 2, 2, 2), (2, 11.9, 2, 2)): out.append(slab(*span(a, b, a + w, b + w), d, d + .9, "bolt"))
    return out


EVEN, ODD, DIAGONAL = (0, 45), (-22.5, 22.5), (45,)


def side(coil):
    """What every side has: beams along the edges, braces over the corners, the coil with its clamps, and a conduit to each neighbor's coil."""
    r1, r2 = coil
    out = quarters(corner)
    for q in range(4):                                                            # beams from brace to brace
        a1, b1, a2, b2 = ((11, -1.5, 37, 3.5), (44.5, 11, 49.5, 37), (11, 44.5, 37, 49.5), (-1.5, 11, 3.5, 37))[q]
        out.append(slab(a1, b1, a2, b2, 0, 1.5, "beam", ("front", ("down", "left", "up", "right")[q]), turn=q))
    for odd, angles in ((0, EVEN), (.3, ODD)):
        out += round_about(r1, r2, 3.6, 0, 3.4 + odd, "coil", angles, ("front", "up", "down") + (("left", "right") if odd else ()))
        out += round_about(r1 + 1.1, r2 - 1.1, 3.25, 3.4, 4.6 + odd, "coil", angles, ("front", "up", "down") + (("left", "right") if odd else ()), uv=(.35, 1.1))
    out += round_about(r1 - .8, r2 + .9, 1.5, 0, 5.7, "clamp", DIAGONAL, ("front", "left", "right", "up", "down")) + round_about(r2 - .2, 24.5, 2.4, 0, 1.8, "clamp", DIAGONAL, ("front", "left", "right"))
    out += round_about((r1 + r2) / 2 - 1, (r1 + r2) / 2 + 1, 1, 5.7, 6.4, "bolt", DIAGONAL, ("front", "left", "right", "up", "down"))
    out += round_about(r2 - .5, 26.4, 3.1, 0, 2.4, "clamp", (0,), ("front",)) + round_about(r2 - .5, 24, 3.1, 0, 2.4, "clamp", (0,), ("left", "right")) + round_about(24, 26.4, 3.1, 0, 2.4, "clamp", (0,), ("left", "right"))
    out += round_about(r2 + .35, 26.7, .9, 2.4, 2.7, "light", (0,), ("front",), glow=15) + round_about(r2 + .3, r2 + 1.3, 3.95, .3, 1, "light", EVEN, ("front", "up"), glow=15) + round_about(r2 + .3, r2 + 1.3, 3.95, .3, 1.1, "light", ODD, ("front", "up"), glow=15)
    return out


def plate(hole=0):
    """The ground of it, in one piece or round a hole."""
    i, o = 24 - hole, 24 + hole
    return [slab(a, b, c, e, 0, .3, "plate", ("front",), uv=(a, b), size=48) for a, b, c, e in (((0, 0, 48, i), (0, o, 48, 48), (0, i, i, o), (o, i, 48, o)) if hole else ((0, 0, 48, 48),))]


def wheel(name, tex, d1, d2, axle=True):
    """A gear cut from its picture, with an edge wherever there is nothing beside a pixel but not to its axle."""
    f, n = art.HULLS[name]
    m = n // 2
    on = lambda x, y: 0 <= x < n and 0 <= y < n and bool(f(x, y)[3]) or axle and m - 2 <= x < m + 2 and m - 2 <= y < m + 2
    cells = [(x, y) for x in range(n) for y in range(n) if on(x, y)]
    x1, x2, y1, y2 = min(x for x, _ in cells), max(x for x, _ in cells) + 1, min(y for _, y in cells), max(y for _, y in cells) + 1
    out = [slab(x1 + 24 - m, y1 + 24 - m, x2 + 24 - m, y2 + 24 - m, d1, d2, tex, ("front",), uv=(x1, y1), size=n)]
    for face, dx, dy in (("up", 0, -1), ("down", 0, 1), ("left", -1, 0), ("right", 1, 0)):
        edge = {c for c in cells if not on(c[0] + dx, c[1] + dy)}
        while edge:
            x, y = min(edge); k = 0
            step = (1, 0) if dy else (0, 1)
            while (x + step[0] * k, y + step[1] * k) in edge: edge.discard((x + step[0] * k, y + step[1] * k)); k += 1
            w, h = (k, 1) if dy else (1, k)
            e = slab(x + 24 - m, y + 24 - m, x + 24 - m + w, y + 24 - m + h, d1, d2, tex, (face,), size=n)
            e["faces"][PANEL[face]]["uv"] = [v * 16 / n for v in (x, y, x + w, y + h)]
            out.append(e)
    return out


def hull(name, boxes, **textures):
    used = {"brace": "processing_hull_brace", "beam": "processing_hull_beam", "coil": "processing_hull_coil", "bolt": "processing_hull_bolt", "clamp": "processing_hull_clamp", "light": "processing_hull_light",
        "plate": "processing_hull_plate", "frame": "processing_hull_frame", "lining": "processing_hull_lining", "feed": "processing_hull_feed", "gear": "processing_hull_gear", "pinion": "processing_hull_pinion", "copper": "processing_hull_copper", "glow": "iron_heart_glow", "flesh": "iron_heart_flesh", "cast": "iron_heart_cast", "ring": "iron_heart_ring"} | textures
    named = {f["texture"][1:] for b in boxes for f in b["faces"].values()}
    MODELS["hull/" + name] = {"ambientocclusion": False, "textures": {k: f"paratech:block/{v}" for k, v in used.items() if k in named} | {"particle": "paratech:block/" + used["copper"]}, "elements": boxes}


CLOSED, WIDE, HOLE = (13, 18), (14.3, 18.3), 7.85
hull("shut", plate() + side(CLOSED) + [slab(19.6, 19.6, 28.4, 28.4, .3, 1.1, "clamp")])
# The opening: a deep frame, and its walls all the way in past the trapdoor, where the real blocks' own begin.
hull("open", plate(HOLE) + side(WIDE) + [slab(14, 14, 34, 24 - HOLE, 0, 5.2, "frame", ("front", "up", "left", "right")), slab(14, 24 + HOLE, 34, 34, 0, 5.2, "frame", ("front", "down", "left", "right"), turn=2),
       slab(14, 24 - HOLE, 24 - HOLE, 24 + HOLE, 0, 5.2, "frame", ("front", "left"), turn=3), slab(24 + HOLE, 24 - HOLE, 34, 24 + HOLE, 0, 5.2, "frame", ("front", "right"), turn=1)]
    + [slab(24 - HOLE, 24 - HOLE, 24 + HOLE, 24 - HOLE + .15, -16, 5.2, "lining", ("down",)), slab(24 - HOLE, 24 + HOLE - .15, 24 + HOLE, 24 + HOLE, -16, 5.2, "lining", ("up",)),
       slab(24 - HOLE, 24 - HOLE, 24 - HOLE + .15, 24 + HOLE, -16, 5.2, "lining", ("right",)), slab(24 + HOLE - .15, 24 - HOLE, 24 + HOLE, 24 + HOLE, -16, 5.2, "lining", ("left",))]
    + quarters(lambda span, *_: [slab(*span(14.6, 14.6, 16.9, 16.9), 5.2, 6, "bolt")]), plate="processing_hull_plate_open")
# Underneath: a low collar with arrows that point to where the power goes in.
hull("feed", plate(HOLE) + side(WIDE) + round_about(HOLE, 11.9, 7.85, 0, 2.6, "feed", (0,), ("front", "left", "right", "up", "down")), plate="processing_hull_plate_open")
# What turns: a big wheel and a small one on the same axle, which goes right through both.
hull("gears", wheel("processing_hull_gear", "gear", 1.5, 3.2) + wheel("processing_hull_pinion", "pinion", 3.2, 4.9) + [slab(22, 22, 26, 26, 1.1, 6, "clamp"), slab(23, 23, 25, 25, 6, 6.6, "bolt")])


# ---- the hull round the Iron Heart ----
# The same, for sides of five blocks: everything is still placed from the middle at 24, so a side runs from -16 to 64. Models fit as far as that and 8 more on each side.
# It is cut along the blocks' borders, as client/HeartRenderer tints what lies over each rusted frame.

IRON = dict(brace="iron_heart_brace", beam="iron_heart_beam", bolt="iron_heart_bolt", plate="iron_heart_plate", gear="iron_heart_gear", pinion="iron_heart_pinion", copper="iron_heart_cast")


def heart_side(open=False):
    out = [slab(16 * i - 16, 16 * j - 16, 16 * i, 16 * j, 0, .3, "plate", ("front",), uv=(16 * i, 16 * j), size=80) for i in range(5) for j in range(5) if not open or (i, j) != (2, 2)]
    out += quarters(lambda span, across, along: corner(lambda a1, b1, a2, b2: span(a1 - 16, b1 - 16, a2 - 16, b2 - 16), across, along))
    for q in range(4):                                                            # beams from brace to brace, a piece for each block
        for p1, p2 in ((-5, 0), (0, 16), (16, 32), (32, 48), (48, 53)):
            a1, b1, a2, b2 = ((p1, -17.5, p2, -12.5), (60.5, p1, 65.5, p2), (p1, 60.5, p2, 65.5), (-17.5, p1, -12.5, p2))[q]
            out.append(slab(a1, b1, a2, b2, 0, 1.5, "beam", ("front", ("down", "left", "up", "right")[q]), turn=q))
    out += round_about(24.6, 41.9, 4.6, .3, 3, "cast", (0,), ("front", "up", "down", "left", "right")) + round_about(25.6, 27.6, 1, 3, 3.9, "bolt", (0,), ("front", "up", "down", "left", "right")) + round_about(38, 40, 1, 3, 3.9, "bolt", (0,), ("front", "up", "down", "left", "right"))
    return out


hull("heart_shut", heart_side() + [slab(8, 8, 40, 40, .3, .6, "glow", ("front",), size=32, glow=15)], **IRON)
# A collar round the hollow, its walls all the way in, and the pipes that hold the heart.
hull("heart_open", heart_side(True) + [slab(14, 14, 34, 24 - HOLE, 0, 4.4, "frame", ("front", "up", "left", "right")), slab(14, 24 + HOLE, 34, 34, 0, 4.4, "frame", ("front", "down", "left", "right"), turn=2),
       slab(14, 24 - HOLE, 24 - HOLE, 24 + HOLE, 0, 4.4, "frame", ("front", "left"), turn=3), slab(24 + HOLE, 24 - HOLE, 34, 24 + HOLE, 0, 4.4, "frame", ("front", "right"), turn=1)]
    + [slab(24 - HOLE, 24 - HOLE, 24 + HOLE, 24 - HOLE + .15, -16, 4.4, "lining", ("down",)), slab(24 - HOLE, 24 + HOLE - .15, 24 + HOLE, 24 + HOLE, -16, 4.4, "lining", ("up",)),
       slab(24 - HOLE, 24 - HOLE, 24 - HOLE + .15, 24 + HOLE, -16, 4.4, "lining", ("right",)), slab(24 + HOLE - .15, 24 - HOLE, 24 + HOLE, 24 + HOLE, -16, 4.4, "lining", ("left",))]
    + [slab(24 - HOLE, 24 - HOLE, 24 + HOLE, 24 + HOLE, -15.9, -15.7, "glow", ("front",), uv=(8, 8), size=32, glow=15)]
    + [slab(20, 16.3, 22.5, 20, -9, -6.5, "cast"), slab(26, 16.3, 28, 20, -10, -8, "cast"), slab(16.3, 24, 19, 26, -9, -7, "cast"), slab(29, 24, 31.7, 26.5, -9, -6.5, "cast")]
    + quarters(lambda span, *_: [slab(*span(14.6, 14.6, 16.9, 16.9), 4.4, 5.2, "bolt")]), **IRON)
hull("heart_gear", wheel("iron_heart_gear", "gear", 1.5, 4) + [slab(21, 21, 27, 27, 4, 5.4, "cast"), slab(23, 23, 25, 25, 5.4, 6.2, "bolt")], **IRON)
hull("heart_ring", wheel("iron_heart_ring", "ring", 1.5, 4, axle=False), **IRON)
hull("heart_pinion", wheel("iron_heart_pinion", "pinion", 1.5, 4) + [slab(22, 22, 26, 26, 4, 5, "cast"), slab(23, 23, 25, 25, 5, 5.7, "bolt")], **IRON)
hull("heart_beating", [e | {"shade": False, "light_emission": 15} for e in wheel("iron_heart_flesh", "flesh", -11, -2.5)], **IRON)

# A small heart of iron in a cage, held by a pipe from each side.
model("iron_heart_core", "iron_heart_core_frame", frame() + [box((5, 5, 5), (11, 11, 11), "flesh", glow=12, middle=True), box((4, 7, 6), (12, 11.5, 10), "flesh", glow=12, middle=True), box((6, 7, 4), (10, 11.5, 12), "flesh", glow=12, middle=True), box((6, 3.5, 6), (10, 5, 10), "flesh", glow=12, middle=True)]
    + [box((5, 11.5, 7), (7, 16, 9), "pipe"), box((9, 11.5, 7), (11, 14, 9), "pipe"), box((11, 12, 7), (16, 14, 9), "pipe"), box((0, 7.5, 7), (4, 9.5, 9), "pipe"), box((7, 7.5, 0), (9, 9.5, 4), "pipe"), box((7, 7.5, 12), (9, 9.5, 16), "pipe"), box((7, 1, 7), (9, 3.5, 9), "pipe")],
    frame="iron_heart_core_frame", flesh="iron_heart_core_flesh", pipe="iron_heart_cast")


for stage, turning in (("", ""), ("_working", "_on"), ("_dormant", ""), ("_source", "_on")):
    model("processing_experiment" + stage, "processing_experiment_frame", frame() + extrude("processing_experiment_gear" + turning, "gear", 2.5, 4.5) + extrude("processing_experiment_gear_back" + turning, "back", 11.5, 13.5)
        + [box((5, 5, 5), (11, 11, 11), "core", glow={"_working": 13, "_source": 15, "_dormant": 5}.get(stage, 0)), box((7, 1, 7), (9, 5, 9), "steel"), box((7, 11, 7), (9, 14, 9), "steel")],
        frame="processing_experiment_frame", steel="steel", gear="processing_experiment_gear" + turning, back="processing_experiment_gear_back" + turning, core="processing_experiment_core" + stage)

# Half a block: a ring of log round a pool of light, a shard of whatever it is over it, and wire.
WIRE = [((7, 6, 0), (9, 7, 4)), ((7, 6, 12), (9, 7, 16)), ((0, 6, 7), (4, 7, 9)), ((12, 6, 7), (16, 7, 9))]
model("gateway_experiment", "gateway_experiment_top", ring("top", 8, 3, 0, 6) + [box((3, 1, 3), (13, 2, 13), "portal", ("up",), 13), box((3, 0, 3), (13, 1, 13), "bark", ("down",))]
    + [box(a, b, "wire") for a, b in WIRE] + corners(lambda at: [box(*at(0, 6, 0, 3, 8, 3), "blurite", glow=12)]) + stone("shard", 3, (1, 1), (2, 2), (1, 2)),
    top="gateway_experiment_top", bark="gateway_experiment_side", portal="gateway_experiment_portal", wire="electronum_wire", blurite="blurite_crystal", shard="gateway_experiment_shard")
for e in MODELS["gateway_experiment"]["elements"][:4]:
    for s, f in e["faces"].items(): f["texture"] = "#top" if s in ("up", "down") else "#bark"; f["uv"] = f["uv"] if s in ("up", "down") else [f["uv"][0], 10, f["uv"][2], 16]


# ---- the spawner generator: blocks that touch are one cage, so its parts are drawn where they are needed ---------------

CAGE = {"frame": "spawner_generator_frame", "bars": "spawner_generator_bars", "core": "spawner_generator_core"}
GRID = plane("z", 1, (0, 0), (16, 16), "bars")
def ember(on): return {"core": "spawner_generator_core" + on}, 14 if on else 0


for on in ("", "_on"):
    more, glow = ember(on)
    model("spawner_generator_middle" + on, "spawner_generator_frame", [box((5, 5, 5), (11, 11, 11), "core", glow=glow)], **more)
    model("spawner_generator_link" + on, "spawner_generator_frame", [box((6, 6, 0), (10, 10, 5), "core", ("west", "east", "up", "down"), glow)], **more)
model("spawner_generator_bars", "spawner_generator_frame", [GRID], bars=CAGE["bars"])
model("spawner_generator_beam", "spawner_generator_frame", [box((0, 14, 0), (16, 16, 2), "frame", ("north", "south", "up", "down"))], frame="spawner_generator_beam")
model("spawner_generator_post", "spawner_generator_frame", [box((0, 0, 0), (2, 16, 2), "frame", ("north", "south", "west", "east"))], frame="spawner_generator_post")
# a hair bigger than the beams that end in it, so the two never flicker
model("spawner_generator_corner", "spawner_generator_frame", [box((-.02, 13, -.02), (3, 16.02, 3), "frame")], frame="spawner_generator_frame")
model("spawner_generator", "spawner_generator_frame", frame(floor=False) + [box((5, 5, 5), (11, 11, 11), "core")] + [plane(axis, at, (2, 2), (14, 14), "bars") for axis in "xyz" for at in (1, 15)], **CAGE)


def cage():
    """The block state: x turns up to north, north to down, down to south; then y turns north to east, east to south."""
    X, Y = {"up": "north", "north": "down", "down": "south", "south": "up", "west": "west", "east": "east"}, {"north": "east", "east": "south", "south": "west", "west": "north", "up": "up", "down": "down"}
    parts, done = [], set()
    def add(name, sides, joined="false", **when):
        """Everywhere it can be turned to, once: drawn where all of its sides are open (or joined)."""
        for y in range(4):
            for x in range(4):
                at = list(sides)
                for _ in range(x): at = [X[s] for s in at]
                for _ in range(y): at = [Y[s] for s in at]
                if (key := (name, frozenset(at))) in done: continue
                done.add(key)
                parts.append({"when": {s: joined for s in sorted(at)} | when, "apply": {"model": f"paratech:block/{name}"} | ({"x": 90 * x} if x else {}) | ({"y": 90 * y} if y else {})})
    for active, on in (("false", ""), ("true", "_on")):
        parts.append({"when": {"active": active}, "apply": {"model": "paratech:block/spawner_generator_middle" + on}})
        add("spawner_generator_link" + on, ["north"], "true", active=active)
    add("spawner_generator_bars", ["north"])
    add("spawner_generator_corner", ["up", "north", "west"])
    # a beam lies along x or z, and a post stands; turned over, one never becomes the other
    add("spawner_generator_beam", ["up", "north"])
    for y, sides in enumerate((("north", "west"), ("north", "east"), ("south", "east"), ("south", "west"))):
        parts.append({"when": {s: "false" for s in sides}, "apply": {"model": "paratech:block/spawner_generator_post"} | ({"y": 90 * y} if y else {})})
    return {"multipart": parts}


# ---- what joins them: cables, tubes and copper dust ------------------------------------------------------------------
# client/JointModel adds one of these on each side where something is joined (machine/Joints), so any of them has to go with any other of the same block:
# tools/check_paratech_joints.py looks for gaps, flicker and anything in the way of a moving part.
#
# All are written as if on the north side: (across, up, how deep in). On the top and the bottom "up" is z. A lead starts at the socket's back, two pixels
# in, and ends at what it feeds.

FACING = [f"perpetual_motion_generator_{i}" for i in range(1, 9)] + ["creative_generator", "processing_experiment", "reconstitution_machine"]
AIM = {"north": lambda u, v, d: (u, v, d), "south": lambda u, v, d: (u, v, 16 - d), "west": lambda u, v, d: (d, v, u), "east": lambda u, v, d: (16 - d, v, u),
    "up": lambda u, v, d: (u, 16 - d, v), "down": lambda u, v, d: (u, d, v)}
LEVEL = ("north", "south", "west", "east")
JOINTS = {}


def aim(side, a, b):
    a, b = AIM[side](*a), AIM[side](*b)
    return tuple(map(min, a, b)), tuple(map(max, a, b))


def lead(a, b):
    """Turns of electronum wire along the longest side of the box, with light running through them."""
    size = [q - p for p, q in zip(a, b)]
    run = size.index(max(size))
    # a texture's across is x, or z on the west and east; its down is y, or z on the top and bottom
    return box(a, b, "down", glow=12, **{s: "across" for s in SIDES if (2 if s in ("west", "east") else 0) == run})


def bit(side, kind, a, b):
    """One box of a joint. A plate is the socket's: its face and back have the socket's picture, its edges the frame's."""
    a, b = aim(side, a, b)
    if kind == "lead": return lead(a, b)
    if kind == "plate": return box(a, b, "edge", **{s: "port" for s in SIDES if AXIS[s][0] == AXIS[side][0]})
    return box(a, b, kind, glow=9 if kind == "pipe" else 0)


def L(*a): return "lead", a[:3], a[3:]
def P(*a): return "pipe", a[:3], a[3:]
def B(kind, *a): return kind, a[:3], a[3:]


def plate(half, deep=2, arms=True, out=(2, 14)):
    """The socket: a plate, and arms that hold it in a frame's opening."""
    lo, hi = 8 - half, 8 + half
    whole = [B("plate", lo, lo, 0, hi, hi, deep)]
    return whole + [B("plate", *a) for a in ((2, 7.1, 0, lo, 8.9, deep), (hi, 7.1, 0, 14, 8.9, deep), (7.1, out[0], 0, 8.9, lo, deep), (7.1, hi, 0, 8.9, out[1], deep)) if a[0] < a[3] and a[1] < a[4]] if arms else whole


def shoe(deep): return [B("copper", 4, .1, -.2, 12, 3.2, deep)]
# a lid for dust to lie on, let into the top of a frame; a hair under its edge, but for the copper in the middle
LID = [B("edge", 2, 3, 0, 14, 13, 2), B("edge", 3, 2, 0, 13, 3, 2), B("edge", 3, 13, 0, 13, 14, 2), B("copper", 5, 5, -.1, 11, 11, 1)]
PAD = {half: [B("plate", 8 - half, 8 - half, -.25, 8 + half, 8 + half, .5)] for half in (4, 5)}      # on a face that is solid anyway


def risers(bits, deep=1):
    """Copper from the shoe up to every lead that begins at the front, as a sleeve round its end."""
    front = min((a[2] for kind, a, b in bits), default=2)
    return [B("copper", a[0] - .2, 2, a[2] - .2, b[0] + .2, b[1] + .2, a[2] - .2 + deep) for kind, a, b in bits if a[2] == front]


def joints(name, edge, wire, tube=None, socket=None, dust=None, riser=1, rise={}, deep=2.9, lid=True, **textures):
    """All joints of a block. wire, tube: side -> the leads inside, "level" for all four sides and "ends" for top and bottom (tube: None, nothing in it takes items,
    so the socket for a tube is shut). socket(side, half) -> the socket's boxes; dust: side -> leads, where they aren't the cable's."""
    socket = socket or (lambda side, half: plate(half, arms=side != "down"))
    of = lambda leads, side: (leads or {}).get(side, (leads or {}).get("level" if side in LEVEL else "ends", []))
    sides = LEVEL + ("up", "down") if name in FACING else ("north", "up", "down")
    def save(kind, side, bits):
        used = {"edge": edge, "port": name + "_port", "down": "electronum_winding", "across": "electronum_hoop", "pipe": "port_pipe", "copper": "port_copper"} | textures
        boxes = [bit(side, *b) for b in bits]
        named = {f["texture"][1:] for b in boxes for f in b["faces"].values()}
        MODELS[f"joint/{name}_{kind}_{side}"] = {"ambientocclusion": False, "textures": {k: v if ":" in v else f"paratech:block/{v}" for k, v in ({"particle": edge} | used).items() if k in named or k == "particle"}, "elements": boxes}
        JOINTS.setdefault(name, []).append((kind, side))
    for side in sides:
        if wire is not None:
            save("cable", side, socket(side, 4) + of(wire, side))
            if side in LEVEL:
                leads = of(dust if dust else wire, side)
                thick = riser if side in ("north", "south") else 1
                save("dust", side, shoe(2.4 if thick < 1 else deep) + rise.get(side, risers(leads, thick)) + leads)
            elif side == "up" and lid: save("dust", side, (LID if lid is True else lid) + of(wire, side))
        save("tube", side, socket(side, 5) + of(tube, side))


def frame_joints(name, *a, **k): joints(name, name + "_frame", *a, **k)


# The coils get the power, the crystal the items.
frame_joints("item_bridge", {"level": [L(7, 4, 2, 9, 12, 3)], "ends": [L(3, 7, 2, 5, 9, 4), L(11, 7, 2, 13, 9, 4)]}, {"level": [P(6, 6, 2, 10, 10, 5)], "ends": [P(6, 6, 2, 10, 10, 3)]})
low = [b for u in (5, 10) for b in (L(u, 2.5, 2, u + 1, 5, 3), L(u, 2.5, 3, u + 1, 3.5, 5))]
frame_joints("power_bridge", {"level": low + [b for u in (5, 10) for b in (L(u, 11, 2, u + 1, 13.5, 3), L(u, 12.5, 3, u + 1, 13.5, 5))]}, dust={"level": low},
    socket=lambda side, half: plate(half, .9 if side == "down" else 2, side != "down"))
# Generators 1 to 3 give what their axles turn out.
AXLE_LEADS = {"north": [L(6, 6, 2, 10, 10, 4)], "south": [L(6, 6, 2, 10, 10, 4)], "level": [L(11.3, 7, 2, 12.3, 9, 7)], "ends": [L(7, 11, 2, 9, 12, 7)]}
for i in (1, 2): frame_joints(f"perpetual_motion_generator_{i}", AXLE_LEADS)
frame_joints("perpetual_motion_generator_3", {"north": [L(5, 5, 2, 7, 7, 4), L(10, 10, 2, 12, 12, 4)], "south": [L(4.5, 4.5, 2, 7.5, 7.5, 4), L(9.5, 9.5, 2, 12.5, 12.5, 4)], "west": [L(11, 5, 2, 12, 7, 5)], "east": [L(11, 10, 2, 12, 12, 4)],
    "up": [L(10, 11, 2, 12, 12, 4)], "down": [L(5, 11, 2, 7, 12, 5)]}, deep=1.9)
# Four pins that hold the core between its rings.
pins = [L(u, v, 2, u + 1, v + 1, 6) for v in (6, 9) for u in (6, 9)]
frame_joints("perpetual_motion_generator_4", {"level": pins, "ends": pins}, dust={"level": pins[:2]})
# From the beam the balls hang on, out of their way.
frame_joints("perpetual_motion_generator_5", {"north": [L(7, 10, 2, 9, 14, 4), L(7, 13.4, 4, 9, 14, 7)], "south": [L(7, 10, 2, 9, 14, 4), L(7, 13.4, 4, 9, 14, 7)], "level": [L(10, 10, 1, 12, 14, 3), L(9, 13.2, 2, 10, 14, 3)],
    "up": [L(5, 6, 2, 11, 7, 2.8), L(5, 9, 2, 11, 10, 2.8)], "down": [L(4, 11, 2, 5, 12, 14), L(4, 9, 13.2, 5, 11, 14)]}, socket=lambda side, half: plate(half, 1 if side in ("west", "east") else 2, side != "down"))
frame_joints("perpetual_motion_generator_6", {"level": [L(6, 6, 2, 10, 10, 3)], "up": [L(3, 7, 2, 5, 9, 7), L(11, 7, 2, 13, 9, 7)], "down": [L(3, 7, 1.8, 5, 9, 7), L(11, 7, 1.8, 13, 9, 7)]}, socket=lambda side, half: plate(half, 1.9 if side == "down" else 2, side != "down"))
# To the plates, as in the power bridge, out of reach of the fire.
frame_joints("perpetual_motion_generator_7", {"level": low + [b for u in (5, 10) for b in (L(u, 11, 2, u + 1, 13.5, 3), L(u, 12.5, 3, u + 1, 13.5, 5))]}, dust={"level": low},
    socket=lambda side, half: plate(half, .9 if side == "down" else 2, side != "down"))
# To the elements from the sides, to what they heat from above and below.
frame_joints("perpetual_motion_generator_8", {"level": [L(4, 6, 2, 5, 10, 3), L(11, 6, 2, 12, 10, 3)], "up": [L(7, 7, 2, 9, 9, 5)], "down": [L(7, 7, 1.8, 9, 9, 5)]}, socket=lambda side, half: plate(half, 1.9 if side == "down" else 2, side != "down"))
# Between the cells.
frame_joints("electronum_battery_bank", {"level": [L(7, 5, 2, 9, 11, 7)], "ends": [L(6.5, 6.5, 2, 9.5, 9.5, 5)]}, {"level": [P(7, 6, 2, 9, 10, 7)], "ends": [P(6.5, 6.5, 2, 9.5, 9.5, 5)]})
frame_joints("electronum_battery_bank_2", {"level": [L(7, 5, 2, 9, 11, 6)], "ends": [L(6.5, 6.5, 1, 9.5, 9.5, 2)]}, {"level": [P(7, 6, 2, 9, 10, 6)], "ends": []})
frame_joints("creative_generator", {"north": [L(7, 7, 2, 9, 9, 6)], "south": [L(7, 7, 2, 9, 9, 6)], "level": [L(5, 6, 2, 6, 10, 4), L(10, 6, 2, 11, 10, 4)], "ends": [L(4, 7, 2, 6, 9, 3), L(10, 7, 2, 12, 9, 3)]},
    rise={s: [B("copper", 4.7, 2, 1.8, 5.9, 10.2, 2.8), B("copper", 10.1, 2, 1.8, 11.3, 10.2, 2.8)] for s in ("west", "east")})
frame_joints("processing_experiment", {"level": [L(7, 7, 2, 9, 9, 5)], "ends": [L(6, 6, 2, 10, 10, 5)]}, {"level": [P(6, 6, 2, 10, 10, 5)], "ends": [P(6, 6, 2, 10, 10, 5)]}, riser=.6)
# Joined cages have no frame between them, so here the socket is held by bars of the grid, which is always there.
def caged(half):
    lo, hi = 8 - half, 8 + half
    return ([B("bar", *a) for x in (5, 10) for a in ((x, .05, .5, x + 1, lo, 1.5), (x, hi, .5, x + 1, 15.95, 1.5))] + [B("bar", *a) for y in (5, 10) for a in ((.05, y, .6, lo, y + 1, 1.4), (hi, y, .6, 15.95, y + 1, 1.4))])
frame_joints("spawner_generator", {"level": [L(7, 7, 2, 9, 9, 5)], "ends": [L(7, 7, 2, 9, 9, 5)]}, socket=lambda side, half: plate(half, arms=False) + caged(half), bar="steel")
# Its top, bottom and back are solid, so there the socket lies on them; what it feeds is the light.
joints("reconstitution_machine", "machine_bottom", {"level": [L(7, 7, 2, 9, 9, 5)], "ends": [L(7, 7, 3, 9, 9, 5)]}, {"level": [P(6, 6, 2, 10, 10, 5)], "ends": [P(6, 6, 3, 10, 10, 5)]},
    socket=lambda side, half: PAD[half] if side in ("up", "down", "south") else plate(half, out=(3, 13)), lid=[B("copper", 5, 5, -.1, 11, 11, 1)])


# Those that are no frames.
def claw(side, half):
    """The second Thaumaturgy Experiment: a clamp round a claw, a plate between the claws' tips, and one under the shell."""
    if side == "down": return PAD[half]
    if side == "up": return [B("plate", 8 - half, 8 - half, 0, 8 + half, 8 + half, 2)]
    return [B("plate", 5, 5, -.25, 11, 11, 3)] if half == 4 else [B("plate", 3, 3, -.25, 13, 12.9, 2.1)]


joints("thaumaturgy_experiment_2", "steel", {"level": [L(6, 7, 3, 7, 9, 5), L(9, 7, 3, 10, 9, 5)], "up": [L(6, 6, 2, 7, 7, 4), L(9, 9, 2, 10, 10, 4)], "down": [L(6, 6, 3, 7, 7, 5), L(9, 9, 3, 10, 10, 5)]}, socket=claw,
    dust={"level": [L(7, 3, 2, 9, 3.6, 6), L(7, 3, 6, 9, 5, 7)]},
    lid=[B("edge", 0, 0, 0, 16, 16, 1), B("edge", 5, 5, 1, 11, 11, 2), B("copper", 4, 4, -.1, 12, 12, .5)])


def post(side, half):
    """The gateway is half a block: a terminal stands on its rim, and for what comes from above, a mast on its corners."""
    if side == "down": return PAD[half]
    if side == "up":
        return ([B("plate", 8 - half, 8 - half, 0, 8 + half, 8 + half, 2)] + [B("post", *a) for x in (1, 14) for a in ((x, 1, 1, x + 1, 2, 8), (x, 14, 1, x + 1, 15, 8))]
            + [B("post", *a) for a in ((1, 2, 1, 2, 14, 2), (14, 2, 1, 15, 14, 2), (2, 7.5, 1, 8 - half, 8.5, 2), (8 + half, 7.5, 1, 14, 8.5, 2))])
    return [B("plate", 8 - half, 6, 0, 8 + half, 8 + half, 2)]


dip = [L(6.5, 6, 2, 9.5, 7.6, 4.1), L(6.5, 2, 3, 9.5, 6, 4.1)]
joints("gateway_experiment", "gateway_experiment_side", {"level": dip, "up": [L(7, 7, 2, 9, 9, 8)]}, socket=post, dust={"level": [L(6.5, 6, 0, 9.5, 7.6, 4.1), L(6.5, 2, 3, 9.5, 6, 4.1)]}, lid=None, post="blurite_crystal")

frame_joints("processing_experiment_2", {"level": [L(7, 7, 2, 9, 9, 5)], "ends": [L(7, 7, 2, 9, 9, 5)]})


def missing():
    """What a block state, item or model of the mod names that isn't there, and block textures that nothing names."""
    models, textures, out = {}, set(), []
    where = lambda id, kind, end: OUT / kind / (id.removeprefix("paratech:") + end)
    def names(x): return [v for k, v in x.items() if k == "model" and isinstance(v, str)] + [n for v in x.values() for n in names(v)] if isinstance(x, dict) else [n for v in x for n in names(v)] if isinstance(x, list) else []
    def visit(id, by):
        if not id.startswith("paratech:") or id in models: return
        models[id] = True
        if not where(id, "models", ".json").exists(): out.append(f"model {id}, named by {by}"); return
        m = json.loads(where(id, "models", ".json").read_text())
        if "parent" in m: visit(m["parent"], id)
        for t in m.get("textures", {}).values():
            if t.startswith("paratech:"): textures.add(t)
            if t.startswith("paratech:") and not where(t, "textures", ".png").exists(): out.append(f"texture {t}, named by {id}")
        for e in m.get("elements", []):
            for f in e["faces"].values():
                if "parent" in m and m["parent"].startswith("minecraft:") and f["texture"][1:] not in m["textures"]: out.append(f"{f['texture']} in {id}")
    for kind in ("blockstates", "items"):
        for file in sorted((OUT / kind).glob("*.json")):
            for id in names(json.loads(file.read_text())): visit(id, file.stem)
    for id in MODELS:                                                                         # these are named in client/JointModel, by the same rule, and client/HullRenderer
        if "/" in id: visit(f"paratech:block/{id}", "joints and hulls")
    for file in (OUT / "textures/block").glob("*.png"):
        if f"paratech:block/{file.stem}" not in textures: out.append(f"unused texture block/{file.stem}")
    for file in (OUT / "models/block").rglob("*.json"):
        if (id := f"paratech:block/{file.relative_to(OUT / 'models/block').with_suffix('')}") not in models: out.append(f"unused model {id}")
    return out


def main():
    for sub in ("joint", "hull"): (OUT / f"models/block/{sub}").mkdir(exist_ok=True)
    for name, m in MODELS.items():
        (OUT / f"models/block/{name}.json").write_text(json.dumps(m, separators=(", ", ": ")) + "\n")
    write = lambda name, state: (OUT / f"blockstates/{name}.json").write_text(json.dumps(state, indent=2) + "\n")
    write("spawner_generator", cage())
    for name in ("creative_generator", *(f"perpetual_motion_generator_{i}" for i in range(1, 9))):    # what moves in them faces whoever placed them
        write(name, {"variants": {f"facing={side}": {"model": f"paratech:block/{name}"} | ({"y": 90 * y} if y else {}) for y, side in enumerate(("north", "east", "south", "west"))}})
    lost = missing()
    print(f"{len(MODELS)} models, {'nothing missing' if not lost else 'but look at: ' + '; '.join(lost)}")


if __name__ == "__main__": main()
