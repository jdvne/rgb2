#!/usr/bin/env python3
"""Check what joins cables, tubes and dust to the Paratech blocks you can see into (stdlib only): python3 tools/check_paratech_joints.py

For each block, in each of its states, with every joint alone and with every two at once, and what is joined there in place:
- gap: the end of the cable or tube isn't backed by something solid all over, a part touches nothing, or a lead stops short of what it feeds
- flicker: two faces of different pictures in the same place, where they can be seen
- in the way: a joint where a moving part comes in any frame
"""
import copy
import itertools
import json
import gen_paratech_models as gen

FAR = {"up": ("down", 1, 16), "down": ("up", 1, -16), "north": ("south", 2, -16), "south": ("north", 2, 16), "west": ("east", 0, -16), "east": ("west", 0, 16)}
EPS = .01


def turned(boxes, times):
    """Boxes turned about the middle, north to east each time."""
    for _ in range(times):
        out = []
        for e in boxes:
            e = copy.deepcopy(e)
            (x1, y1, z1), (x2, y2, z2) = e["from"], e["to"]
            e["from"], e["to"] = [16 - z2, y1, x1], [16 - z1, y2, x2]
            e["faces"] = {{"north": "east", "east": "south", "south": "west", "west": "north"}.get(s, s): f for s, f in e["faces"].items()}
            out.append(e)
        boxes = out
    return boxes


def part(name, times=0):
    m = gen.MODELS[name]
    out = turned(m["elements"], times)
    out = copy.deepcopy(out)
    for e in out:
        e["part"] = name
        for f in e["faces"].values(): f["texture"] = m["textures"][f["texture"][1:]].removeprefix("paratech:block/"); f["turn"] = times if name.startswith("joint/") else 0
    return out


def joint(name, kind, side):
    if (kind, side) in gen.JOINTS[name]: return part(f"joint/{name}_{kind}_{side}")
    return part(f"joint/{name}_{kind}_north", ("north", "east", "south", "west").index(side)) if (kind, "north") in gen.JOINTS[name] and side in gen.LEVEL else None


def cut(tex): return tex in gen.art.ANIMATED or tex in gen.art.BLOCKS


def solid(e):
    if "solid" not in e: e["solid"] = whole_box(e)
    return e["solid"]


def whole_box(e):
    """A box with something on all its sides that hides what is in it; not a cutout sheet."""
    if any(b - a < .05 for a, b in zip(e["from"], e["to"])) or len(e["faces"]) < 4: return False
    return not any(holes(f["texture"]) and f["texture"].split("_port")[-1] != "" for f in e["faces"].values())


HOLES = {}
def holes(tex):
    if tex not in HOLES: HOLES[tex] = cut(tex) and any(len(there) < len(range(gen.FRAMES if tex in gen.art.ANIMATED else 1)) for there in gen.picture(tex).values()) or cut(tex) and len(gen.picture(tex)) < 256
    return HOLES[tex]


def inside(p, e, by=EPS): return all(a + by < c < b - by for a, c, b in zip(e["from"], p, e["to"]))


def look(e, side, p):
    """What a face shows at a point: its texture and where in it, or None if it's a hole in every frame."""
    f, (a, b) = e["faces"][side], (e["from"], e["to"])
    uv = f.get("uv") or gen.auto(side, a, b)
    x, y, z = ((c - lo) / (hi - lo) if hi > lo else .5 for lo, c, hi in zip(a, p, b))
    s, t = {"north": (1 - x, 1 - y), "south": (x, 1 - y), "west": (z, 1 - y), "east": (1 - z, 1 - y), "up": (x, z), "down": (x, 1 - z)}[side]
    if f.get("turn") and side in ("up", "down"): return f["texture"], None
    for _ in range(f.get("rotation", 0) // 90): s, t = t, 1 - s
    u, v = uv[0] + s * (uv[2] - uv[0]), uv[1] + t * (uv[3] - uv[1])
    if cut(f["texture"]) and (min(15, max(0, int(u))), min(15, max(0, int(v)))) not in gen.picture_of(f["texture"]): return None
    return f["texture"], (round(u, 2), round(v, 2))


def grid(lo, hi, step=1):
    n = max(1, round((hi - lo) / step))
    return [lo + (i + .5) * (hi - lo) / n for i in range(n)]


def flicker(some, others, everything):
    out, everything = set(), [e for e in everything if solid(e)]
    for e, o in itertools.product(some, others):
        if e is o or any(e["from"][k] > o["to"][k] + .01 or o["from"][k] > e["to"][k] + .01 for k in range(3)): continue
        for side in e["faces"].keys() & o["faces"].keys():
            axis, end = gen.AXIS[side]
            if abs((e["to"] if end else e["from"])[axis] - (o["to"] if end else o["from"])[axis]) > .004: continue
            i, j = [k for k in range(3) if k != axis]
            lo, hi = [max(e["from"][k], o["from"][k]) for k in range(3)], [min(e["to"][k], o["to"][k]) for k in range(3)]
            if hi[i] - lo[i] < .02 or hi[j] - lo[j] < .02: continue
            at = (e["to"] if end else e["from"])[axis]
            for a, b in itertools.product(grid(lo[i], hi[i]), grid(lo[j], hi[j])):
                p = [0, 0, 0]; p[axis] = at; p[i] = a; p[j] = b
                one, two = look(e, side, p), look(o, side, p)
                if not one or not two or one == two: continue
                p[axis] += .1 if end else -.1
                if any(inside(p, q) for q in everything): continue
                out.add(f"flicker: {e['part']} {one[0]} {e['from']}..{e['to']} and {o['part']} {two[0]} {o['from']}..{o['to']} on the {side} side")
                break
    return out


def touch(a, b):
    """Whether two boxes share more than an edge."""
    size = [min(q, s) - max(p, r) for p, q, r, s in zip(a["from"], a["to"], b["from"], b["to"])]
    return min(size) > -.03 and sorted(size)[1] > .2


def moving(base):
    """Points on every part that moves: wherever a pixel is there in only some frames, and what is extruded with it."""
    out = []
    for e in base:
        for side, f in e["faces"].items():
            if f["texture"] not in gen.art.ANIMATED or not holes(f["texture"]): continue
            axis = gen.AXIS[side][0]
            i, j = [k for k in range(3) if k != axis]
            for a, b in itertools.product(grid(e["from"][i], e["to"][i]), grid(e["from"][j], e["to"][j])):
                p = [0, 0, 0]; p[axis] = (e["to"] if gen.AXIS[side][1] else e["from"])[axis]; p[i] = a; p[j] = b
                if look(e, side, p): out.append((tuple(p), f["texture"]))
    return list(dict.fromkeys(out))


def neighbor(kind, side):
    """The end of what is joined there: a cable's arm, a tube's end; dust is a sheet at the foot."""
    if kind == "dust": return []
    a, b = {"cable": ((6, 6, -6), (10, 10, 0)), "tube": ((4, 4, -2), (12, 12, 0))}[kind]
    a, b = gen.aim(side, a, b)
    e = gen.box(a, b, "x")
    for f in e["faces"].values(): f["texture"] = kind
    return [e | {"part": "the " + kind}]


def backed(kind, side, everything):
    """Whether all of the end of a cable or tube lies on something."""
    lo, hi = {"cable": (6, 10), "tube": (4, 12)}[kind]
    for u, v in itertools.product(grid(lo, hi), grid(lo, hi)):
        p = gen.AIM[side](u, v, .05)
        if not any(solid(e) and all(a <= c <= b for a, c, b in zip(e["from"], p, e["to"])) for e in everything): return False
    return True


# Flames that only lick at a lid or a plate, and light that shines into one.
FLAMES = ("thaumaturgy_experiment_2_blaze", "thaumaturgy_experiment_2_blaze_on", "reconstitution_light")


def check(name, model):
    base, out = part(model), set()
    swept = moving(base)
    all_joints = {}
    for kind, side in itertools.product(("cable", "tube", "dust"), gen.SIDES):
        if j := joint(name, kind, side): all_joints[kind, side] = j
    for (kind, side), boxes in all_joints.items():
        at = f"{model}, {kind} on the {side}: "
        whole = base + boxes + neighbor(kind, side)
        if kind != "dust" and not backed(kind, side, base + boxes): out.add(at + "gap at the end of the " + kind)
        for e in boxes:
            if solid(e) and not any(touch(e, o) for o in whole if o is not e): out.add(at + f"gap round {e['from']}..{e['to']}")
        # what is inside: from the socket on, through the joint's own boxes (and a solid part between two of them), to a part of the block that isn't its frame
        reach, todo = [], [e for e in boxes if any(("_port" in f["texture"] or "copper" in f["texture"]) for f in e["faces"].values())]
        while todo:
            e = todo.pop()
            reach.append(e)
            todo += [o for o in boxes if o not in reach and o not in todo and (touch(e, o) or any(solid(b) and touch(e, b) and touch(b, o) for b in base))]
        for e in boxes:
            if e not in reach: out.add(at + f"gap before {e['from']}..{e['to']}")
        leads = [e for e in boxes if any(f["texture"] in ("electronum_winding", "electronum_hoop", "port_pipe") for f in e["faces"].values())]
        feeds = [e for e in base if not any(f["texture"].endswith("_frame") for f in e["faces"].values())]
        if leads and not any(touch(e, o) for e in leads for o in feeds): out.add(at + "gap between its lead and the inside")
        out |= {at + f for f in flicker(boxes, whole, whole)}
        for p, tex in swept:
            if tex in FLAMES: continue
            for e in boxes:
                if inside(p, e, .06): out.add(at + f"in the way of {tex}: {e['from']}..{e['to']}"); break
    for (a, one), (b, two) in itertools.combinations(all_joints.items(), 2):
        if a[1] != b[1]: out |= {f"{model}, {a[0]} {a[1]} with {b[0]} {b[1]}: " + f for f in flicker(one, two, base + one + two)}
    return out


def main():
    seen = {}
    gen.picture_of = lambda tex: seen.setdefault(tex, gen.picture(tex))
    problems = set()
    for name in gen.JOINTS:
        for model in gen.MODELS:
            if model in (name, *(name + end for end in ("_on", "_working", "_dormant", "_source", "_formed", "_charged"))): problems |= check(name, model)
    print("\n".join(sorted(problems)))
    print(f"{len(gen.JOINTS)} blocks: {'nothing wrong' if not problems else str(len(problems)) + ' things to look at'}")
    return bool(problems)


if __name__ == "__main__": raise SystemExit(main())
