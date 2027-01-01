#!/usr/bin/env python3
"""Generate the Doglin's textures, one for each outfit (stdlib only), and a picture of it as the game shows it.

    python3 tools/gen_gunner_doglin.py                       writes textures/entity/doglin_<outfit>.png
    python3 tools/gen_gunner_doglin.py --preview doglin.png  ...and draws every outfit, from the front and behind, with guns in their hands

BOXES are those of client/DoglinModel: change both together. The outfits are nobody's: no flag, no writing, only a paw on the sleeve.
"""
import json, math, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_gunner_models as gun
from gen_gunner_models import beside, below, hashed, many, mul, move, png, rgb, shrink, size, turn

WIDE, HIGH = 128, 64
DEG = 180 / math.pi
# name: uv, corner, size, how much fatter, part it hangs on, outfits that have it
BOXES = {
    "skull": ((0, 0), (-4, -8, -4), (8, 8, 8), 0, "head", "012"),
    "muzzle": ((64, 0), (-2, -4, -8), (4, 3, 4), 0, "head", "012"),
    "jaw": ((64, 8), (-1.5, -1, -7), (3, 1, 3), 0, "head", "012"),
    "nose": ((76, 8), (-1, -4.6, -8.5), (2, 2, 1), 0, "head", "012"),
    "right_ear": ((80, 0), (-1.5, -5, -0.5), (3, 5, 1), 0, "right_ear", "012"),
    "left_ear": ((80, 0), (-1.5, -5, -0.5), (3, 5, 1), 0, "left_ear", "012"),
    "helmet": ((64, 16), (-4.5, -9, -4.5), (9, 4, 9), 0, "head", "0"),
    "band": ((32, 0), (-4, -8, -4), (8, 8, 8), 0.3, "head", "1"),
    "knot": ((106, 0), (-1, 0, 0), (2, 5, 1), 0, "knot", "1"),
    "beret": ((64, 44), (-5, -1.5, -5), (10, 2, 10), 0, "beret", "2"),
    "torso": ((16, 16), (-4, 0, -2), (8, 12, 4), 0, "body", "012"),
    "vest": ((0, 32), (-4, 0.6, -2), (8, 9, 4), 0.55, "body", "012"),
    "pouch_1": ((24, 32), (-3.4, 6, -3.7), (2, 3, 1), 0.1, "body", "012"),
    "pouch_2": ((24, 32), (-1, 6, -3.7), (2, 3, 1), 0.1, "body", "012"),
    "pouch_3": ((24, 32), (1.4, 6, -3.7), (2, 3, 1), 0.1, "body", "012"),
    "pack": ((32, 32), (-3, 1, 2.6), (6, 8, 3), 0, "body", "02"),
    "antenna": ((100, 0), (1.5, -8, 4), (1, 9, 1), -0.2, "body", "2"),
    "tail": ((90, 0), (-1, 0, -1), (2, 8, 2), 0, "tail", "012"),
    "right_arm": ((40, 16), (-3, -2, -2), (4, 12, 4), 0, "right_arm", "012"),
    "left_arm": ((40, 48), (-1, -2, -2), (4, 12, 4), 0, "left_arm", "012"),
    "right_leg": ((0, 16), (-2, 0, -2), (4, 12, 4), 0, "right_leg", "012"),
    "left_leg": ((0, 16), (-2, 0, -2), (4, 12, 4), 0, "left_leg", "012"),
    "right_boot": ((50, 32), (-2, 8, -2), (4, 4, 4), 0.3, "right_leg", "012"),
    "left_boot": ((50, 32), (-2, 8, -2), (4, 4, 4), 0.3, "left_leg", "012"),
}

OUTFITS = [  # grunt: a shepherd in olive; raider: a hound in khaki; sergeant: black and tan in gray
    dict(name="grunt", fur=0xB07C47, dark=0x3B2A1F, light=0xD9B27C, cloth=0x5C6339, blot=0x444A29, blot2=0x7A7A4C, vest=0x3A3F27, strap=0x6B6442, gear=0x4E5433, band=0x4E5433, boot=0x2E2620, patch=0x2C311C, paw=0xC9C49A, eye=0xF2C14A),
    dict(name="raider", fur=0xE2D8C6, dark=0x8A5530, light=0xF5EFE2, cloth=0xAE9868, blot=0x93804F, blot2=0xC2AE80, vest=0x5D4028, strap=0x8E6A42, gear=0x7A5836, band=0xA83A22, boot=0x4A3423, patch=0x5D4028, paw=0xE8D9AE, eye=0x8CC4E8),
    dict(name="sergeant", fur=0x2E2724, dark=0x1B1716, light=0xB06E3A, cloth=0x58626E, blot=0x434B56, blot2=0x737E8A, vest=0x24262B, strap=0x3C4048, gear=0x31343B, band=0x7C2432, boot=0x1C1C1F, patch=0x24262B, paw=0xB9C0C8, eye=0xF08A3C),
]


def tone(color, k): return tuple(max(0, min(255, round(c * k))) for c in rgb(color)[:3]) + (255,)
def noise(x, y, seed): return hashed(x, y, seed)


def faces_of(box):
    """Each texel of a box: face, x and y on the face, its place in the texture."""
    (u, v), _, (w, h, d) = BOXES[box][:3]
    for face, x0, y0, fw, fh in (("top", u + d, v, w, d), ("bottom", u + d + w, v, w, d), ("right", u, v + d, d, h), ("front", u + d, v + d, w, h), ("left", u + d + w, v + d, d, h), ("back", u + 2 * d + w, v + d, w, h)):
        for b in range(fh):
            for a in range(fw): yield face, a, b, x0 + a, y0 + b, fw, fh


def paint(o, seed):
    px = [[(0, 0, 0, 0)] * WIDE for _ in range(HIGH)]
    lit = {"top": 1.12, "front": 1, "back": .95, "left": .9, "right": .9, "bottom": .72}
    def fur(c, x, y, k=1): return tone(c, k * (.9 + .2 * noise(x, y // 2, seed)))
    def cloth(x, y, k=1):
        n = noise(x // 2 + 3, y // 2, seed + 7) * .7 + noise(x // 3, (y + x) // 3, seed + 8) * .3
        return tone(o["blot"] if n > .64 else o["blot2"] if n < .2 else o["cloth"], k * (.95 + .1 * noise(x, y, seed + 9)))
    def put(box, f):
        for face, a, b, x, y, w, h in faces_of(box):
            c = f(face, a, b, w, h, x, y, lit[face])
            if c: px[y][x] = c

    def skull(face, a, b, w, h, x, y, k):
        if face == "front":
            eye = {(1, 3): "eye", (2, 3): "dark", (5, 3): "dark", (6, 3): "eye"}.get((a, b))
            if eye: return tone(o["eye"] if eye == "eye" else 0x17110E, 1)
            if b == 2 and a in (1, 2, 5, 6): return tone(o["dark"], .75 if o["name"] != "raider" else .9)   # a frown
            if o["name"] == "raider": return fur(o["dark"] if a >= 5 and b < 6 else o["light"], x, y)       # a patch over one eye
            if o["name"] == "sergeant": return fur(o["light"] if b >= 6 or b == 4 and a in (1, 6) else o["fur"], x, y)
            return fur(o["dark"] if a in (3, 4) or b == 7 else o["fur"], x, y)
        if face in ("left", "right"):
            front = a if face == "left" else w - 1 - a      # 0 by the face
            if o["name"] == "raider": return fur(o["dark"] if 2 <= front <= 6 and 2 <= b <= 5 else o["fur"], x, y, k)
            if o["name"] == "sergeant": return fur(o["light"] if b >= 6 and front < 4 else o["fur"], x, y, k)
            return fur(o["dark"] if front > 5 else o["light"] if b >= 6 else o["fur"], x, y, k)
        if face == "top": return fur(o["dark"] if o["name"] != "raider" or a >= 4 else o["fur"], x, y, k)
        return fur(o["dark"] if face == "back" and o["name"] != "raider" else o["light"] if face == "bottom" else o["fur"], x, y, k)
    put("skull", skull)

    def muzzle(face, a, b, w, h, x, y, k):
        base = {"grunt": o["dark"], "raider": o["light"], "sergeant": o["light"]}[o["name"]]
        if face in ("left", "right") and b == 2: return tone(0x1E1513, 1) if a % 2 else tone(0xEFE6D2, 1)          # teeth
        if face == "front" and b == 2: return tone(0xEFE6D2, 1) if a in (0, 3) else tone(0x1E1513, 1)
        if face == "top" and o["name"] == "sergeant": return fur(o["fur"], x, y, k)
        return fur(base, x, y, k * (1.25 if o["name"] == "grunt" and face == "top" else 1))
    put("muzzle", muzzle)
    put("jaw", lambda face, a, b, w, h, x, y, k: tone(0xB4584E, .9) if face == "top" else fur({"grunt": o["dark"]}.get(o["name"], o["light"]), x, y, k * .85))
    put("nose", lambda face, a, b, w, h, x, y, k: tone(0x6A6262, 1) if face == "top" and a == 0 else tone(0x19130F, k))
    def ear(face, a, b, w, h, x, y, k):
        if b == 0 and a != 1 and face in ("front", "back"): return None     # a point
        if face in ("left", "right") and b == 0 or face == "top": return None
        if face == "front" and a == 1 and b: return tone(0xB98478, .95)
        return fur(o["dark"], x, y, k)
    put("right_ear", ear)

    def helmet(face, a, b, w, h, x, y, k):
        if face == "bottom": return None if 0 < a < w - 1 and 0 < b < h - 1 else tone(o["gear"], .5)
        if face == "top": return cloth(x, y, 1.15)
        if b == h - 1: return tone(o["gear"], .7 * k)
        if b == h - 2: return tone(o["strap"], 1.05 * k) if a % 3 else tone(o["strap"], .7 * k)
        return cloth(x, y, k * 1.05)
    put("helmet", helmet)
    def band(face, a, b, w, h, x, y, k):
        if face in ("top", "bottom") or b not in (1, 2): return None
        return tone(o["band"], k * (1.1 if b == 1 else .85) * (.92 + .16 * noise(x // 2, y, seed + 3)))
    put("band", band)
    put("knot", lambda face, a, b, w, h, x, y, k: None if b == h - 1 and a == 0 and face in ("front", "back") else tone(o["band"], k * (.8 + .06 * b)))
    def beret(face, a, b, w, h, x, y, k):
        if face in ("front", "back", "left", "right") and b == h - 1: return tone(0x17181B, k)
        if face == "front" and a in (2, 3) and b == 0: return tone(0xD8B858, 1)
        return tone(o["band"], k * (.92 + .16 * noise(x // 2, y // 2, seed + 4)))
    put("beret", beret)

    def torso(face, a, b, w, h, x, y, k):
        if b >= 10 and face not in ("top", "bottom"):
            if b == 10: return tone(0xC2A04C, 1) if face == "front" and a in (3, 4) else tone(o["boot"], k)
            return cloth(x, y, k * .85)
        if face == "front" and b < 2 and 2 <= a <= 5: return fur(o["light"], x, y)          # the ruff at its throat
        return cloth(x, y, k)
    put("torso", torso)
    def vest(face, a, b, w, h, x, y, k):
        if face == "top": return tone(o["vest"], 1.1) if a in (1, 2, 5, 6) else None
        if face == "bottom": return tone(o["vest"], .5)
        if face in ("left", "right") and b < 3: return None                                 # room for the arms
        if face == "front" and b == 0 and 2 <= a <= 5: return None
        if b in (3, 5) and face != "back": return tone(o["strap"], k * (.85 if a % 2 else 1.05))
        if face == "back" and b == 2: return tone(o["strap"], k)
        edge = b == h - 1 or face in ("front", "back") and a in (0, w - 1)
        if face == "front" and a in (1, 6) and b == 1: return tone(0xB8BCC2, 1)             # buckles
        return tone(o["vest"], k * (.75 if edge else 1.05) * (.94 + .12 * noise(x, y, seed + 5)))
    put("vest", vest)
    put("pouch_1", lambda face, a, b, w, h, x, y, k: tone(o["gear"], k * (1.3 if b == 0 or face == "top" else .9)) if not (face == "front" and b == 1 and a == 1) else tone(o["strap"], 1.35))
    def pack(face, a, b, w, h, x, y, k):
        if o["name"] == "grunt" and (face == "top" or b < 3 and face != "bottom"): return tone(0x8A7B55, k * (1.1 if (a + b) % 3 else .85))  # a bedroll
        if o["name"] == "sergeant" and face == "back" and 1 <= a <= 4 and b in (1, 2): return tone(0x8FE08A, 1) if a == 4 and b == 1 else tone(0x8D949E, .8 if a % 2 else 1)  # a radio
        if face == "back" and a in (1, 4): return tone(o["strap"], k)
        return tone(o["gear"], k * (.8 if b == h - 1 else 1) * (.94 + .12 * noise(x, y, seed + 6)))
    put("pack", pack)
    put("antenna", lambda face, a, b, w, h, x, y, k: tone(0xC23A30, 1.1) if b == 0 else tone(0x3A3D44, k))
    def tail(face, a, b, w, h, x, y, k):
        tip = b >= 6 and face not in ("top",)
        return fur({"grunt": o["dark"], "raider": o["light"], "sergeant": o["light"]}[o["name"]] if tip else o["dark"] if o["name"] == "grunt" and face == "back" else o["fur"], x, y, k)
    put("tail", tail)

    paw = [".pp.", "p..p", ".pp.", "pppp"]
    def arm(left):
        def f(face, a, b, w, h, x, y, k):
            if face == "bottom": return tone(0x2A1F1B, 1) if (a in (1, 2) and b in (1, 2)) else fur(o["fur"], x, y, .8)
            if face == "top": return cloth(x, y, 1.1)
            if b >= 10: return tone(0x1D1613, 1) if b == 11 and face == "front" and a % 2 == 0 else fur(o["dark"] if o["name"] != "raider" else o["fur"], x, y, k)
            if b >= 8: return fur(o["fur"], x, y, k)
            if b == 7: return tone(o["cloth"], .7 * k)                                      # the sleeves are rolled up
            if left and face == "left" and 1 <= b <= 5 and a < 4:
                return tone(o["paw"], 1) if b - 1 < 4 and paw[b - 1][a] == "p" else tone(o["patch"], 1)
            if not left and face == "right" and b in (2, 3): return tone(o["band"], k)
            return cloth(x, y, k)
        return f
    put("right_arm", arm(False))
    put("left_arm", arm(True))
    def leg(face, a, b, w, h, x, y, k):
        if b in (5, 6) and face == "front": return tone(o["gear"], 1.1 if b == 5 else .85)  # knee pads
        if b in (5,) and face != "top" and face != "bottom": return tone(o["strap"], k * .8)
        return cloth(x, y, k * .95)
    put("right_leg", leg)
    def boot(face, a, b, w, h, x, y, k):
        if face == "top": return None
        if b == h - 1 or face == "bottom": return tone(o["boot"], .55)
        if face == "front" and b in (0, 1) and a in (1, 2): return tone(0xA89878, .8 if (a + b) % 2 else 1)
        return tone(o["boot"], k * (1.35 if b == 0 else 1.1))
    put("right_boot", boot)
    return px


# ---- the picture ---------------------------------------------------------------------------------------------------------------------------

def parts(aim=True):
    """Where each part is, as setAngles leaves it: aiming level, or at ease."""
    at = lambda x, y, z, pitch=0., yaw=0., roll=0.: many(move(x, y, z), turn("z", roll * DEG), turn("y", yaw * DEG), turn("x", pitch * DEG))
    return {"head": at(0, 0, 0), "body": at(0, 0, 0), "right_ear": at(-3.6, -7, -0.5, 0, .2, -.35), "left_ear": at(3.6, -7, -0.5, 0, -.2, .35), "knot": at(3.2, -6, 4.2, .25, 0, -.3),
            "beret": at(0.7, -8, 0, 0, 0, .14), "tail": at(0, 10.5, 2, .75), "right_leg": at(-1.9, 12, 0, .25 if aim else 0), "left_leg": at(1.9, 12, 0, -.25 if aim else 0),
            "right_arm": at(-5, 2, 0, -math.pi / 2 + .1, -.3) if aim else at(-5, 2, 0, .1, 0, .06), "left_arm": at(5, 2, 0, -1.5, .6) if aim else at(5, 2, 0, -.1, 0, -.06)}


LIGHTS = [(0.2, -1, -0.7), (-0.2, -1, 0.7)]


def texels(tex, outfit, part, m, pic, project):
    """Each texel as a little square of its own."""
    for name, ((u, v), corner, dims, fat, on, who) in BOXES.items():
        if on != part or str(outfit) not in who: continue
        (x0, y0, z0), (w, h, d) = corner, dims
        sx, sy, sz = (w + 2 * fat) / w, (h + 2 * fat) / h, (d + 2 * fat) / d
        for face, a, b, tx, ty, fw, fh in faces_of(name):
            color = tex[ty][tx]
            if not color[3]: continue
            # the game's box: its front is toward -z, its top toward -y
            spot = {"front": lambda s, t: (s, t, 0), "back": lambda s, t: (w - s, t, d), "right": lambda s, t: (0, t, d - s), "left": lambda s, t: (w, t, s), "top": lambda s, t: (s, 0, d - t), "bottom": lambda s, t: (s, h, d - t)}[face]
            pts = [gun.at(m, (x0 - fat + p[0] * sx, y0 - fat + p[1] * sy, z0 - fat + p[2] * sz)) for p in (spot(a, b), spot(a, b + 1), spot(a + 1, b + 1), spot(a + 1, b))]
            light = {"top": 1, "front": .92, "back": .92, "left": .78, "right": .78, "bottom": .55}[face]
            pic.quad([project(p) for p in pts], [(0, 0)] * 4, color, light)


def view(outfit, tex, held, yaw, aim, w=300, h=460, back=(150, 176, 142, 255)):
    pic = gun.Picture(w * 2, h * 2, back)
    world = many(turn("x", 8), turn("y", yaw), size(-1, -1, 1), move(0, -.45, 0), size(1 / 16))
    project = gun.flat_view(w * 2, h * 2, 2.75)
    where = parts(aim)
    for part, m in where.items(): texels(tex, outfit, part, mul(world, m), pic, project)
    if aim:
        boxes, shown = gun.build(held)[0]
        m = many(world, where["right_arm"], size(16), turn("x", -90), turn("y", 180), move(1 / 16, .125, -.625), gun.transform(shown["thirdperson_righthand"]))
        gun.draw(pic, boxes, m, project)
    return shrink(pic.px, 2)


if __name__ == "__main__":
    made = [paint(o, 31 * (i + 1)) for i, o in enumerate(OUTFITS)]
    for o, px in zip(OUTFITS, made): png(gun.ASSETS / f"textures/entity/doglin_{o['name']}.png", px)
    print("wrote", len(made), "textures")
    if "--preview" in sys.argv:
        guns = ["ak_rifle", "shotgun", "light_machine_gun"]
        rows = [beside([view(i, px, guns[i], yaw, aim) for yaw, aim in ((180 - 18, True), (180 + 50, True), (40, False))]) for i, px in enumerate(made)]
        png(Path(sys.argv[sys.argv.index("--preview") + 1]), below(rows))
