#!/usr/bin/env python3
"""Textures for the automation chain: tubes, tank controller, nursery, tide gate, pearl, turtle carrier (stdlib only)."""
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

# tank edges are solid, in the controller's colours
RIM_S, INNER, FACE = (0xD6, 0xF4, 0xFA, 255), (0xB4, 0xE0, 0xEA, 255), (0x8F, 0xC6, 0xD6, 255)

def corner(x, y):
    if x in (0, 15) or y in (0, 15): return RIM_S
    return INNER if x == 1 or y == 1 else FACE

def panel(x, y):                                            # frosted, solid: the face of the controller and ports
    if x in (0, 15) or y in (0, 15): return c(0xD6F4FA)
    if x == 1 or y == 1: return c(0xB4E0EA)
    return c(0x8FC6D6)

def flat(x, y): return FACE

def tank_side(base):                                        # a small window: water
    def px(x, y):
        if 4 <= x <= 11 and 4 <= y <= 11:
            if x in (4, 11) or y in (4, 11): return c(0xFFFFFF)
            return c(0x4FA8E8) if y >= 7 else c(0xBFE9F7)
        return base(x, y)
    return px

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

B, I = TEX / "block", TEX / "item"
write_png(B / "tube_rim.png", tube_rim)
write_png(B / "tank_glass.png", tank_glass)
write_png(B / "tank_glass_formed.png", tank_glass_formed)
write_png(B / "tank_frame.png", corner)
write_png(B / "nursery_glass.png", nursery_glass)
write_png(B / "tube.png", tube)
write_png(B / "tank_panel.png", panel)
write_png(B / "automation_casing.png", frame(casing))
write_png(B / "tide_gate_side.png", frame(gate_side))
write_png(B / "tide_gate_top.png", frame(gate_top))
write_png(B / "tank_controller.png", tank_side(panel))
write_png(B / "tank_controller_formed.png", tank_side(flat))
write_png(B / "tank_face.png", flat)
write_png(I / "pearl.png", pearl)
write_png(I / "turtle_carrier.png", carrier(False))
write_png(I / "turtle_carrier_full.png", carrier(True))
print("wrote automation textures")
