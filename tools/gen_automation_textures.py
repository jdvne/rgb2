#!/usr/bin/env python3
"""Textures for the automation chain: tubes, tank, the controllers' access panel, nursery, tide gate machine, tide gate frame and portal, pearl, turtle carrier (stdlib only)."""
import math
from gen_machine_textures import TEX, T, c, noise, write_png

# ---- glass look for tubes and the tank: thin bright rims, a soft highlight, a pale tint -------------------------------
RIM, SHINE, BODY, PANE = (214, 244, 250, 255), (255, 255, 255, 140), (150, 212, 228, 90), (170, 225, 238, 45)

def glint(x, y): return (x, y) in ((3, 4), (4, 3), (11, 12), (12, 11), (12, 10))

def tube(x, y): return (255, 255, 255, 120) if glint(x, y) else PANE

def tube_rim(x, y): return RIM

def tank_glass(x, y):
    if x in (0, 15) or y in (0, 15): return (214, 244, 250, 200)
    return (255, 255, 255, 255) if glint(x, y) else T

def tank_glass_formed(x, y): return (225, 248, 252, 255) if glint(x, y) else T

# tank edges are solid, in the access panel's colors
RIM_S, INNER, FACE = (0xD6, 0xF4, 0xFA, 255), (0xB4, 0xE0, 0xEA, 255), (0x8F, 0xC6, 0xD6, 255)

def corner(x, y):
    if x in (0, 15) or y in (0, 15): return RIM_S
    return INNER if x == 1 or y == 1 else FACE

def panel(x, y):                                            # frosted, solid: nursery frame bars
    if x in (0, 15) or y in (0, 15): return c(0xD6F4FA)
    if x == 1 or y == 1: return c(0xB4E0EA)
    return c(0x8FC6D6)

def flat(x, y): return FACE

# the controllers' access panel: a small plate in the middle of a face (pixels 3..12), the rest of the texture unused
TEAL = {"rim": 0x3F7C80, "dark": 0x23454A, "body": 0x8FC6D6, "lit": 0xB4E0EA}
GOLD = {"rim": 0x9A6E1C, "dark": 0x5C4210, "body": 0xE0B43C, "lit": 0xF2D27A}   # climate tier, as climate_panel

def access_panel(pal, base=lambda x, y: T):
    def px(x, y):
        if not (3 <= x <= 12 and 3 <= y <= 12): return base(x, y)
        if x in (3, 12) or y in (3, 12): return c(pal["rim"])
        if 5 <= x <= 10 and 5 <= y <= 8:                    # screen: the water level
            if x in (5, 10) or y in (5, 8): return c(pal["dark"])
            return c(0x4FA8E8) if y == 7 else c(0xBFE9F7)
        if y == 10 and x in (5, 6): return c(0x7FE07F)      # lamp
        if y == 10 and x in (9, 10): return c(0xF26B4E)     # button
        return c(pal["lit"]) if x == 4 or y == 4 else c(pal["body"])
    return px

def access_panel_back(pal):
    def px(x, y):
        if not (3 <= x <= 12 and 3 <= y <= 12): return T
        if x in (3, 12) or y in (3, 12): return c(pal["rim"])
        if (x, y) in ((4, 4), (11, 4), (4, 11), (11, 11)): return c(pal["dark"])   # screws
        return c(pal["body"])
    return px

def nursery_tray(x, y):                                     # an empty nursery floor: a dark drain, slots across it
    if x in (0, 1, 14, 15) or y in (0, 1, 14, 15): return c(TEAL["rim"])
    if y % 3 == 1 and 3 <= x <= 12 and x not in (7, 8): return c(0x10262A)
    return c(0x2E5A5F) if y % 3 == 2 else c(TEAL["dark"])

def nursery_tray_rim(x, y): return c(0x5C9CA2) if y <= 9 else c(TEAL["rim"]) if y <= 12 else c(0x2E5A5F)

def nursery_glass(x, y): return c(0xCFE9EE) if glint(x, y) else T

def frame(inner):
    def px(x, y):
        if x in (0, 15) or y in (0, 15): return c(0x23454A)
        if x in (1, 14) or y in (1, 14): return c(0x3F7C80)
        return inner(x, y)
    return px

def casing(x, y): return c(0x5A9A96) if noise(x, y) < 0.7 else c(0x4F8B88)

def gate_side(x, y):
    if 3 <= x <= 12 and 3 <= y <= 13:                      # barred sluice with water behind
        return c(0x8C8F93) if x % 3 == 0 else (c(0x2E5BC0) if (y + x // 3) % 4 else c(0x7FB2F0))
    return casing(x, y)

def gate_top(x, y):
    if 3 <= x <= 12 and 3 <= y <= 12: return c(0x2E5BC0) if (x + y) % 4 else c(0x7FB2F0)
    return casing(x, y)

def pearl(x, y):
    d = (x - 7.5) ** 2 + (y - 7.5) ** 2
    if d > 30: return T
    if d > 20: return c(0x6D8FA6)
    if (x - 5.5) ** 2 + (y - 5.5) ** 2 < 4: return c(0xFFFFFF)
    return c(0xCFE6EE) if x + y < 16 else c(0xA9CBDA)

def carrier(full):
    def px(x, y):
        if 5 <= x <= 10 and 1 <= y <= 2: return c(0x8C8F93)   # handle / lid
        if 3 <= x <= 12 and y == 3: return c(0xB9BCC2)
        if 2 <= x <= 13 and 4 <= y <= 14:
            if x in (2, 13) or y == 14: return c(0x8C8F93)
            if full:
                if (x - 7.5) ** 2 / 14 + (y - 10) ** 2 / 7 < 1: return c(0x3E8F3A) if (x + y) % 3 else c(0x2C6B2A)
                if (x, y) in ((11, 8), (11, 9), (12, 9), (4, 12), (11, 12)): return c(0x9CCB6A)
            if (x, y) in ((4, 5), (4, 6), (5, 5)): return c(0xFFFFFF)
            return (190, 225, 235, 90)
        return T
    return px

# ---- player-built tide gate: prismarine frame with solid beveled edges, a recessed socket and a pearl bead -------------
def tide_bricks(x, y):
    if y in (6, 10) or (x == 8 and y < 6) or (x == 5 and 6 < y < 10) or (x == 10 and y > 10): return c(0x2F6E6A)   # mortar
    return c(0x5BA89A) if noise(x, y, 7) < 0.6 else (c(0x4E9688) if noise(x, y, 8) < 0.7 else c(0x6FC0AE))

def tide_edge(x, y):
    """Solid 2px beveled rim: dark outline, light on the top/left, shade on the bottom/right. None inside."""
    if x in (0, 15) or y in (0, 15): return c(0x173B3D)
    if x == 1 or y == 1: return c(0x9ADCCB)
    if x == 14 or y == 14: return c(0x2A5F5B)
    return None

def tide_frame_side(x, y):
    e = tide_edge(x, y)
    return e if e else tide_bricks(x, y)

def tide_frame_face(pearl):
    """The socket side. The 6x6 hole (5..10) is cut out in the model; a 1px collar rings it (brass once pearled)."""
    def px(x, y):
        e = tide_edge(x, y)
        if e: return e
        if 4 <= x <= 11 and 4 <= y <= 11 and (x in (4, 11) or y in (4, 11)): return c(0xD9B04E) if pearl else c(0x8C8F93)
        if 5 <= x <= 10 and 5 <= y <= 10: return c(0x10292B)
        return tide_bricks(x, y)
    return px

def tide_socket(x, y):
    """Inside of the hole: dark, a little lighter toward the middle."""
    d = max(abs(x - 7.5), abs(y - 7.5))
    return c(0x1A3A3C) if d < 3 else c(0x10292B)

def tide_pearl(x, y):
    """A 4x4 bead in the middle (the model maps 6..10 of this texture), shaded like the pearl item."""
    if not (6 <= x <= 9 and 6 <= y <= 9): return c(0xA9CBDA)
    if (x, y) == (6, 6): return c(0xFFFFFF)
    if x + y <= 13: return c(0xE4F2F6)
    return c(0xB8D6E2) if x + y == 14 else c(0x8FB4C6)

FRAMES = 32
def tide_swirl(X, Y, k):
    """One frame of the big swirl that spans the whole 2x2 opening (32x32), turning like a nether portal's, in sea blue."""
    dx, dy = X - 15.5, Y - 15.5
    r, ang = math.hypot(dx, dy), math.atan2(dy, dx)
    ph = k * 2 * math.pi / FRAMES
    v = math.sin(2 * ang + r * 0.42 - ph) * 0.65 + math.sin(r * 0.8 - 2 * ph + noise(X, Y, 3) * 1.5) * 0.35
    t = (v + 1) / 2
    if t > 0.93: return (215, 245, 255, 230)
    return (int(25 + 80 * t), int(70 + 130 * t), int(165 + 85 * t), int(175 + 40 * t))

def tide_portal(q):
    """Quarter q (along + 2 * up) of the swirl, as an animation strip; the upper row takes the top half."""
    along, up = q % 2, q // 2
    return lambda x, y: tide_swirl(along * 16 + x, (1 - up) * 16 + y % 16, y // 16)

B, I = TEX / "block", TEX / "item"
write_png(B / "tube_rim.png", tube_rim)
write_png(B / "tank_glass.png", tank_glass)
write_png(B / "tank_glass_formed.png", tank_glass_formed)
write_png(B / "tank_frame.png", corner)
write_png(B / "nursery_glass.png", nursery_glass)
write_png(B / "nursery_tray.png", nursery_tray)
write_png(B / "nursery_tray_rim.png", nursery_tray_rim)
write_png(B / "tube.png", tube)
write_png(B / "tank_panel.png", panel)
write_png(B / "automation_casing.png", frame(casing))
write_png(B / "tide_gate_side.png", frame(gate_side))
write_png(B / "tide_gate_top.png", frame(gate_top))
write_png(B / "access_panel.png", access_panel(TEAL))
write_png(B / "access_panel_back.png", access_panel_back(TEAL))
write_png(B / "access_panel_climate.png", access_panel(GOLD))
write_png(B / "access_panel_back_climate.png", access_panel_back(GOLD))
# the tank controller's outer face: its glass with the panel set into it (one face, so it never sorts behind the glass)
write_png(B / "tank_controller.png", access_panel(TEAL, tank_glass))
write_png(B / "tank_controller_formed.png", access_panel(TEAL, tank_glass_formed))
write_png(B / "tank_face.png", flat)
write_png(I / "pearl.png", pearl)
write_png(I / "turtle_carrier.png", carrier(False))
write_png(I / "turtle_carrier_full.png", carrier(True))
print("wrote automation textures")
write_png(B / "tide_gate_frame_side.png", tide_frame_side)
write_png(B / "tide_gate_frame_face.png", tide_frame_face(False))
write_png(B / "tide_gate_frame_face_pearled.png", tide_frame_face(True))
write_png(B / "tide_gate_frame_socket.png", tide_socket)
write_png(B / "tide_gate_pearl.png", tide_pearl)
for q in range(4):
    write_png(B / f"tide_gate_portal_{q}.png", tide_portal(q), 16, 16 * FRAMES)
    (B / f"tide_gate_portal_{q}.png.mcmeta").write_text('{ "animation": { "frametime": 2 } }\n')
