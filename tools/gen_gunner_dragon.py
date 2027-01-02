#!/usr/bin/env python3
"""The texture of the Ender Dragon's miniguns (stdlib only). Its boxes are read out of client/DragonGunView.java, and where they stand out of dragon/DragonGuns.java.

    python3 tools/gen_gunner_dragon.py [--preview dragon.png]
"""
import math, re, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_gunner_models import ASSETS, ROOT, TILES, Picture, at, beside, below, flat_view, many, move, mul, png, size
from gunner_holders_sheet import DEG, constants, cuboid, part, texture

SOURCE = (ROOT / "mods/gunner/src/main/java/org/devines/gunner/client/DragonGunView.java").read_text()
WHERE = "../dragon/DragonGuns"
NUMBER = r"(-?[\d.]+)f?"
DARK = {"mount": "steel", "turret": "steel", "gun": "steel", "barrels": "steel_light"}
MATERIALS = {(0, 0): "steel", (30, 0): "steel_light", (0, 9): "steel_light", (44, 0): "steel", (0, 14): "polymer", (38, 14): "olive", (44, 26): "brass", (44, 33): "steel", (0, 33): "steel_light"}


def parts():
    """name -> [(u, v, x, y, z, w, h, d)]"""
    out = {}
    for name, body in re.findall(r'addChild\("(\w+)", ModelPartBuilder\.create\(\)(.*?), ModelTransform', SOURCE, re.S):
        out[name] = [tuple(float(n) for n in found) for found in re.findall(rf"\.uv\((\d+), (\d+)\)\.cuboid\({', '.join([NUMBER] * 6)}\)", body)]
    return out


PARTS = parts()


def paint():
    px = [[(0, 0, 0, 0)] * 64 for _ in range(64)]
    for boxes in PARTS.values():
        for u, v, x, y, z, w, h, d in boxes:
            u, v, w, h, d = (int(n) for n in (u, v, w, h, d))
            tile = TILES[MATERIALS[u, v]]
            faces = {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + d + w + d, v + d, w, h)}
            for name, (fu, fv, fw, fh) in faces.items():
                assert fu + fw <= 64 and fv + fh <= 64, (u, v, name)
                for j in range(fh):
                    for i in range(fw):
                        k = {"up": 1.12, "down": 0.7}.get(name, 1)
                        if min(fw, fh) > 2 and (i in (0, fw - 1) or j in (0, fh - 1)): k *= 0.78                      # seams
                        if min(fw, fh) > 4 and (i in (1, fw - 2)) and (j in (1, fh - 2)): k *= 1.5                    # bolts
                        px[fv + j][fu + i] = (*(min(255, int(c * k)) for c in tile[j % 16][i % 16][:3]), 255)
            if (u, v) == (38, 14):                                                                                    # a purple stripe round the drum: the dragon's own
                for i in range(2 * (d + w)): px[v + d + 3][u + i] = (150, 60, 190, 255) if i % 4 else (200, 110, 235, 255)
            if (u, v) == (0, 33):                                                                                     # dark ends
                px[v + d][u + d] = (18, 18, 20, 255)
                for f in (0, 1, 2, 3):
                    for q in range(3): px[v + d][[q, d + w + d - 1 - q, d - 1 - q, d + w + q][f]] = (52, 52, 58, 255)
    return px


def dragon(pic, m, view, yaws=(0, 0), pitches=(0, 0), wing=0.3, spin=0.3, armed=True):
    t, gun_t, c = texture("enderdragon/dragon", (40, 38, 44, 255)), paint(), constants(WHERE)
    f = wing * math.tau
    g = math.sin(f - 1) + 1
    g = (g * g + g * 2) * .05
    root = many(m, part(0, (g - 2) * 16, -48, g * 2 / DEG))
    head = mul(root, part(0, 20, -62))
    for u, v, *b in ((176, 44, -6, -1, -24, 12, 5, 16), (112, 30, -8, -8, -10, 16, 16, 16), (0, 0, -5, -12, -4, 2, 4, 6), (0, 0, 3, -12, -4, 2, 4, 6)): cuboid(pic, t, head, view, u, v, *b)
    cuboid(pic, t, mul(head, part(0, 4, -8, .2)), view, 176, 65, -6, 0, -16, 12, 4, 16)
    for i in range(17):
        bone = mul(root, part(0, 20, -12 - i * 10) if i < 5 else part(0, 10, 60 + (i - 5) * 10, 0, math.pi))
        cuboid(pic, t, bone, view, 192, 104, -5, -5, -5, 10, 10, 10)
        cuboid(pic, t, bone, view, 48, 0, -1, -9, -3, 2, 4, 6)
    body = mul(root, part(0, 3, 8))
    cuboid(pic, t, body, view, 0, 0, -12, 1, -16, 24, 24, 64)
    for z in (-10, 10, 30): cuboid(pic, t, body, view, 220, 53, -1, -5, z, 2, 6, 12)
    for s in (1, -1):
        roll = -(math.sin(f) + .125) * .8
        w = mul(body, part(s * 12, 2, -6, .125 - math.cos(f) * .2, -s * .25, s * roll))
        tip = mul(w, part(s * 56, 0, 0, 0, 0, s * (math.sin(f + 2) + .5) * .75))
        x = 0 if s > 0 else -56
        cuboid(pic, t, w, view, 112, 88, x, -4, -4, 56, 8, 8, mirror=s > 0)
        cuboid(pic, t, w, view, -56, 88, x, 0, 2, 56, 0, 56, mirror=s > 0)
        cuboid(pic, t, tip, view, 112, 136, x, -2, -2, 56, 4, 4, mirror=s > 0)
        cuboid(pic, t, tip, view, -56, 144, x, 0, 2, 56, 0, 56, mirror=s > 0)
        for at_, q, sizes in (((12, 17, -6), 1.3, ((112, 104, -4, -4, -4, 8, 24, 8),)), ((16, 13, 34), 1.0, ((0, 0, -8, -4, -8, 16, 32, 16),))):
            leg = mul(body, part(s * at_[0], at_[1], at_[2], q))
            for b in sizes: cuboid(pic, t, leg, view, *b)
    if not armed: return
    for i, s in enumerate((1, -1)):
        mount = many(body, move(s * c["SIDE"], 1, c["ALONG"]), size(c["SCALE"]))
        turret = mul(mount, part(0, 0, 0, 0, yaws[i]))
        gun = mul(turret, part(0, -8, 0, pitches[i]))
        where = {"mount": mount, "turret": turret, "gun": gun, "barrels": mul(gun, part(0, 0, -6, 0, 0, spin))}
        for name, boxes in PARTS.items():
            for u, v, *b in boxes: cuboid(pic, gun_t, where[name], view, int(u), int(v), *b)


def scene(from_side, from_above, blocks, center, w=460, h=340, **how):
    pic = Picture(w, h, (120, 112, 140, 255))
    world = many(move(0, 0, -30), part(0, 0, 0, from_above), part(0, 0, 0, 0, from_side), move(*(-c for c in center)), move(0, 0, 1), size(-1, -1, 1), move(0, -1.501, 0), size(1 / 16))
    dragon(pic, world, flat_view(w, h, blocks), **how)
    return pic.px


def preview(path):
    aim = dict(yaws=(-.9, -.5), pitches=(.5, .45))
    png(path, below([beside([scene(2.5, .35, 13, (0, 2.5, -3)), scene(math.pi, .15, 8, (0, 3, -3)), scene(math.pi / 2, .1, 8, (0, 3, -2.5))]),
                     beside([scene(2.5, .35, 5, (0, 4, -2.5), **aim), scene(.6, .6, 6, (0, 4, -2), **aim), scene(2.2, -.35, 9, (0, 3, -2.5), wing=.05, **aim)])]))


if __name__ == "__main__":
    png(ASSETS / "textures/entity/dragon_gun.png", paint())
    if "--preview" in sys.argv: preview(Path(sys.argv[sys.argv.index("--preview") + 1]))
