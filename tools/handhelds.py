"""The family of handheld instruments: Genome Scanner, Anomalous Data Tool, Linking Tool. All three have the same grip, running to the bottom
left as on any tool, and a head of their own. Each picture is px(x, y, frame) -> RGBA; gen_tool_textures.py and gen_paratech_textures.py save them.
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


def edge(x, y, cx, cy, r):
    """Whether this pixel is the last one inside a disk."""
    return any(math.hypot(x + i - cx, y + j - cy) > r for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)))


def turn(f): return 2 * math.pi * f / FRAMES


def pulse(f, at=0.0): return .5 + .5 * math.sin(turn(f) + at)


def grip(x, y, band):
    """The handle they share: dark steel, a colored band that says whose it is."""
    along, across = x + 15 - y, x + y - 15
    if not (0 <= along <= 10 and abs(across) <= 2): return None
    if along <= 1 or abs(across) == 2: return solid(OUTLINE) if along >= 1 else None
    if along in (7, 8): return solid(lit(band, (1.35, 1, .6)[across + 1]))
    return solid(lit(STEEL, (1.3, .9, .55)[across + 1] * (.72 if along in (4, 5) else 1)))


# ---- Genome Scanner: a turtle whose shell is the screen ---------------------------------------------------------------

SHELL, SKIN = (64, 138, 62), (126, 190, 92)


LIMBS = {(13, 2): 1.1, (14, 2): .9, (13, 1): 1.25, (14, 1): 1.1, (12, 3): .85, (12, 2): 1.1, (13, 3): .75,                # head, to the top right
         (6, 1): 1.2, (7, 1): 1.1, (7, 2): .9, (6, 2): 1, (14, 8): 1.1, (14, 9): .9, (13, 8): 1, (13, 9): .8,   # front flippers
         (2, 6): 1.1, (2, 7): .95, (3, 6): 1, (3, 7): .85, (8, 13): .85, (9, 13): .75, (8, 12): .9, (9, 12): .8}   # back flippers


def scanner(x, y, f):
    dx, dy = x - 8, y - 7
    r = math.hypot(dx, dy)
    if r <= 3.05:
        # the double helix, turning
        twist = f / FRAMES * 2 * math.pi + dy * .75
        a, b = round(2 * math.sin(twist)), round(-2 * math.sin(twist))
        if dx == a or dx == b:
            near = (dx == a) == (math.cos(twist) > 0) or a == b
            return solid((196, 255, 170) if near else (30, 122, 92))
        return solid((9, 32, 32))
    if r <= 4.75: return solid(lit(SHELL, .42 if edge(x, y, 8, 7, 4.75) else 1.4 if dx + dy < -2 else .74 if dx + dy > 2 else 1.02))
    if (x, y) in LIMBS: return solid((18, 24, 20) if (x, y) in ((12, 2), (13, 3)) else lit(SKIN, LIMBS[x, y]))
    g = grip(x, y, SHELL)
    if g: return g
    return solid((24, 52, 30)) if any((x + i, y + j) in LIMBS for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))) else T


# ---- Anomalous Data Tool: a core in a ring of Scrantonum -------------------------------------------------------------
# Three layers that never cover each other: the body, the ring's eight lights (kinds of data) and the core (all of it).

CX, CY = 9.5, 5.5
LIGHTS = [(9, 1), (12, 2), (13, 5), (12, 8), (10, 9), (7, 8), (6, 5), (7, 2)]
STAGES = 5


def _core(x, y): return math.hypot(x - CX, y - CY) <= 2.95


def data_body(x, y, f):
    if (x, y) in LIGHTS or _core(x, y): return T
    dx, dy = x - CX, y - CY
    r = math.hypot(dx, dy)
    if r <= 3.3: return solid((30, 24, 28))
    if r <= 5.75:
        if edge(x, y, CX, CY, 5.75): return solid(lit(SCRANTONUM, .36))
        return solid(mix(lit(SCRANTONUM, 1.3 if dx + dy < -2.5 else .68 if dx + dy > 2.5 else 1), (122, 52, 22), .28 if (x * 7 + y * 5) % 4 == 0 else 0))
    return grip(x, y, SCRANTONUM) or T


def data_lights(on):
    def px(x, y, f):
        if (x, y) not in LIGHTS: return T
        i = LIGHTS.index((x, y))
        return solid(lit(AMBER, 1 + .45 * max(0, math.cos(turn(f) - i * math.pi / 4)))) if i < on else solid((58, 44, 34))
    return px


def data_core(stage):
    """0 asleep, 1 an ember, 2 awake, 3 something circles in it, 4 a storm, 5 too much for the ring."""
    def px(x, y, f):
        dx, dy = x - CX, y - CY
        r, angle = math.hypot(dx, dy), math.atan2(dy, dx)
        if not _core(x, y):
            if stage < 5 or r <= 5.75 or grip(x, y, STEEL): return T
            ray = math.cos(4 * angle - turn(f)) # flares licking over the ring, going round
            if r < 7.3 and ray > .55: return (*mix((255, 90, 220), (255, 244, 190), (ray - .55) * 2), 255 if r < 6.7 else 170)
            return T
        if stage == 0: return solid((92, 96, 112) if (x, y) in ((8, 4), (9, 3)) else (44, 44, 56) if r < 2 else (34, 32, 42))
        if stage == 1:
            ember = mix((22, 92, 56), (110, 255, 150), pulse(f))
            return solid(ember if r < 1 else mix((20, 44, 36), ember, .35) if r < 2 else (22, 34, 34))
        if stage == 2: return solid(mix(mix((214, 255, 246), (34, 196, 200), r / 2.2), (12, 74, 96), max(0, r - 1.5 - .6 * pulse(f)) * .8))
        swirl = .5 + .5 * math.cos((1 if stage == 3 else 2) * angle - (1 if stage == 3 else 2) * turn(f) + r * (1.1 if stage == 3 else 1.5))
        if stage == 3: return solid((226, 244, 255) if r < 1 else mix((26, 44, 142), (120, 196, 255), swirl ** 2))
        if stage == 4: return solid((255, 236, 255) if r < 1 else mix((74, 14, 128), (244, 128, 255), swirl ** 1.5))
        return solid((255, 255, 255) if r < 1.6 else mix((255, 110, 214), (255, 240, 150), swirl))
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
