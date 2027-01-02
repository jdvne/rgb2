#!/usr/bin/env python3
"""Generate the textures of what Gunner has to wear: the Bulletproof Vest, SWAT Gear, the Bomb Suit and the Ammunition Satchel, worn and as items. Stdlib only.

    python3 tools/gen_gunner_armor.py [--preview build/armor.png]

Vest and SWAT Gear are laid out as vanilla's armor is. The Bomb Suit and the satchel have models of their own, client/BombSuitRenderer
and client/SatchelRenderer: BOXES and SATCHEL here must match those.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_gunner_models import beside, below, grow, hashed, png

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "mods/gunner/src/main/resources/assets/gunner/textures"
CLEAR = (0, 0, 0, 0)
NAVY, BLACK, VEST, STRAP, OLIVE, PAD, STEEL, GLASS, WHITE, TAN = (0x2B3550, 0x24262C, 0x3B4048, 0x23262B, 0x5A6540, 0x3E472C, 0x8A929E, 0x3E6C8E, 0xD8DCE2, 0x8C7A55)


def tone(h, k, x=0, y=0, grain=.12):
    k *= 1 - grain / 2 + grain * hashed(x, y, 77)
    return (*(min(255, max(0, round((h >> s & 255) * k))) for s in (16, 8, 0)), 255)


def unfold(u, v, w, h, d):
    """Where each face of a box is in the texture: (x, y, wide, high). Right is the wearer's own right."""
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


class Sheet:
    def __init__(self, w, h): self.w, self.h, self.rows = w, h, [[CLEAR] * w for _ in range(h)]

    def box(self, where, paint):
        """{@code paint(face, a, b, wide, high)}: a from the left and b from the top of a face, as one looks at it. None leaves it out."""
        light = {"top": 1.18, "bottom": .6, "front": 1.05, "back": .94, "left": .88, "right": .96}
        for face, (x, y, w, h) in unfold(*where).items():
            for b in range(h):
                for a in range(w):
                    c = paint(face, a, b, w, h)
                    if c: self.rows[y + b][x + a] = tone(c[0], c[1] * light[face], x + a, y + b)
        return self


HEAD, HAT, BODY, ARM, LEG = (0, 0, 8, 8, 8), (32, 0, 8, 8, 8), (16, 16, 8, 12, 4), (40, 16, 4, 12, 4), (0, 16, 4, 12, 4)
SIDES = ("left", "right")


def carrier(color, back_word=False):
    """A vest: plates front and back, straps over the shoulders and round the sides, pouches low on the front."""
    def paint(face, a, b, w, h):
        if face == "bottom": return None
        if face == "top": return (STRAP, 1.1) if a in (1, 2, 5, 6) else None
        if b > 10: return None
        if face in SIDES: return None if b < 3 else (STRAP, 1.25 if b in (4, 8) else .8) if b in (4, 5, 8, 9) else (color, .7)
        if b < 2: return (STRAP, 1.1) if a in (1, 2, 5, 6) else (color, .9) if b == 1 and face == "back" else None
        if b == 10: return (STRAP, 1)
        if face == "front":
            if b in (7, 8, 9): return (color, .62) if a in (2, 5) and b < 9 or b == 9 else (color, 1.5 if b == 7 else 1.15)   # pouches
            if b == 6: return (STRAP, 1.15)
            if back_word and b == 3 and a in (4, 5, 6): return (WHITE, .95)                                                      # a name tape
            return (color, 1.25 if b == 2 else .78 if a in (0, 7) else 1)
        if back_word and b in (4, 5) and 0 < a < 7: return (WHITE, .98 if (a + b) % 2 else .7)
        return (color, 1.25 if b == 2 else .7 if b == 7 or a in (0, 7) else 1)
    return paint


def vest(): return Sheet(64, 32).box(BODY, carrier(VEST))


def swat():
    s = Sheet(64, 32)
    def helmet(face, a, b, w, h):
        if face == "bottom": return None
        if face == "top": return (BLACK, 1.35 if a in (3, 4) else 1.1)
        if face == "front": return (BLACK, 1.3 if b == 0 else 1) if b < 2 else (STEEL, .7) if b == 2 else (STRAP, 1) if a in (0, 7) and b < 8 else None
        if face == "back": return (BLACK, .8 if b == 6 else 1) if b < 7 else None
        front = a if face == "left" else w - 1 - a      # pixels from the face
        if b < 5: return (BLACK, .75 if b == 4 else 1.05)
        return (STRAP, 1.3 if b == 5 else .9) if 2 <= front <= 5 and b < 7 else (STRAP, .8) if front == 1 else None     # ear cover, chin strap
    def visor(face, a, b, w, h):
        if face in SIDES:
            front = a if face == "left" else w - 1 - a
            return (STEEL, .8) if b == 2 and front < 4 else (GLASS, .8) if front == 0 and 2 < b < 7 else None
        if face != "front" or not 2 <= b <= 6: return None
        if b == 2: return (STEEL, 1)
        if b == 6: return (GLASS, .55)
        return (GLASS, 1.9 if a + b in (6, 7) else 1.35 if a + b == 8 else .95 if b < 5 else .8)
    s.box(HEAD, helmet).box(HAT, visor).box(BODY, carrier(NAVY, True))
    s.box(ARM, lambda f, a, b, w, h: None if f == "bottom" else (NAVY, 1.15) if f == "top" else (BLACK, 1.5 if b == 0 else .75 if b == 3 else 1.15) if b < 4 else (NAVY, .6 if b == 5 else .95) if b < 6 else (BLACK, 1.3 if b == 9 else 1) if 9 <= b else None)
    s.box(LEG, lambda f, a, b, w, h: (BLACK, .55) if f == "bottom" else None if f == "top" or b < 7 else (BLACK, 1.5 if b == 7 else .5 if b == 11 else 1.35 if f == "front" and b in (8, 9) and a in (1, 2) else 1))
    legs = Sheet(64, 32)
    legs.box(BODY, lambda f, a, b, w, h: None if f in ("top", "bottom") or b < 8 else (STRAP, 1.15) if b == 8 and not (f == "front" and a in (3, 4)) else (STEEL, 1) if b == 8 else (NAVY, .9))
    def leg(f, a, b, w, h):
        if f == "bottom" or b > 9 and f != "top": return None
        if f == "front" and b in (4, 5, 6): return (BLACK, 1.7 if b == 4 else 1.25 if b == 5 else .8)       # knee pads
        if f in SIDES and b in (1, 2, 3) and a in (1, 2): return (NAVY, .7 if b == 3 else 1.35)            # pockets
        return (STRAP, 1) if f != "front" and b == 5 else (NAVY, .75 if b == 9 else 1)
    legs.box(LEG, leg)
    return s, legs


# part: (corner, size, where in the texture), in the pixels of a player's model, before it is made bigger by {@code grown}
BOXES = {
    "helmet": ((-5, -10, -5), (10, 10, 10), (0, 0), 0), "collar": ((-6, -2, -4.5), (12, 5, 9), (0, 20), 0),
    "body": ((-5, 0, -3.5), (10, 13, 7), (0, 34), 0), "pack": ((-3, 2, 3.5), (6, 7, 2), (34, 34), 0), "apron": ((-4, 12, -4), (8, 5, 2), (34, 43), 0),
    "arm": ((-3.5, -2.5, -3), (6, 12, 6), (40, 0), 0), "leg": ((-2.5, 0, -3), (5, 10, 6), (64, 0), 0), "boot": ((-3, 8, -4), (6, 4, 7), (64, 18), 0)}


def bomb():
    s = Sheet(96, 64)
    def sheet(name):
        _, (w, h, d), (u, v), _ = BOXES[name]
        return u, v, w, h, int(d)
    def quilt(color, seams, strap=()):
        def paint(f, a, b, w, h):
            if f == "top" or f == "bottom": return (color, 1)
            if b in strap: return (STRAP, 1.3)
            return (color, .62 if b in seams else 1.22 if b - 1 in seams or b == 0 else .8 if a in (0, w - 1) else 1)
        return paint
    def helmet(f, a, b, w, h):
        if f == "bottom": return (STRAP, .8)
        if f == "front" and 2 <= b <= 7 and 1 <= a <= 8:
            if b in (2, 7) or a in (1, 8): return (STEEL, .75 if b == 7 else 1)
            return (GLASS, 2 if a + b in (8, 9) else 1.45 if a + b == 10 else .9)
        if f in SIDES and 3 <= b <= 6 and 3 <= a <= 6: return (PAD, 1.5 if b == 3 else .8)
        if f == "top": return (OLIVE, 1.25 if a in (4, 5) else 1)
        return (OLIVE, .65 if b == 9 else 1.15 if b == 0 else 1)
    s.box(sheet("helmet"), helmet)
    s.box(sheet("collar"), quilt(OLIVE, (4,)))
    def body(f, a, b, w, h):
        if f == "front" and 2 <= b <= 8 and 2 <= a <= 7: return (PAD, 1.7 if b == 2 else .7 if b == 8 or a in (2, 7) else 1.25)     # the plate in front
        return quilt(OLIVE, (6,), (10, 11))(f, a, b, w, h)
    s.box(sheet("body"), body)
    s.box(sheet("pack"), lambda f, a, b, w, h: (STEEL, 1.1) if f == "back" and b in (1, 2) and a in (1, 4) else (PAD, 1.4 if b == 0 else 1))
    s.box(sheet("apron"), quilt(OLIVE, (), (0,)))
    s.box(sheet("arm"), lambda f, a, b, w, h: (STRAP, .9) if f == "bottom" else quilt(OLIVE, (3, 7), (10, 11))(f, a, b, w, h))
    s.box(sheet("leg"), lambda f, a, b, w, h: (PAD, 1.6 if b == 4 else 1.15) if f == "front" and 4 <= b <= 7 and 0 < a < 4 else quilt(OLIVE, (2, 8))(f, a, b, w, h))
    u, v, w, h, d = sheet("boot")
    s.box((u, v, w, h, d), lambda f, a, b, w, h: (STRAP, .6 if f == "bottom" or b == h - 1 else 1.35 if b == 0 else 1.05))
    return s


# a strap drawn on a shell round the body, and the bag
SATCHEL = {"strap": ((-4, 0, -2), (8, 12, 4), (16, 16), .6), "bag": ((-2.5, 6, 2.6), (7, 6, 3), (0, 0), 0)}
LEATHER, BRASS = 0x7A5230, 0xD0A040


def satchel():
    s = Sheet(64, 32)
    def strap(f, a, b, w, h):
        """From the wearer's right shoulder to the left hip, with cartridges in loops on the front."""
        if f == "bottom" or f == "right": return None
        if f == "top": return (LEATHER, .9) if a in (1, 2) else None
        if f == "left": return (LEATHER, .85) if b in (10, 11) else None
        across = a if f == "front" else w - 1 - a
        off = across - (1 + b * 5.5 / 11)
        if not -.6 <= off < 2: return None
        if f == "front" and 1 <= b <= 9 and b % 2: return (BRASS, 1.25 if off < .6 else .8)
        return (LEATHER, .7 if b % 2 and f == "back" else 1)
    def bag(f, a, b, w, h):
        if f == "bottom": return (LEATHER, .7)
        if f == "top": return (LEATHER, 1.15)
        if f in SIDES: return (LEATHER, 1.05 if b < 3 else .7)
        if f == "back" and a in (1, 5) and b < 4: return (BRASS, 1.1) if b == 3 else (LEATHER, .6)     # two buckled straps over the flap
        return (LEATHER, 1.2 if b == 0 else .55 if b == 3 else 1.05 if b < 3 else .75)
    (u, v), (w, h, d) = SATCHEL["strap"][2], SATCHEL["strap"][1]
    s.box((u, v, w, h, d), strap)
    (u, v), (w, h, d) = SATCHEL["bag"][2], SATCHEL["bag"][1]
    return s.box((u, v, w, h, d), bag)


# ---- items ---------------------------------------------------------------------------------------------------------------------------

SHAPES = {
    "helmet": "................ ................ ................ .....aaaaaa..... ....abbbbbba.... ...abbbbbbbba... ...abbbbbbbba... ...acccccccca... ...agggggggga... ...agghggggga... ...aghgggggga... ...aasssssssa... ....s......s.... ................ ................ ................",
    "vest": "................ ...sss....sss... ...sbs....sbs... ...sbba..abbs... ...abbbaabbba... ...abbbbbbbba... ...abbbbbbbba... ...assssssssa... ...abcabcabca... ...accaccacca... ...aaaaaaaaaa... ...assssssssa... ...abbbbbbbba... ....aaaaaaaa.... ................ ................",
    "chest": "................ ..aaaa....aaaa.. .abbbba..abbbba. .abbbbbaabbbbba. .assbbbbbbbbssa. .abbabwwwbbabba. .abbabbbbbbabba. .aaaassssssaaaa. ...acbacbaca.... ...acbacbaca.... ...aaaaaaaaa.... ...asssssssa.... ...abbbbbbba.... ....aaaaaaa..... ................ ................",
    "leggings": "................ ....aaaaaaaa.... ....ssswwsss.... ....abbbbbba.... ....abbbbbba.... ...acbbaabbca... ...acbbaabbca... ...abbba.abba... ...assa..assa... ...accа..acca... ...assa..assa... ...abba..abba... ...abba..abba... ...aaaa..aaaa... ................ ................".replace("а", "a"),
    "boots": "................ ................ ................ ................ ...aaaa..aaaa... ...abca..abca... ...abba..abba... ...asca..asca... ...abba..abba... ..abbba..abbba.. .abbbba..abbbba. .aaaaaa..aaaaaa. .ssssss..ssssss. ................ ................ ................",
    "bombhelmet": "................ ................ ....aaaaaaaa.... ...abbbccbbba... ..abbbbccbbbba.. ..abwwwwwwwwba.. ..abwggggggwba.. ..abwgghgggwba.. ..abwghggggwba.. ..abwwwwwwwwba.. ..abbbbbbbbbba.. .aabbbbbbbbbbaa. .acccccccccccca. .aaaaaaaaaaaaaa. ................ ................",
    "bombchest": "................ ....aaaaaaaa.... .aaacccccccaaaa. .abbaccccccabba. .abbbaaaaaabbba. .abbbsccccsbbba. .aaabccppccbaaa. .abbaccppccabba. .abbabccccbabba. .assabbbbbbassa. .aaaassssssaaaa. ...abbbbbbbba... ...abbbbbbbba... ....abbbbbba.... ....aaaaaaaa.... ................",
    "satchel": "......aaa....... .....abbba...... ....ab...ba..... ...ab.....ba.... ..ab.......ba... ..ab..c.c.c.ba.. ..aaacacacaaaba. ..abbbbbbbbbbaa. ..abbbbbbbbbba.. ..aabbbbbbbbaa.. ..absaabbaasba.. ..abbbsccsbbba.. ..abbbbaabbbba.. ..abbbbbbbbbba.. ...aaaaaaaaaa... ................",
    "fabric": "................ ................ ................ ..aaaaaaaaaaaa.. .abcbcbcbcbcbca. .acbcbcbcbcbcba. .abcbcbcbcbcbca. .acbcbcbcbcbcba. .aaaaaaaaaaaaaa. .abbbbbbbbbbbba. .assssssssssssa. .abbbbbbbbbbbba. ..aaaaaaaaaaaa.. ................ ................ ................"}


def item(shape, color, accent, seam=STRAP, mark=STEEL):
    def one(ch, x, y):
        k = 1.14 if x + y < 13 else .88 if x + y > 20 else 1
        return {".": CLEAR, "a": tone(color, .5, x, y), "b": tone(color, 1.1 * k, x, y), "c": tone(accent, 1.35 * k, x, y), "s": tone(seam, 1.2 * k, x, y), "w": tone(mark, 1.05 * k, x, y),
                "g": tone(GLASS, 1.1 * k, x, y), "h": tone(GLASS, 2, x, y), "p": tone(STEEL, 1.2, x, y)}[ch]
    rows = SHAPES[shape].split(" ")
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), (shape, [len(r) for r in rows])
    return [[one(c, x, y) for x, c in enumerate(r)] for y, r in enumerate(rows)]


def items():
    return {"ballistic_fabric": item("fabric", 0x8F8556, 0xB0A368, 0x5C5434), "bulletproof_vest": item("vest", VEST, VEST),
            "swat_helmet": item("helmet", BLACK, STRAP), "swat_vest": item("chest", NAVY, NAVY, mark=WHITE), "swat_leggings": item("leggings", NAVY, BLACK), "swat_boots": item("boots", BLACK, BLACK),
            "bomb_suit_helmet": item("bombhelmet", OLIVE, PAD), "bomb_suit_jacket": item("bombchest", OLIVE, PAD), "bomb_suit_trousers": item("leggings", OLIVE, PAD), "bomb_suit_boots": item("boots", STRAP, OLIVE, PAD),
            "ammunition_satchel": item("satchel", LEATHER, BRASS, 0x4A3018)}


# ---- a look ----------------------------------------------------------------------------------------------------------------------------

SKIN = {"head": 0xC69070, "body": 0x4C9C9C, "arm": 0xC69070, "leg": 0x40408C}


def figure(layers, side, k=12):
    """A player from the front, the back or their left, each box's face drawn flat; the nearest box last."""
    w, h = 24, 40
    pic = [[(150, 170, 190, 255)] * (w * k) for _ in range(h * k)]
    face = {"front": "front", "back": "back", "left": "left"}[side]
    def put(rows, u, v, x0, y0, z0, bw, bh, bd, grown, mirror, ox, oy):
        fx, fy, fw, fh = unfold(u, v, int(bw), int(bh), int(bd))[face]
        lo = {"front": x0 + ox, "back": -(x0 + ox + bw), "left": z0}[side] - grown
        wide = (bd if side == "left" else bw) + 2 * grown
        if mirror and side != "left": pass
        for py in range(round((y0 + oy - grown + 11) * k), round((y0 + oy + bh + grown + 11) * k)):
            for px in range(round((lo + 12) * k), round((lo + wide + 12) * k)):
                if not (0 <= px < w * k and 0 <= py < h * k): continue
                a = int((px + .5 - (lo + 12) * k) / (wide * k) * fw); b = int((py + .5 - (y0 + oy - grown + 11) * k) / ((bh + 2 * grown) * k) * fh)
                if mirror: a = fw - 1 - a
                c = rows[fy + min(b, fh - 1)][fx + min(max(a, 0), fw - 1)]
                if c[3]: pic[py][px] = c
    # in the model's space x grows to the wearer's left, which is the right of whoever faces them
    parts = [("leg", (-2, 0, -2), LEG, (-1.9, 12)), ("leg", (-2, 0, -2), LEG, (1.9, 12)), ("body", (-4, 0, -2), BODY, (0, 0)), ("arm", (-3, -2, -2), ARM, (-5, 2)), ("arm", (-1, -2, -2), ARM, (5, 2)), ("head", (-4, -8, -4), HEAD, (0, 0))]
    for i, (n, c, (u, v, bw, bh, bd), (ox, oy)) in enumerate(parts):
        plain = [[tone(SKIN[n], 1)] * 64 for _ in range(32)]
        if n == "head" and side == "front": plain[12][10] = plain[12][13] = (40, 40, 90, 255)
        put(plain, u, v, *c, bw, bh, bd, 0, ox > 0, ox, oy)
    for rows, which, grown in layers:
        for n, c, (u, v, bw, bh, bd), (ox, oy) in parts:
            if n in which: put(rows, u, v, *c, bw, bh, bd, grown, ox > 0 and n != "body", ox, oy)
            if n == "head" and "hat" in which: put(rows, 32, 0, *c, bw, bh, bd, grown + .5, False, ox, oy)
        if which == "satchel":
            for n in ("strap",) if side == "front" else ("strap", "bag"):
                c, (bw, bh, bd), (u, v), g = SATCHEL[n]
                put(rows, u, v, *c, bw, bh, bd, g, False, 0, 0)
        if which == "suit":
            for n, (ox, oy), mirror in (("leg", (-1.9, 12), False), ("leg", (1.9, 12), True), ("boot", (-1.9, 12), False), ("boot", (1.9, 12), True), *((("pack", (0, 0), False),) if side != "front" else ()), ("body", (0, 0), False), *((("apron", (0, 0), False),) if side != "back" else ()),
                                        ("arm", (-5, 2), False), ("arm", (5, 2), True), ("helmet", (0, 0), False), ("collar", (0, 0), False)):
                (x, y, z), (bw, bh, bd), (u, v), g = BOXES[n]
                if mirror: x = -x - bw
                put(rows, u, v, x, y, z, bw, bh, int(bd), g, mirror, ox, oy)
    return pic


if __name__ == "__main__":
    outer, legs = swat()
    worn = {"humanoid/bulletproof_vest": vest(), "humanoid/swat": outer, "humanoid_leggings/swat": legs, "bomb_suit": bomb(), "ammunition_satchel": satchel()}
    for n, s in worn.items(): png(TEX / f"entity/equipment/{n}.png", s.rows)
    made = items()
    for n, px in made.items(): png(TEX / f"item/{n}.png", px)
    print("wrote", len(worn) + len(made), "textures")
    if "--preview" in sys.argv:
        sets = [[(vest().rows, ("body",), 1)], [(legs.rows, ("body", "leg"), .5), (outer.rows, ("body", "arm", "leg", "head", "hat"), 1)], [(bomb().rows, "suit", 0)], [(legs.rows, ("body", "leg"), .5), (satchel().rows, "satchel", 0)]]
        slot = (139, 139, 139, 255)
        icons = beside([grow([[p if p[3] else slot for p in row] for row in px], 7) for px in made.values()])
        png(Path(sys.argv[sys.argv.index("--preview") + 1]), below([beside([shrunk for s in sets for shrunk in (figure(s, side, 8) for side in ("front", "left", "back"))]), icons]))
