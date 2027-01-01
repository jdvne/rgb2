"""The family of handheld instruments: Genome Scanner, Anomalous Data Tool, Linking Tool. The two scanners are upright devices with a
screen, laid out as their recipes are; the Linking Tool has a grip to the bottom left, as on any tool. Steel and outlines are the same on all. Each picture is px(x, y, frame) -> RGBA; gen_tool_textures.py and gen_paratech_textures.py save them.
Look at the result: python3 tools/handhelds_sheet.py <out.png> [out.gif]."""
import math

T = (0, 0, 0, 0)
FRAMES, TICKS = 12, 3
OUTLINE, STEEL = (27, 30, 38), (115, 122, 134)
SCRANTONUM, BLURITE, AMBER = (179, 162, 122), (84, 130, 240), (255, 214, 74)


def mix(a, b, t):
    t = max(0, min(1, t))
    return tuple(round(p + (q - p) * t) for p, q in zip(a, b))


def lit(c, k): return mix((16, 14, 26), c, k) if k <= 1 else mix(c, (255, 255, 255), k - 1)


def solid(c): return (*c, 255)



def turn(f): return 2 * math.pi * f / FRAMES


def pulse(f, at=0.0): return .5 + .5 * math.sin(turn(f) + at)


def grip(x, y, band):
    """A handle of dark steel with a colored band."""
    along, across = x + 15 - y, x + y - 15
    if not (0 <= along <= 10 and abs(across) <= 2): return None
    if along <= 1 or abs(across) == 2: return solid(OUTLINE) if along >= 1 else None
    if along in (7, 8): return solid(lit(band, (1.35, 1, .6)[across + 1]))
    return solid(lit(STEEL, (1.3, .9, .55)[across + 1] * (.72 if along in (4, 5) else 1)))


# ---- Genome Scanner: an upright handset, laid out as its recipe ------------------------------------------------------
# Iron down both sides, the screen at the top, copper in the middle, a redstone button at the bottom. Of the turtle there is the
# shell green over the screen and at its corners, and a tiny one on the copper.

IRON, COPPER, REDSTONE, SHELL = (200, 202, 206), (214, 116, 76), (226, 38, 28), (70, 150, 68)
SKIN = (150, 214, 104)
TURTLE = {(6, 10): (SHELL, .8), (7, 10): (SHELL, .9), (8, 10): (SHELL, .65), (5, 11): (SHELL, .6), (6, 11): (SHELL, .5), (7, 11): (SHELL, .55), (8, 11): (SHELL, .45),
          (9, 11): (SKIN, .9), (10, 11): (SKIN, 1.1), (5, 12): (SKIN, .8), (8, 12): (SKIN, .8)}


def scanner(x, y, f):
    if not 2 <= x <= 13 or (x in (2, 13) and y in (0, 15)): return T
    if x in (2, 13) or y in (0, 15): return solid(OUTLINE)
    if 4 <= x <= 11 and 2 <= y <= 8:
        if (x in (4, 11)) and (y in (2, 8)): return solid(lit(SHELL, 1.1 if y == 2 else .7))
        # the double helix, turning
        twist = turn(f) + x * .5
        a, b = round(5 + 2 * math.sin(twist)), round(5 - 2 * math.sin(twist))
        if y in (a, b): return solid((196, 255, 170) if a == b or (y == a) == (math.cos(twist) > 0) else (28, 112, 86))
        return solid((8, 30, 30))
    if 4 <= x <= 11 and y == 1: return solid(lit(SHELL, 1.25))
    if 4 <= x <= 11 and 10 <= y <= 12: return solid(lit(*TURTLE[x, y]) if (x, y) in TURTLE else lit(COPPER, 1.25 if y == 10 else .72 if y == 12 else 1))
    if x in (7, 8) and y == 14: return solid(mix(lit(REDSTONE, .75), (255, 120, 96), pulse(f)))
    return solid(lit(IRON, 1.5 if x == 3 or y == 1 else .62 if x == 12 or y == 14 else .78 if y == 9 else .9))


# ---- Anomalous Data Tool: a wide display on a grip, laid out as its recipe ---------------------------------------------
# Glass all across the top, Scrantonum between electronum under it, a steel grip. Three layers that never cover each other: the
# body, the eight lights round the display (kinds of data) and the core on the display (all of it).

LIGHTS = [(3, 2), (6, 2), (9, 2), (12, 2), (12, 8), (9, 8), (6, 8), (3, 8)]
STAGES = 5


def _display(x, y): return 3 <= x <= 12 and 3 <= y <= 7


def data_body(x, y, f):
    if (x, y) in LIGHTS or _display(x, y): return T
    if 1 <= x <= 14 and 1 <= y <= 9:
        if x in (1, 14) and y in (1, 9): return T
        if x in (1, 14) or y in (1, 9): return solid(OUTLINE)
        return solid(mix(lit(SCRANTONUM, .95 if x == 2 or y == 2 else .6), (122, 52, 22), .25 if (x * 7 + y * 5) % 4 == 0 else 0))
    if 4 <= x <= 11 and 10 <= y <= 11:
        if x in (4, 11): return solid(OUTLINE)
        return solid(lit(AMBER, 1.2 if x == 5 else .8) if x in (5, 10) else lit(SCRANTONUM, (1.2 if x < 8 else .9) * (1 if y == 10 else .8)))
    if 5 <= x <= 10 and 12 <= y <= 15:
        if x in (5, 10) or y == 15: return solid(OUTLINE)
        return solid(lit(IRON, 1.1 if x == 6 else .6) if x in (6, 9) else lit(STEEL, .62 if y == 13 else .9))
    return T


def data_lights(on):
    def px(x, y, f):
        if (x, y) not in LIGHTS: return T
        i = LIGHTS.index((x, y))
        return solid(lit(AMBER, 1 + .45 * max(0, math.cos(turn(f) - i * math.pi / 4)))) if i < on else solid((48, 36, 30))
    return px


def data_core(stage):
    """0 off, 1 a beat on a line, 2 a wave, 3 something turns in there, 4 a storm, 5 too much for the display."""
    def px(x, y, f):
        dx, dy = (x - 7.5) / 1.7, y - 5
        r, angle = math.hypot(dx, dy), math.atan2(dy, dx)
        if not _display(x, y):
            if stage < 5 or data_body(x, y, f)[3] or (x, y) in LIGHTS or y > 11: return T
            ray = math.cos(4 * angle - turn(f)) # flares licking round the casing
            return (*mix((255, 90, 220), (255, 244, 190), (ray - .3) * 1.5), 255) if ray > .3 and (x in (0, 1, 14, 15) or y in (0, 1) or x in (2, 13) and y == 10) else T
        if stage == 0: return solid((84, 90, 108) if x + y in (8, 9) and y < 6 else (30, 31, 42))
        if stage == 1:
            at = (x - 3 - f * 10 / FRAMES) % 10 # how long ago the beat passed here
            top, bottom = {1: (3, 5), 2: (5, 7)}.get(int(at), (5, 5))
            return solid(mix((30, 120, 70), (160, 255, 180), 1 - at / 5) if top <= y <= bottom else (10, 26, 24))
        if stage == 2:
            wave = 5 + 1.9 * math.sin(turn(f) + (x - 3) * 2 * math.pi / 10)
            off = abs(y - wave)
            return solid((224, 255, 252) if off <= .5 else mix((40, 200, 208), (10, 62, 84), (off - .5) / 1.8))
        swirl = .5 + .5 * math.cos((1 if stage == 3 else 2) * (angle - turn(f)) + r * (1.1 if stage == 3 else 1.5))
        if stage == 3: return solid((232, 246, 255) if math.hypot(x - 7.5, dy) < 1.2 else mix((18, 34, 126), (116, 196, 255), swirl ** 2))
        if stage == 4: return solid((255, 236, 255) if math.hypot(x - 7.5, dy) < 1.2 else mix((70, 12, 124), (248, 132, 255), swirl ** 1.5))
        return solid((255, 255, 255) if r < 1.8 else mix((255, 110, 214), (255, 240, 150), swirl))
    return px


# ---- Linking Tool: a fork with a node on each tip --------------------------------------------------------------------

NODES = ((5, 2), (13, 10))


def _arc(k):
    """A point of the arc between the nodes, k from 0 to 1."""
    t = math.pi * (.42 * k - .46)
    return 7.2 + 5.9 * math.cos(t), 7.8 + 5.9 * math.sin(t)


def linking(pending):
    def px(x, y, f):
        for i, (nx, ny) in enumerate(NODES):
            r = math.hypot(x - nx, y - ny)
            if r <= 2.3:
                glow = (1.0 if i == 0 else .25 + .5 * pulse(f)) if pending else .22 + .12 * pulse(f, i * math.pi)
                if r > 1.5: return solid(mix(OUTLINE, BLURITE, glow * .55))
                if r < .5: return solid(mix((120, 160, 220), (255, 255, 255), glow))
                return solid(mix((44, 70, 138), (150, 226, 255), glow))
        best = min((math.hypot(x - ax, y - ay), k) for k in [i / 24 for i in range(25)] for ax, ay in [_arc(k)])
        if best[0] < .62:
            k = best[1]
            if pending:
                head = (k * 2 - f / FRAMES * 2) % 1 # beads running from the first bridge toward the one to come
                return solid(mix((62, 128, 255), (235, 250, 255), 1 - head * 1.6)) if head < .7 else (62, 128, 255, 120)
            if abs(k - f / FRAMES * 1.6) < .1: return (140, 200, 255, 230)
        # the fork
        prong = 4 <= x <= 6 and 4 <= y <= 9 or 6 <= x <= 11 and 9 <= y <= 11 or 5 <= x <= 7 and 8 <= y <= 10
        if prong:
            edge = x == 4 or y == 11 or (x, y) in ((7, 8), (6, 4)) or x == 6 and y < 8 or y == 9 and x > 7
            return solid(OUTLINE) if edge else solid(BLURITE if (x, y) in ((5, 6), (9, 10)) else lit(STEEL, 1.45 if x <= 5 else 1.05))
        return grip(x, y, BLURITE) or T
    return px
