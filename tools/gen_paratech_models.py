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
    return out + ([box((2, 0, 2), (14, 1, 14), tex, ("up", "down"))] if floor else [])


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
    # framed ones are turned a little in the inventory, or a post of the frame would stand right in front of what is inside
    turned = {"display": {"gui": {"rotation": [30, 205, 0], "translation": [0, 0, 0], "scale": [.625, .625, .625]}}} if "frame" in textures and name != "spawner_generator" else {}
    MODELS[name] = {"parent": "minecraft:block/block", "ambientocclusion": False} | turned | { "textures": {k: v if ":" in v else f"paratech:block/{v}" for k, v in textures.items()}, "elements": boxes}


# A tall blurite crystal hanging in two hoops of coil.
model("item_bridge", "item_bridge_frame", frame() + stone("crystal", 2, (1, 2), (2, 2), (3, 4), (2, 2), (1, 2))
    + ring("hoop", 5, 1, 4, 6, 12, up="top", down="top") + ring("hoop", 5, 1, 10, 12, 12, up="top", down="top") + corners(lambda at: [box(*at(2, y, 2, 4, y + 1, 4), "steel") for y in (4, 11)]),
    frame="item_bridge_frame", crystal="blurite_crystal", hoop="electronum_hoop", top="electronum_hoop_top", steel="steel")

# A small one held between two coils by nothing but the lightning.
model("power_bridge", "power_bridge_frame", frame() + stone("crystal", 5, (1, 1), (2, 4), (1, 1))
    + [box((4, 1, 4), (12, 2, 12), "steel"), box((5, 2, 5), (11, 4, 11), "coil", glow=12, up="top"), box((5, 12, 5), (11, 14, 11), "coil", glow=12, up="top", down="top"),
       box((2, 14, 7), (7, 15, 9), "steel"), box((9, 14, 7), (14, 15, 9), "steel"), box((7, 14, 2), (9, 15, 14), "steel"), plane("z", 8, (2, 4), (14, 12), "arcs", 15), plane("x", 8, (4, 2), (12, 14), "arcs", 15)],
    frame="power_bridge_frame", crystal="blurite_crystal", coil="electronum_winding", top="electronum_hoop_top", steel="steel", arcs="power_bridge_arcs")

# On one stand, at the back, so nothing is in the way of the wheel.
AXLE = [box((7, 7, 4), (9, 9, 14), "steel"), box((7, 1, 13), (9, 7, 14), "steel")]
model("perpetual_motion_generator_1", "perpetual_motion_generator_1_frame", frame() + AXLE + [box((2, 1, 2), (14, 5, 14), "water", ("north", "south", "west", "east", "up"))] + extrude("perpetual_motion_generator_1_wheel", "wheel", 6, 10),
    frame="perpetual_motion_generator_1_frame", steel="steel", water="perpetual_motion_generator_1_water", wheel="perpetual_motion_generator_1_wheel")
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
model("perpetual_motion_generator_6", "perpetual_motion_generator_6_frame", frame(floor=False) + [box((2, 0, 2), (14, 2, 14), "board", ("up", "down"), 9), box((5, 5, 5), (11, 11, 11), "chip", glow=13)] + ring("hoop", 5, 1, 7, 9, 12, up="top", down="top")
    + corners(lambda at: [box(*at(5, 2, 5, 6, 5, 6), "pin")]),
    frame="perpetual_motion_generator_6_frame", board="perpetual_motion_generator_6_board", chip="perpetual_motion_generator_6_chip", hoop="electronum_hoop", top="electronum_hoop_top", pin="minecraft:block/gold_block")

model("electronum_battery_bank", "electronum_battery_bank_frame", frame() + corners(lambda at: [box(*at(2, 1, 2, 7, 15, 7), "cell", ("north", "south", "west", "east"), 11), box(*at(2, 14, 2, 7, 15, 7), "steel", ("up",)), box(*at(4, 15, 4, 5, 16, 5), "pole")]),
    frame="electronum_battery_bank_frame", cell="electronum_battery_bank_cell", steel="steel", pole="electronum_block")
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

for stage, turning in (("", ""), ("_working", "_on"), ("_dormant", ""), ("_source", "_on")):
    model("processing_experiment" + stage, "processing_experiment_frame", frame() + extrude("processing_experiment_gear" + turning, "gear", 2, 4) + extrude("processing_experiment_gear_back" + turning, "back", 12, 14)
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
    for file in (OUT / "textures/block").glob("*.png"):
        if f"paratech:block/{file.stem}" not in textures: out.append(f"unused texture block/{file.stem}")
    for file in (OUT / "models/block").glob("*.json"):
        if f"paratech:block/{file.stem}" not in models: out.append(f"unused model block/{file.stem}")
    return out


def main():
    for name, m in MODELS.items():
        (OUT / f"models/block/{name}.json").write_text(json.dumps(m, separators=(", ", ": ")) + "\n")
    write = lambda name, state: (OUT / f"blockstates/{name}.json").write_text(json.dumps(state, indent=2) + "\n")
    write("spawner_generator", cage())
    for name in ("creative_generator", *(f"perpetual_motion_generator_{i}" for i in range(1, 7))):    # what moves in them faces whoever placed them
        write(name, {"variants": {f"facing={side}": {"model": f"paratech:block/{name}"} | ({"y": 90 * y} if y else {}) for y, side in enumerate(("north", "east", "south", "west"))}})
    lost = missing()
    print(f"{len(MODELS)} models, {'nothing missing' if not lost else 'but look at: ' + '; '.join(lost)}")


if __name__ == "__main__": main()
