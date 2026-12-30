#!/usr/bin/env python3
"""Block states, block models and item definitions for tubes, the tank and the nursery (stdlib only)."""
import json
from pathlib import Path

ASSETS = Path(__file__).resolve().parent.parent / "mods/cheloniculture/src/main/resources/assets/cheloniculture"
NS = "cheloniculture:block/"
SIDES = ("north", "south", "east", "west", "up", "down")

def write(rel, data):
    f = ASSETS / rel
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(json.dumps(data, indent=1) + "\n")

def box(a, b, tex, faces=SIDES): return {"from": list(a), "to": list(b), "faces": {f: {"texture": "#" + tex, "uv": [0, 0, 16, 16]} for f in faces}}

def model(name, textures, elements, vanilla={}, **extra):
    textures = {**{k: NS + v for k, v in textures.items()}, **vanilla}
    textures.setdefault("particle", next(iter(textures.values())))
    write(f"models/block/{name}.json", {"parent": "minecraft:block/block", "textures": textures, "elements": elements, **extra})

def item(name, block_model):
    write(f"items/{name}.json", {"model": {"type": "minecraft:model", "model": NS + block_model}})

# ---- tubes: glass panes held by solid rails, a collar at each joint -------------------------------------------------
def tubes(name, a):
    b, w, i = 16 - a, 0.75, 0.05                                     # rail thickness, pane inset (no coplanar faces)
    t = {"g": "tube", "r": "tube_rim"}
    # arm pointing north: z from 0 to a, four rails along it
    arm = [box((a + i, a + i, 0), (b - i, b - i, a), "g", ("east", "west", "up", "down"))]
    arm += [box((x, y, 0), (x + w, y + w, a), "r") for x in (a, b - w) for y in (a, b - w)]
    cap = [box((a + i, a + i, a + i), (b - i, b - i, b - i), "g", ("north",))]
    model(f"{name}_arm", t, arm)
    model(f"{name}_cap", t, cap)
    def ring(z):  # a square collar standing proud of the tube, facing north
        c0, c1 = a - 0.75, b + 0.75
        z0, z1 = z + 0.02, z + 1
        return [box((c0, c0, z0), (c1, a + 0.5, z1), "r"), box((c0, b - 0.5, z0), (c1, c1, z1), "r"),
                box((c0, a + 0.5, z0), (a + 0.5, b - 0.5, z1), "r"), box((b - 0.5, a + 0.5, z0), (c1, b - 0.5, z1), "r")]
    model(f"{name}_flange", t, ring(0))
    model(f"{name}_end", t, ring(a - 0.07))
    joined, parts = "tube|flange", []
    rots = (("north", {}), ("south", {"y": 180}), ("east", {"y": 90}), ("west", {"y": 270}), ("up", {"x": 270}), ("down", {"x": 90}))
    opposite = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "down", "down": "up"}
    for side, rot in rots:
        for state, kind in ((joined, "arm"), ("none", "cap"), ("flange", "flange")):
            parts.append({"when": {side: state}, "apply": {"model": NS + f"{name}_{kind}", **rot}})
        # a dead end: the closed face opposite the only connection
        end = {s: "none" for s, _ in rots}
        end[opposite[side]] = joined
        parts.append({"when": end, "apply": {"model": NS + f"{name}_end", **rot}})
    # the twelve edges of the middle: a rail only where the surface really turns, i.e. both sides open or both closed
    face = {"west": (0, False), "east": (0, True), "down": (1, False), "up": (1, True), "north": (2, False), "south": (2, True)}
    names = list(face)
    edges = []
    for n, f in enumerate(names):
        for g in names[n + 1:]:
            if face[f][0] == face[g][0]: continue
            lo, hi = [a, a, a], [b, b, b]
            for axis, high in (face[f], face[g]):
                lo[axis], hi[axis] = (b - w, b) if high else (a, a + w)
            edge = box(lo, hi, "r")
            edges.append(edge)
            model(f"{name}_edge_{f}_{g}", t, [edge])
            parts.append({"when": {"OR": [{f: v, g: v} for v in (joined, "none")]}, "apply": {"model": NS + f"{name}_edge_{f}_{g}"}})
    # water inside filled tubes is drawn by client/TubeRenderer (it needs the neighbors, and its own render pass)
    write(f"blockstates/{name}.json", {"multipart": parts})
    def rotated(e):  # the north arm turned to face south, for the inventory model
        (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
        faces = {{"north": "south", "south": "north", "east": "west", "west": "east"}.get(f, f): v for f, v in e["faces"].items()}
        return {"from": [16 - x1, y0, 16 - z1], "to": [16 - x0, y1, 16 - z0], "faces": faces}
    sides = [box((a + i, a + i, a), (b - i, b - i, b), "g", ("west", "east", "up", "down"))]
    sides += [box((x, y, a), (x + w, y + w, b), "r") for x in (a, b - w) for y in (a, b - w)]
    model(f"{name}_inventory", t, arm + [rotated(e) for e in arm] + sides)
    item(name, f"{name}_inventory")

tubes("small_tube", 4)
tubes("large_tube", 1)

# ---- tank -----------------------------------------------------------------------------------------------------------
FULL = ((0, 0, 0), (16, 16, 16))

def cube(name, tex):
    write(f"models/block/{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": NS + tex}})

cube("tank_glass", "tank_glass")
cube("tank_glass_formed", "tank_glass_formed")
write("blockstates/tank_glass.json", {"variants": {"formed=false": {"model": NS + "tank_glass"}, "formed=true": {"model": NS + "tank_glass_formed"}}})
item("tank_glass", "tank_glass")

# frames: a plain face when formed, plus a rim wherever the neighbor is not another of them
DIRS = {"west": (0, False), "east": (0, True), "down": (1, False), "up": (1, True), "north": (2, False), "south": (2, True)}
for d, (axis, high) in DIRS.items():
    elements = []
    for face, (fa, fh) in DIRS.items():
        if fa == axis: continue
        lo, hi = [0, 0, 0], [16, 16, 16]
        lo[fa] = hi[fa] = 16.02 if fh else -0.02
        lo[axis], hi[axis] = (15, 16) if high else (0, 1)
        elements.append(box(lo, hi, "r", (face,)))
    model(f"tank_rim_{d}", {"r": "tube_rim"}, elements)

def rims(): return [{"when": {"formed": "true", d: "false"}, "apply": {"model": NS + f"tank_rim_{d}"}} for d in DIRS]

cube("tank_frame", "tank_frame")
cube("tank_frame_formed", "tank_face")
write("blockstates/tank_frame.json", {"multipart": [{"when": {"formed": "false"}, "apply": {"model": NS + "tank_frame"}},
      {"when": {"formed": "true"}, "apply": {"model": NS + "tank_frame_formed"}}, *rims()]})
item("tank_frame", "tank_frame")

# the controllers' access panel: a 10x10 plate against the block's north (outer) wall
PANEL_UV = {"north": [3, 3, 13, 13], "south": [3, 3, 13, 13], "east": [15, 3, 16, 13], "west": [0, 3, 1, 13], "up": [3, 0, 13, 1], "down": [3, 15, 13, 16]}

def access_panel(z0, z1, front=True):
    faces = {"north": "#p", "south": "#b", "east": "#e", "west": "#e", "up": "#e", "down": "#e"}
    if not front: del faces["north"]
    return {"from": [3, 3, z0], "to": [13, 13, z1], "faces": {f: {"texture": t, "uv": PANEL_UV[f]} for f, t in faces.items()}}

PANEL = {"p": "access_panel", "b": "access_panel_back", "e": "tank_panel"}
PANEL_CLIMATE = {"p": "access_panel_climate", "b": "access_panel_back_climate", "e": "climate_panel"}

# tank controller: a pane of tank glass whose outer (north) face carries the panel, the plate's body just behind it
for suffix in ("", "_formed"):
    shell = {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {f: {"texture": "#f" if f == "north" else "#g", "cullface": f} for f in SIDES}}
    model(f"tank_controller{suffix}", {"g": "tank_glass" + suffix, "f": "tank_controller" + suffix, **PANEL}, [shell, access_panel(0, 1, front=False)])
variants = {}
for formed in ("false", "true"):
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        variants[f"facing={facing},formed={formed}"] = {"model": NS + "tank_controller" + ("_formed" if formed == "true" else ""), "y": y}
write("blockstates/tank_controller.json", {"variants": variants})
item("tank_controller", "tank_controller")

# ---- nursery: each block of the cube is one octant (modeled as the north-west one) ----------------------------------
def pane(a, b, face): return box(a, b, "g", (face,))

def material(kind, a, b, faces=SIDES):  # a block of sand, or water (tinted like the biome's)
    e = box(a, b, kind, faces)
    for face in e["faces"].values():
        del face["uv"]                     # texture follows position, so neighbors line up
        if kind == "w": face["tintindex"] = 0
    return e

def floor(kind):  # the north-west octant of the bottom layer: frame up the corner and round the foot
    # water has no faces toward the rest of the cube (south, east), so two wet floors read as one pool
    faces = ("up", "down", "north", "west") if kind == "w" else SIDES
    return [material(kind, (0.5, 2, 0.5), (16, 8, 16), faces),
            box((0, 0, 2), (2, 2, 16), "c"), box((2, 0, 0), (16, 2, 2), "c"), box((2, 0, 2), (16, 2, 16), "c"),
            box((0, 0, 0), (2, 16, 2), "c"),
            pane((2, 8, 0.5), (16, 16, 0.5), "north"), pane((0.5, 8, 2), (0.5, 16, 16), "west")]

def loose_floor(kind):  # on its own: the material inside a full frame
    cage = [box((x, 0, z), (x + 2, 16, z + 2), "c") for x in (0, 14) for z in (0, 14)]
    cage += [box((2, y, z), (14, y + 2, z + 2), "c") for y in (0, 14) for z in (0, 14)]
    cage += [box((x, y, 2), (x + 2, y + 2, 14), "c") for x in (0, 14) for y in (0, 14)]
    return [material(kind, (0.5, 0.5, 0.5), (15.5, 8, 15.5))] + cage

def empty_floor():  # the same frame around an empty tray: a dark drain and a low rim, so it reads as something to fill
    rim = [box((1, 2, 1), (15, 7, 2), "r"), box((1, 2, 14), (15, 7, 15), "r"), box((1, 2, 2), (2, 7, 14), "r"), box((14, 2, 2), (15, 7, 14), "r")]
    for e in rim:
        for face, f in e["faces"].items(): f["uv"] = [1, 9, 15, 14] if face not in ("up", "down") else [1, 9, 15, 10]
    return [box((1, 0.5, 1), (15, 2, 15), "t")] + rim + loose_frame

NT = {"c": "tank_panel", "g": "nursery_glass"}
VANILLA = {"s": "minecraft:block/sand", "w": "minecraft:block/water_still"}
upper = [pane((0, 0, 0.5), (16, 15, 0.5), "north"), pane((0.5, 0, 0), (0.5, 15, 16), "west"),
         pane((0, 15.5, 0), (16, 15.5, 16), "up"), box((0, 0, 0), (2, 14, 2), "c"),
         box((0, 14, 0), (16, 16, 2), "c"), box((0, 14, 2), (2, 16, 16), "c")]
loose_frame = [box((x, 0, z), (x + 2, 16, z + 2), "c") for x in (0, 14) for z in (0, 14)]
loose_frame += [box((2, y, z), (14, y + 2, z + 2), "c") for y in (0, 14) for z in (0, 14)]
loose_frame += [box((x, y, 2), (x + 2, y + 2, 14), "c") for x in (0, 14) for y in (0, 14)]
# the floor to craft: turns into one of the FLOORS below when something is clicked into it
model("nursery_floor", {"c": "tank_panel", "t": "nursery_tray", "r": "nursery_tray_rim", "particle": "tank_panel"}, empty_floor())
write("blockstates/nursery_floor.json", {"variants": {"": {"model": NS + "nursery_floor"}}})
item("nursery_floor", "nursery_floor")
ROT = {(0, 0): 0, (1, 0): 90, (1, 1): 180, (0, 1): 270}  # (x, z) of the corner -> turn from north-west
# ---- climate tier: gold casing, lamp-tinted glass (tint 1), and the sampled biome's substrate -------------------------
# family (ClimateFamily) -> vanilla block texture; None keeps the basic machine's own
FAMILIES = {"none": None, "sand": "sand", "red_sand": "red_sand", "grass": "moss_block", "podzol": "podzol_top", "snow": "snow",
            "mud": "mud", "stone": "stone", "mycelium": "mycelium_top", "nether": "netherrack", "end": "end_stone"}

def tinted(element):
    for face in element["faces"].values(): face["tintindex"] = 1
    return element

def lamp(a, b): return {**tinted(box(a, b, "l")), "light_emission": 15}

# the Nether and End nurseries' floors keep their own material in every look (soul sand / lava / end stone)
REALM_FLOORS = {"nursery_soul_floor": ("s", {"s": "minecraft:block/soul_sand"}), "nursery_lava_floor": ("w", {"w": "minecraft:block/lava_still"}),
                "nursery_end_floor": ("s", {"s": "minecraft:block/end_stone"})}

def climate_models(name, formed, vanilla=VANILLA):
    lamp_top = name in ("nursery_frame", "nursery_controller")
    elements = json.loads(json.dumps(formed))
    for e in elements:
        if any(f["texture"] == "#g" for f in e["faces"].values()): tinted(e)
    if lamp_top: elements.append(lamp((8, 13, 8), (16, 14, 16)))
    textures = {"c": "climate_panel", "g": "climate_pane", "l": "climate_lamp", **(PANEL_CLIMATE if name == "nursery_controller" else {})}
    model(f"{name}_climate", textures, elements, vanilla=vanilla)
    if name == "nursery_dry_floor":
        for family, tex in FAMILIES.items():
            if tex: write(f"models/block/{name}_climate_{family}.json", {"parent": NS + f"{name}_climate", "textures": {"s": f"minecraft:block/{tex}"}})

def climate_variants(name, corner, formed, y):
    key = f"corner={corner},formed=true,climate=true"
    if name == "nursery_wet_floor":  # the pool holds lava in the Nether (NurseryBlock.LAVA)
        return {f"{key},lava={l}": {"model": NS + f"{name}_climate" + ("_lava" if l == "true" else ""), "y": y} for l in ("false", "true")}
    if name != "nursery_dry_floor": return {key: {"model": NS + f"{name}_climate", "y": y}}
    return {f"{key},substrate={f}": {"model": NS + (f"{name}_climate_{f}" if t else f"{name}_climate"), "y": y} for f, t in FAMILIES.items()}

def climate_incubator():
    basic = json.loads((ASSETS / "models/block/incubator.json").read_text())
    elements = json.loads(json.dumps(basic["elements"]))
    for e in elements:
        if any(f["texture"] == "#glass" for f in e["faces"].values()): tinted(e)
    lid = box((4, 14, 4), (12, 15, 12), "lamp", ("down", "north", "south", "east", "west"))
    elements.append({**tinted(lid), "light_emission": 15})
    write("models/block/climate_incubator.json", {"parent": "minecraft:block/block", "textures": {**basic["textures"],
          "particle": NS + "climate_incubator_base", "base": NS + "climate_incubator_base", "top": NS + "climate_incubator_top",
          "glass": NS + "climate_glass", "lamp": NS + "climate_lamp"}, "elements": elements})
    parts = [{"when": {"climate": "false"}, "apply": {"model": NS + "incubator"}}]
    for family, tex in FAMILIES.items():
        name = "climate_incubator"
        if tex:
            name = f"climate_incubator_{family}"
            write(f"models/block/{name}.json", {"parent": NS + "climate_incubator",
                  "textures": {"hay_top": f"minecraft:block/{tex}", "hay_side": f"minecraft:block/{tex}"}})
        parts.append({"when": {"climate": "true", "substrate": family}, "apply": {"model": NS + name}})
    for n, when in ((1, "1|2|3"), (2, "2|3"), (3, "3")):
        parts.append({"when": {"eggs": when}, "apply": {"model": NS + f"incubator_eggs_{n}"}})
    write("blockstates/incubator.json", {"multipart": parts})

climate_incubator()
for kind in ("incubator", "nursery"):
    write(f"items/{kind}_climate_kit.json", {"model": {"type": "minecraft:model", "model": f"cheloniculture:item/{kind}_climate_kit"}})
for icon in ("incubator_climate_kit", "nursery_climate_kit", "biome_sample", "biome_sample_full"):
    write(f"models/item/{icon}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"cheloniculture:item/{icon}"}})
write("items/biome_sample.json", {"model": {"type": "minecraft:condition", "property": "minecraft:has_component", "component": "cheloniculture:biome",
      "on_true": {"type": "minecraft:model", "model": "cheloniculture:item/biome_sample_full"},
      "on_false": {"type": "minecraft:model", "model": "cheloniculture:item/biome_sample"}}})

FLOORS = [("nursery_dry_floor", loose_floor("s"), floor("s"), VANILLA), ("nursery_wet_floor", loose_floor("w"), floor("w"), VANILLA)]
FLOORS += [(name, loose_floor(kind), floor(kind), {**VANILLA, **tex}) for name, (kind, tex) in REALM_FLOORS.items()]
for name, loose, formed, vanilla in FLOORS + [("nursery_frame", loose_frame, upper, VANILLA),
                            ("nursery_controller", loose_frame + [access_panel(0, 1)], upper + [access_panel(0, 0.45)], VANILLA)]:
    textures = {**NT, **PANEL} if name == "nursery_controller" else NT
    model(name, textures, loose, vanilla=vanilla)
    model(f"{name}_formed", textures, formed, vanilla=vanilla)
    climate_models(name, formed, vanilla)
    wet = name == "nursery_wet_floor"
    if wet:  # lava versions: the same models with lava for the water (the color provider leaves lava untinted)
        for m in (name, f"{name}_formed", f"{name}_climate"):
            write(f"models/block/{m}_lava.json", {"parent": NS + m, "textures": {"w": "minecraft:block/lava_still"}})
    lava = (lambda key, model: {f"{key},lava={l}": {**model, "model": model["model"] + ("_lava" if l == "true" else "")} for l in ("false", "true")}) \
        if wet else (lambda key, model: {key: model})
    variants = {}
    for corner in range(8):
        x, z = corner & 1, corner >> 2 & 1
        variants.update(lava(f"corner={corner},formed=false", {"model": NS + name}))
        variants.update(lava(f"corner={corner},formed=true,climate=false", {"model": NS + f"{name}_formed", "y": ROT[(x, z)]}))
        variants.update(climate_variants(name, corner, formed, ROT[(x, z)]))
    write(f"blockstates/{name}.json", {"variants": variants})
    item(name, name)
    if name == "nursery_wet_floor":
        write(f"items/{name}.json", {"model": {"type": "minecraft:model", "model": NS + name, "tints": [{"type": "minecraft:constant", "value": 4159204}]}})

# ---- tide gate frame: a block with a 6x6 socket cut 2px into the two faces along its axis, a pearl bead set into it ----
def uv(face, a, b):
    (x1, y1, z1), (x2, y2, z2) = a, b
    return {"north": [16 - x2, 16 - y2, 16 - x1, 16 - y1], "south": [x1, 16 - y2, x2, 16 - y1],
            "east": [16 - z2, 16 - y2, 16 - z1, 16 - y1], "west": [z1, 16 - y2, z2, 16 - y1],
            "up": [x1, z1, x2, z2], "down": [x1, 16 - z2, x2, 16 - z1]}[face]

def part(a, b, faces):
    """faces: {face: (texture, cullface or None)}; uvs follow the element so the textures line up across parts."""
    out = {}
    for f, (tex, cull) in faces.items():
        out[f] = {"texture": "#" + tex, "uv": uv(f, a, b), **({"cullface": cull} if cull else {})}
    return {"from": list(a), "to": list(b), "faces": out}

def tide_frame(pearled):
    side = lambda f: ("side", f)
    els = [part((0, 0, 2), (16, 16, 14), {"east": side("east"), "west": side("west"), "up": side("up"), "down": side("down"),
                                         "north": ("socket", None), "south": ("socket", None)})]
    for z1, z2, out in ((0, 2, "north"), (14, 16, "south")):
        face = {out: ("face", out)}
        els += [
            part((0, 11, z1), (16, 16, z2), {**face, "east": side("east"), "west": side("west"), "up": side("up"), "down": ("socket", None)}),
            part((0, 0, z1), (16, 5, z2), {**face, "east": side("east"), "west": side("west"), "down": side("down"), "up": ("socket", None)}),
            part((0, 5, z1), (5, 11, z2), {**face, "west": side("west"), "east": ("socket", None)}),
            part((11, 5, z1), (16, 11, z2), {**face, "east": side("east"), "west": ("socket", None)}),
        ]
    if pearled: els.append(part((6, 6, 1), (10, 10, 15), {f: ("pearl", None) for f in SIDES}))
    return els

for pearled in (False, True):
    name = "tide_gate_frame" + ("_pearled" if pearled else "")
    model(name, {"side": "tide_gate_frame_side", "face": "tide_gate_frame_face" + ("_pearled" if pearled else ""),
                 "socket": "tide_gate_frame_socket", "pearl": "tide_gate_pearl"}, tide_frame(pearled))
write("blockstates/tide_gate_frame.json", {"variants": {
    f"axis={a},pearled={str(p).lower()}": {"model": NS + "tide_gate_frame" + ("_pearled" if p else ""), **({"y": 90} if a == "x" else {})}
    for a in ("x", "z") for p in (False, True)}})
item("tide_gate_frame", "tide_gate_frame")

# ---- tide gate portal: a thin sheet; each block shows its quarter of one big swirl. The back faces are mirrored, so the
# swirl reads as one picture from either side (texture u runs with the gate's "along" axis on the south / west face).
for q in range(4):
    for name, a, b, front, back in (("ns", (0, 0, 7), (16, 16, 9), "south", "north"), ("ew", (7, 0, 0), (9, 16, 16), "west", "east")):
        model(f"tide_gate_portal_{name}_{q}", {"portal": f"tide_gate_portal_{q}"}, [{"from": list(a), "to": list(b), "shade": False, "faces": {
            front: {"texture": "#portal", "uv": [0, 0, 16, 16]}, back: {"texture": "#portal", "uv": [16, 0, 0, 16]}}}])
write("blockstates/tide_gate_portal.json", {"variants": {
    f"axis={axis},quadrant={q}": {"model": NS + f"tide_gate_portal_{name}_{q}"} for axis, name in (("x", "ns"), ("z", "ew")) for q in range(4)}})
