#!/usr/bin/env python3
"""Pictures of those who hold a gun without being shaped like a player: pillager, vex, allay and golems (stdlib only).

    python3 tools/gunner_holders_sheet.py <dir> [who...]

The bodies are vanilla's models, posed as their classes and mixin/client/HolderPoseMixin pose them. The numbers of the poses are read out of client/Holders.java, so these pictures show what the
game will. Vanilla's own textures are used if Loom has unpacked the game (any build does that).
"""
import math, re, struct, sys, zipfile, zlib
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_gunner_models import ROOT, GUNS, Picture, at, beside, below, build, cross, draw, flat_view, many, move, mul, png, size, sub, transform, turn

JAVA = ROOT / "mods/gunner/src/main/java/org/devines/gunner/client"
DEG = 180 / math.pi


def constants(name):
    """The float constants of a class."""
    out = {}
    for line in re.findall(r"static final float ([^;]+);", (JAVA / f"{name}.java").read_text()):
        for k, v in re.findall(r"(\w+) = (-?[\d.]+)f?", line): out[k] = float(v)
    return out


def jar():
    for root in (ROOT, *ROOT.parents):
        found = sorted(root.glob(".gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged*/*/*v2.jar"))
        if found: return zipfile.ZipFile(found[-1])


JAR = jar()


def texture(path, fallback):
    try: data = JAR.read(f"assets/minecraft/textures/entity/{path}.png")
    except (AttributeError, KeyError): return [[fallback] * 256 for _ in range(256)]
    return decode(data)


def decode(data):
    """Any PNG of 8 bits or fewer, as rows of RGBA."""
    i, raw, palette, alpha = 8, b"", None, b""
    while i < len(data):
        n, kind = struct.unpack(">I4s", data[i:i + 8])
        body = data[i + 8:i + 8 + n]
        if kind == b"IHDR": w, h, depth, color = struct.unpack(">IIBB", body[:10])
        elif kind == b"PLTE": palette = [tuple(body[k:k + 3]) for k in range(0, n, 3)]
        elif kind == b"tRNS": alpha = body
        elif kind == b"IDAT": raw += body
        i += n + 12
    raw, each = zlib.decompress(raw), {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[color]
    step, line = max(1, each * depth // 8), (w * each * depth + 7) // 8
    rows, before, p = [], bytearray(line), 0
    for _ in range(h):
        how, now = raw[p], bytearray(raw[p + 1:p + 1 + line])
        p += line + 1
        for x in range(line):
            a, b, c = now[x - step] if x >= step else 0, before[x], before[x - step] if x >= step else 0
            if how == 1: now[x] = now[x] + a & 255
            elif how == 2: now[x] = now[x] + b & 255
            elif how == 3: now[x] = now[x] + (a + b) // 2 & 255
            elif how == 4:
                q = a + b - c
                now[x] = now[x] + min((a, b, c), key=lambda k: abs(q - k)) & 255
        before = now
        values = [now[x * depth // 8] >> (8 - depth - x * depth % 8) & (1 << depth) - 1 for x in range(w * each)]
        row = []
        for x in range(w):
            v = values[x * each:(x + 1) * each]
            if color == 3: row.append((*palette[v[0]], alpha[v[0]] if v[0] < len(alpha) else 255))
            elif color in (0, 4):
                g = v[0] * 255 // ((1 << depth) - 1)
                row.append((g, g, g, v[1] if color == 4 else 255))
            else: row.append((*v[:3], v[3] if color == 6 else 255))
        rows.append(row)
    return rows


LIGHTS = [(0.2, 1, 0.7), (-0.2, 1, -0.7)]


def cuboid(pic, tex, m, view, u, v, x, y, z, w, h, d, grow=0, scale=1, mirror=False):
    """ModelPart.Cuboid, its faces laid out on the texture as there."""
    x0, y0, z0, x1, y1, z1 = x - grow, y - grow, z - grow, x + w + grow, y + h + grow, z + d + grow
    if mirror: x0, x1 = x1, x0
    c = [(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)]
    j, k, l, mm, n, o, p, q, r = u, u + d, u + d + w, u + d + w + w, u + d + w + d, u + d + w + d + w, v, v + d, v + d + h
    for corners, (u1, v1, u2, v2) in (((5, 4, 0, 1), (k, p, l, q)), ((2, 3, 7, 6), (l, q, mm, p)), ((0, 4, 7, 3), (j, q, k, r)), ((1, 0, 3, 2), (k, q, l, r)), ((5, 1, 2, 6), (l, q, n, r)), ((4, 5, 6, 7), (n, q, o, r))):
        pts = [at(m, c[i]) for i in corners]
        nrm = cross(sub(pts[1], pts[0]), sub(pts[2], pts[0]))
        length = math.sqrt(sum(a * a for a in nrm))
        if length < 1e-9: continue
        light = min(1, 0.4 + 0.6 * sum(max(0, abs(sum(a / length * b for a, b in zip(nrm, s))) if grow is None else -sum(a / length * b for a, b in zip(nrm, s)) * (-1 if mirror else 1)) / 1.24 for s in LIGHTS))
        pic.quad([view(p_) for p_ in pts], [(a * scale, b * scale) for a, b in ((u2, v1), (u1, v1), (u1, v2), (u2, v2))], tex, light)


def part(x, y, z, pitch=0, yaw=0, roll=0):
    """ModelPart.rotate: radians, in pixels."""
    return many(move(x, y, z), turn("z", roll * DEG), turn("y", yaw * DEG), turn("x", pitch * DEG))


def item(gun): return build(gun)[0]


def held(pic, view, hand, gun, left=False):
    """HeldItemFeatureRenderer, after setArmAngle: hand takes pixels."""
    boxes, shown = item(gun)
    draw(pic, boxes, many(hand, size(16), turn("x", -90), turn("y", 180), move((-1 if left else 1) / 16, .125, -.625), transform(shown["thirdperson_righthand"], left)), view)


def carried(pic, view, parent, gun, x, y, z, yaw, pitch, scale):
    """client/Holders.place: the grip at a spot of the model (pixels), the gun pointing that way, whatever the arm does."""
    boxes, shown = item(gun)
    draw(pic, boxes, many(parent, move(x, y, z), turn("y", yaw * DEG), turn("x", pitch * DEG - 90), size(scale), size(16), move(1 / 16, -.606, .0375), turn("x", -90), turn("y", 180), move(1 / 16, .125, -.625), transform(shown["thirdperson_righthand"])), view)


def hold(head_yaw, head_pitch): return (-math.pi / 2 + head_pitch + .1, -.3 + head_yaw), (-1.5 + head_pitch, .6 + head_yaw)


def pillager(pic, m, view, gun, yaw, pitch):
    t = texture("illager/pillager", (90, 90, 90, 255))
    head = mul(m, part(0, 0, 0, pitch, yaw))
    cuboid(pic, t, head, view, 0, 0, -4, -10, -4, 8, 10, 8)
    cuboid(pic, t, mul(head, part(0, -2, 0)), view, 24, 0, -1, -1, -6, 2, 4, 2)
    cuboid(pic, t, m, view, 16, 20, -4, 0, -3, 8, 12, 6)
    cuboid(pic, t, m, view, 0, 38, -4, 0, -3, 8, 20, 6, .5)
    cuboid(pic, t, mul(m, part(-2, 12, 0)), view, 0, 22, -2, 0, -2, 4, 12, 4)
    cuboid(pic, t, mul(m, part(2, 12, 0)), view, 0, 22, -2, 0, -2, 4, 12, 4, mirror=True)
    (rp, ry), (lp, ly) = hold(yaw, pitch)
    right = mul(m, part(-5, 2, 0, rp, ry))
    cuboid(pic, t, right, view, 40, 46, -3, -2, -2, 4, 12, 4)
    cuboid(pic, t, mul(m, part(5, 2, 0, lp, ly)), view, 40, 46, -1, -2, -2, 4, 12, 4, mirror=True)
    held(pic, view, right, gun)


def vex(pic, m, view, gun, yaw, pitch):
    t, root = texture("illager/vex", (150, 170, 190, 255)), mul(m, part(0, -2.5, 0))
    cuboid(pic, t, mul(root, part(0, 20, 0, pitch, yaw)), view, 0, 0, -2.5, -5, -2.5, 5, 5, 5)
    lean = math.pi / 20
    body = mul(root, part(0, 20, 0, lean, yaw))
    cuboid(pic, t, body, view, 0, 10, -1.5, 0, -1, 3, 4, 2)
    cuboid(pic, t, body, view, 0, 16, -1.5, 1, -1, 3, 5, 2, -.2)
    (rp, ry), (lp, ly) = hold(0, pitch - lean)
    right = mul(body, part(-1.75, .25, 0, rp, ry))
    cuboid(pic, t, right, view, 23, 0, -1.25, -.5, -1, 2, 4, 2, -.1)
    cuboid(pic, t, mul(body, part(1.75, .25, 0, lp, ly)), view, 23, 6, -.75, -.5, -1, 2, 4, 2, -.1)
    for s in (1, -1): cuboid(pic, t, mul(body, part(s * .5, 1, 1, .47, s * 1.1, -s * .47)), view, 16, 14, 0, 0, 0, 0, 5, 8)
    held(pic, view, many(right, size(.55), move(.75, -2.5, 1.25)), gun)


def allay(pic, m, view, gun, yaw, pitch):
    c = constants("Holders")
    t, root = texture("allay/allay", (90, 200, 255, 255)), mul(m, part(0, 23.5, 0))
    cuboid(pic, t, mul(root, part(0, -3.99, 0, pitch, yaw)), view, 0, 0, -2.5, -5, -2.5, 5, 5, 5)
    body = mul(root, part(0, -4, 0, 0, yaw))
    cuboid(pic, t, body, view, 0, 10, -1.5, 0, -1, 3, 4, 2)
    cuboid(pic, t, body, view, 0, 16, -1.5, 0, -1, 3, 5, 2, -.2)
    p = -math.pi / 2 + pitch
    cuboid(pic, t, mul(body, part(-1.75, .5, 0, p, -c["ALLAY_IN"])), view, 23, 0, -.75, -.5, -1, 1, 4, 2, -.01)
    cuboid(pic, t, mul(body, part(1.75, .5, 0, p, c["ALLAY_IN"])), view, 23, 6, -.25, -.5, -1, 1, 4, 2, -.01)
    for s in (1, -1): cuboid(pic, t, mul(body, part(s * .5, 0, .6, .436, s * math.pi / 4)), view, 16, 14, 0, 1, 0, 0, 5, 8)
    held(pic, view, many(body, move(0, 1, 3), turn("x", p * DEG), size(.7), move(1, 0, 0)), gun)


def iron_golem(pic, m, view, gun, yaw, pitch):
    c = constants("Holders")
    t = texture("iron_golem/iron_golem", (200, 200, 195, 255))
    head = mul(m, part(0, -7, -2, pitch, yaw))
    cuboid(pic, t, head, view, 0, 0, -4, -12, -5.5, 8, 10, 8)
    cuboid(pic, t, head, view, 24, 0, -1, -5, -7.5, 2, 4, 2)
    cuboid(pic, t, mul(m, part(0, -7, 0)), view, 0, 40, -9, -2, -6, 18, 12, 11)
    cuboid(pic, t, mul(m, part(0, -7, 0)), view, 0, 70, -4.5, 10, -3, 9, 5, 6, .5)
    cuboid(pic, t, mul(m, part(-4, 11, 0)), view, 37, 0, -3.5, -3, -3, 6, 16, 5)
    cuboid(pic, t, mul(m, part(5, 11, 0)), view, 60, 0, -3.5, -3, -3, 6, 16, 5, mirror=True)
    right = part(0, -7, 0, c["GOLEM_RIGHT"] + pitch, yaw)
    cuboid(pic, t, mul(m, right), view, 60, 21, -13, -2.5, -3, 4, 30, 6)
    cuboid(pic, t, mul(m, part(0, -7, 0)), view, 60, 58, 9, -2.5, -3, 4, 30, 6)
    x, y, z = at(right, (c["GOLEM_HAND_X"], c["GOLEM_HAND_Y"], c["GOLEM_HAND_Z"]))
    carried(pic, view, m, gun, x, y, z, yaw, pitch, c["GOLEM_SCALE"])


def snow_golem(pic, m, view, gun, yaw, pitch):
    c = constants("Holders")
    t = texture("snow_golem", (240, 240, 240, 255))
    cuboid(pic, t, mul(m, part(0, 4, 0, pitch, yaw)), view, 0, 0, -4, -8, -4, 8, 8, 8, -.5)
    cuboid(pic, t, mul(m, part(0, 13, 0, 0, yaw * .25)), view, 0, 16, -5, -10, -5, 10, 10, 10, -.5)
    cuboid(pic, t, mul(m, part(0, 24, 0)), view, 0, 36, -6, -12, -6, 12, 12, 12, -.5)
    chest = part(0, 0, 0, 0, yaw)
    right = mul(chest, part(-c["SNOW_ARM_X"], 6, 0, 0, math.pi / 2 - c["SNOW_RIGHT_IN"], -c["SNOW_DROOP"]))
    cuboid(pic, t, mul(m, right), view, 32, 0, -1, 0, -1, 12, 2, 2, -.5)
    cuboid(pic, t, many(m, chest, part(c["SNOW_ARM_X"], 6, 0, 0, math.pi / 2 + c["SNOW_LEFT_IN"], c["SNOW_DROOP"])), view, 32, 0, -1, 0, -1, 12, 2, 2, -.5)
    x, y, z = at(right, (c["SNOW_HAND"], 1, 0))
    carried(pic, view, m, gun, x, y, z, yaw, pitch, c["SNOW_SCALE"])


WHO = {"pillager": (pillager, 2.5, ("assault_rifle", "hunting_rifle", "clip_shotgun")), "vex": (vex, 1.3, ("pistol", "revolver")), "allay": (allay, 1.5, ("pistol", "submachine_gun", "sniper_rifle")),
       "iron_golem": (iron_golem, 3.6, ("shotgun", "clip_shotgun", "judge_shotgun")), "snow_golem": (snow_golem, 2.3, ("submachine_gun",))}


def scene(who, gun, seen_from, yaw=0, pitch=0, w=300, h=300):
    body, tall, _ = WHO[who]
    pic = Picture(w, h, (150, 180, 140, 255))
    world = many(move(0, -tall / 2 + .15, -2), turn("y", seen_from), size(-1, -1, 1), move(0, -1.501, 0), size(1 / 16))
    body(pic, world, flat_view(w, h, tall), gun, yaw, pitch)
    return pic.px


if __name__ == "__main__":
    where = Path(sys.argv[1])
    for who in sys.argv[2:] or WHO:
        rows = [beside([scene(who, gun, a) for a in (150, 90, 215)] + [scene(who, gun, 90, 0, .5), scene(who, gun, 180, .6, 0)]) for gun in WHO[who][2]]
        png(where / f"{who}.png", below(rows))
        print("drew", where / f"{who}.png")
