#!/usr/bin/env python3
"""Generate Gunner's gun models and their material textures (stdlib only), and pictures of them as the game shows them.

    python3 tools/gen_gunner_models.py                       writes models/item/<gun>.json, <gun>_silenced.json, items/<gun>.json, aim.json and textures/item/gun/*.png
    python3 tools/gen_gunner_models.py --preview build/guns  ...and a sheet a gun: the inventory slot, your own hand, somebody else's, and the ground

A gun is a list of boxes in pixels, x 8 in the middle, the muzzle toward -z, its grip always in the same place (GRIP), which is what the hand holds.
The display transforms are worked out from that and from the gun's size, by the same matrices the game uses. Don't hand-edit the JSONs.
"""
import json, math, struct, sys, zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "mods/gunner/src/main/resources/assets/gunner"
GRIP = (8, 4.2, 10.5)

# ---- materials: 16x16 tiles, a pixel a unit. The top row is the lit edge of whatever box wears it -----------------------------------------------

# base, lighter fleck, darker fleck, lit edge
MATERIALS = {
    "steel": (0x3E4148, 0x474B53, 0x363940, 0x6A7079),
    "steel_light": (0x757B85, 0x828893, 0x6A707A, 0xA9B0BA),
    "nickel": (0xA9AEB6, 0xB8BDC5, 0x9A9FA8, 0xE2E6EB),
    "polymer": (0x24262B, 0x2A2D33, 0x1F2126, 0x3E424A),
    "rubber": (0x1B1C20, 0x2B2D32, 0x141518, 0x303339),
    "wood": (0x7A4A26, 0x8A562E, 0x6A3E1E, 0xA56C3E),
    "wood_red": (0x8C4320, 0x9C4F28, 0x7A3819, 0xBB683A),
    "olive": (0x4D5537, 0x576040, 0x444B30, 0x737D57),
    "brass": (0xB88A35, 0xC99B45, 0xA47A2C, 0xEBC873),
    "glass": (0x3C78A8, 0x5CA0D0, 0x2C5C88, 0x9FD4F2),
    "hole": (0x0C0C0E, 0x0E0E11, 0x0A0A0C, 0x0E0E11),
    "red": (0xC03028, 0xD04038, 0xA82820, 0xE86058),
}


def rgb(h): return (h >> 16 & 255, h >> 8 & 255, h & 255, 255)


def hashed(x, y, seed):
    h = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65536


def material(name):
    base, light, dark, edge = MATERIALS[name]
    seed = sorted(MATERIALS).index(name) + 1
    def px(x, y):
        if y == 0: return rgb(edge)
        if name == "rubber": return rgb(light if (x + y) % 2 else dark)                          # checkered
        if name.startswith("wood"):                                                              # grain along the gun
            n = hashed(x // 5 + y * 3, y, seed)
            return rgb(light if n > 0.72 else dark if n < 0.3 else base)
        n = hashed(x // 2, y, seed)
        return rgb(light if n > 0.85 else dark if n < 0.15 else base)
    return [[px(x, y) for x in range(16)] for y in range(16)]


TILES = {n: material(n) for n in MATERIALS}


def png(path, rows):
    raw = b"".join(b"\0" + b"".join(bytes(p) for p in row) for row in rows)
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(rows[0]), len(rows), 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


# ---- boxes -----------------------------------------------------------------------------------------------------------------------------------

def box(mat, a, b, turn=None):
    """From corner to corner. turn: (angle, y, z) about the x axis through that point; only -45, -22.5, 22.5 and 45 (the game's rule)."""
    return {"mat": mat, "a": tuple(map(float, a)), "b": tuple(map(float, b)), "turn": turn}


def mid(mat, width, y0, y1, z0, z1, turn=None):
    """A box in the middle of the gun."""
    return box(mat, (8 - width / 2, y0, z0), (8 + width / 2, y1, z1), turn)


def round_(mat, width, y0, y1, z0, z1):
    """A rod or drum: two boxes crossed, so its corners look cut off."""
    cut = width * 0.18
    return [mid(mat, width, y0 + cut, y1 - cut, z0, z1), mid(mat, width - 2 * cut, y0, y1, z0 + 0.01, z1 - 0.01)]


def grip(mat, width=1.9, top=6.4, bottom=0.8, z0=9, z1=11.8): return [mid(mat, width, bottom, top, z0, z1, (-22.5, top, (z0 + z1) / 2))]


def guard(z0=5.2, z1=9.2, top=6, drop=1.9):
    """Trigger and trigger guard."""
    y = top - drop
    return [mid("steel", 0.7, y, y + 0.5, z0, z1), mid("steel", 0.7, y + 0.5, top, z0, z0 + 0.5), mid("steel_light", 0.5, y + 0.8, top, (z0 + z1) / 2, (z0 + z1) / 2 + 0.6)]


def curved(mat, width, y0, y1, z0, z1, steps, lean):
    """A magazine that curves forward as it goes down."""
    h = (y1 - y0) / steps
    return [mid(mat, width, y1 - h * (i + 1), y1 - h * i, z0 - lean * i * (i + 1) / 2, z1 - lean * i * (i + 1) / 2) for i in range(steps)]


def bolt(y, z, mat="steel_light"):
    """A bolt handle on the right-hand side."""
    return [box(mat, (6.1, y, z), (7, y + 0.7, z + 0.7)), box(mat, (5, y - 0.9, z - 0.1), (6.1, y + 0.2, z + 0.9))]


def notch(top, z0, z1, base, width=1.5, mat="steel"):
    """A rear sight: two posts to look between, as high as the one in front."""
    return [mid(mat, width, base, top - 0.5, z0, z1), box(mat, (8 - width / 2, top - 0.5, z0), (8 - 0.32, top, z1)), box(mat, (8 + 0.32, top - 0.5, z0), (8 + width / 2, top, z1))]


# sights: how high the line over them is, and how far back the nearer end of it, which is what the eye is brought to (the sniper rifle has a scope instead).
# muzzle: (y of the bore, z of the end, how wide the barrel is)
GUNS = {
    "pistol": dict(sights=(9.8, 11.6), muzzle=(8.3, 0.6, 1.2), tilt=12, boxes=[
        mid("steel", 2.4, 7.2, 9.3, 1, 12), mid("polymer", 2.1, 5.9, 7.2, 2, 11.9), *round_("steel_light", 1.2, 7.7, 8.9, 0.6, 1.2), mid("hole", 0.6, 8, 8.6, 0.55, 0.7),
        mid("polymer", 2.5, 7.6, 9.1, 9.3, 9.7), mid("polymer", 2.5, 7.6, 9.1, 10.1, 10.5), mid("polymer", 2.5, 7.6, 9.1, 10.9, 11.3),
        box("steel_light", (6.7, 8, 5.4), (7.2, 9.35, 7.4)), mid("steel_light", 0.5, 9.3, 9.8, 1.5, 2.1), *notch(9.8, 11, 11.6, 9.3, 1.4, "steel_light"),
        *grip("rubber", 2, 6.4, 0.6, 8.9, 11.7), mid("steel", 2.1, 0.1, 0.7, 8.9, 11.9, (-22.5, 6.4, 10.3)), *guard(4.6, 8.8, 5.9)]),
    "revolver": dict(sights=(10.5, 10.6), muzzle=(8.6, -3.5, 1.7), tilt=18, boxes=[
        *round_("nickel", 1.7, 7.8, 9.4, -3.5, 5.6), mid("nickel", 0.8, 9.3, 9.9, -3.2, 5.6), mid("nickel", 1.1, 6.9, 7.8, -0.6, 5.6), mid("hole", 0.7, 8.25, 8.95, -3.56, -3.4),
        mid("red", 0.5, 9.9, 10.5, -3, -1.8), mid("nickel", 1.9, 5.8, 6.6, 5.6, 11), mid("nickel", 1.9, 9.5, 10.1, 5.6, 11), mid("nickel", 2, 5.8, 10.1, 10, 11.4),
        *round_("steel_light", 3.4, 6.4, 9.6, 6.1, 9.8), mid("steel", 3.45, 7.7, 8.3, 6.6, 9), mid("steel", 0.7, 8.9, 10.2, 11.2, 12, (-22.5, 8.9, 11.6)), *notch(10.5, 10, 10.6, 10, 1.5, "nickel"),
        *grip("wood", 1.9, 6.8, 0.6, 9.6, 12), mid("brass", 2.0, 4, 4.6, 10.6, 11.2, (-22.5, 6.8, 10.8)), *guard(5.4, 9.2, 5.9)]),
    "judge_shotgun": dict(sights=(10.8, 10.6), muzzle=(8.5, -1.5, 2.5), tilt=18, boxes=[
        *round_("steel", 2.5, 7.3, 9.7, -1.5, 4.2), mid("steel", 1, 9.6, 10.2, -1.2, 4.2), mid("steel", 1.5, 6.4, 7.4, 0.4, 4.2), mid("hole", 1.4, 7.8, 9.2, -1.56, -1.4),
        mid("red", 0.5, 10.2, 10.8, -1, 0.2), mid("steel", 2.1, 5.6, 6.5, 4.2, 11), mid("steel", 2.1, 9.8, 10.4, 4.2, 11), mid("steel", 2.2, 5.6, 10.4, 10, 11.4),
        *round_("steel_light", 4, 6.3, 9.9, 4.6, 9.8), mid("steel", 4.05, 7.8, 8.4, 5.2, 9), mid("steel_light", 0.7, 9.1, 10.5, 11.2, 12, (-22.5, 9.1, 11.6)), *notch(10.8, 10, 10.6, 10.3, 1.6),
        *grip("rubber", 2.2, 6.8, 0.6, 9.4, 12.2), *guard(5.2, 9.2, 5.7)]),
    "submachine_gun": dict(sights=(10.9, 12.4), muzzle=(8, -6.5, 1.4), tilt=30, boxes=[
        mid("steel", 2.4, 6.2, 9.4, 1.5, 14), mid("steel_light", 1.4, 9.4, 9.8, 2, 13.5), *round_("polymer", 2.5, 6.6, 9.1, -3.2, 1.5), *round_("steel", 1.2, 7.4, 8.6, -5, -3.2),
        *round_("steel", 1.4, 7.3, 8.7, -6.5, -5), mid("hole", 0.7, 7.65, 8.35, -6.56, -6.4), mid("steel", 0.7, 9.1, 10.9, -3, -2.3), *notch(10.9, 11.6, 12.4, 9.8),
        box("steel_light", (6.7, 7.6, 5), (7, 8.8, 8.6)), *curved("steel", 1.5, -3, 6.2, 2.6, 5, 4, 0.22), mid("polymer", 1.9, 5, 6.2, 2.2, 5.4),
        *grip("polymer"), *guard(6, 9.4, 6.2), mid("steel", 0.9, 8.1, 8.9, 14, 20), mid("steel", 0.9, 5.4, 6.1, 14, 20), mid("polymer", 1.8, 6.1, 8.9, 13.6, 14.6), mid("rubber", 1.9, 3.8, 9.4, 20, 21.2)]),
    "assault_rifle": dict(sights=(11.3, 12.8), muzzle=(8, -13.6, 1.4), tilt=36, boxes=[
        mid("steel", 2.2, 7, 9.4, 2.6, 14), mid("steel", 2, 5.7, 7, 3.6, 14), mid("polymer", 1.5, 9.4, 9.9, -4.8, 14), *round_("polymer", 2.7, 6.6, 9.4, -5, 2.6),
        mid("steel", 2.75, 7.6, 8.1, -4.4, 2), *round_("steel", 1, 7.5, 8.5, -11.8, -5), *round_("steel", 1.5, 7.25, 8.75, -13.6, -11.8), mid("hole", 0.7, 7.65, 8.35, -13.66, -13.5),
        mid("steel", 0.8, 8.5, 11.3, -6.6, -5.8), *notch(11.3, 11.8, 12.8, 9.9), box("steel_light", (6.8, 7.6, 5.4), (7, 8.7, 8.8)),
        *curved("steel_light", 1.4, -1.6, 5.7, 3.9, 6.5, 3, 0.35), mid("steel", 1.9, 4.9, 5.7, 3.7, 6.8), *grip("polymer"), *guard(6.8, 9.6, 5.8, 1.7),
        *round_("steel", 1.3, 7.3, 8.7, 14, 18), mid("polymer", 2, 6.2, 9.2, 16.4, 21.2), mid("polymer", 1.9, 4, 6.2, 18.6, 21.2), mid("rubber", 2.05, 3.8, 9.3, 21.2, 21.9)]),
    "ak_rifle": dict(sights=(11, 3.6), muzzle=(7.8, -12.6, 1.2), tilt=36, boxes=[
        mid("steel", 2.2, 5.9, 8.8, 2.4, 14), mid("steel_light", 1.9, 8.8, 9.5, 3.4, 13.6), mid("wood_red", 2.5, 6.2, 8.4, -4, 2.4), mid("wood_red", 1.7, 8.6, 9.9, -3.2, 2), *round_("steel", 1, 8.8, 9.8, -5.4, -3.2),
        *round_("steel", 1, 7.3, 8.3, -11.4, -4), *round_("steel", 1.3, 7.1, 8.5, -12.6, -11.4), mid("hole", 0.7, 7.45, 8.15, -12.66, -12.5), mid("steel", 0.8, 8.3, 11, -10.9, -10.1),
        *notch(11, 2.6, 3.6, 9.5), *bolt(8, 6), *curved("steel", 1.5, -3.2, 5.9, 3.4, 6.2, 5, 0.3), *grip("wood_red", 1.8), *guard(6.8, 9.6, 5.9, 1.8),
        mid("wood_red", 1.8, 5.8, 8.6, 14, 16.4), mid("wood_red", 1.9, 5, 8.5, 16.4, 19), mid("wood_red", 1.9, 4.1, 8.4, 19, 21.6), mid("steel", 2, 4, 8.5, 21.6, 22.1)]),
    "light_machine_gun": dict(sights=(11.3, 12.4), muzzle=(8.2, -14.6, 1.7), tilt=36, boxes=[
        mid("steel", 2.8, 6, 9.6, 1.6, 14.4), mid("steel_light", 2.4, 9.6, 10.3, 2.4, 11), mid("polymer", 2.9, 6.4, 8.6, -4.4, 1.6), *round_("steel", 1.5, 7.5, 9, -13, 1.6), *round_("steel", 1.9, 7.3, 9.2, -14.6, -13),
        mid("hole", 0.9, 7.8, 8.7, -14.66, -14.5), mid("steel", 1, 6.4, 7.2, -9, -4.4), mid("steel", 0.8, 9, 11.3, -12.4, -11.6), *notch(11.3, 11.6, 12.4, 10.3),
        box("steel", (9.2, 9.7, 2.6), (10.2, 10.4, 3.2)), box("polymer", (9.8, 9.5, 2.4), (10.8, 10.5, 7)),                                             # carrying handle, folded to the side
        box("steel", (6.2, 0.4, -10.4), (6.9, 7, -9.7), (-22.5, 7, -10)), box("steel", (9.1, 0.4, -10.4), (9.8, 7, -9.7), (-22.5, 7, -10)),   # bipod
        mid("olive", 3.6, 0.4, 5.6, 2.2, 7.8), mid("steel", 2.2, 5.5, 6.1, 3, 7), *[box("brass", (6, 6.6 + 0.01 * i, 3.1 + i), (6.7, 7.2, 3.7 + i)) for i in range(4)],
        *grip("polymer", 2), *guard(8, 10, 6, 1.7), mid("polymer", 2.2, 5.8, 9.2, 14.4, 17.4), mid("polymer", 2.2, 4.2, 9.2, 17.4, 21.4), mid("rubber", 2.3, 4, 9.3, 21.4, 22.1)]),
    "sniper_rifle": dict(muzzle=(7.9, -15.6, 1.8), tilt=38, boxes=[
        *round_("steel", 1.3, 7.3, 8.5, -13.4, 2), *round_("steel", 1.9, 7, 8.8, -15.6, -13.4), mid("hole", 0.8, 7.5, 8.3, -15.66, -15.5), mid("steel", 2, 7, 8.9, 2, 13),
        mid("olive", 2.6, 5.6, 7.3, -4.4, 13), mid("olive", 2.3, 6.1, 7.4, -7, -4.4), *bolt(7.9, 10.6),
        *round_("steel", 1.9, 10.2, 12.1, 3, 12), *round_("steel", 2.8, 9.8, 12.5, -0.4, 3), *round_("steel", 2.5, 9.9, 12.4, 12, 14.4), mid("glass", 1.9, 10.3, 12, -0.5, -0.3), mid("glass", 1.7, 10.4, 11.9, 14.3, 14.5),
        mid("steel_light", 1, 12, 12.7, 7, 8.2), box("steel_light", (6.5, 10.7, 7), (7.1, 11.6, 8.2)), mid("steel_light", 1.2, 8.9, 10.3, 4, 5), mid("steel_light", 1.2, 8.9, 10.3, 10, 11),
        mid("steel", 1.7, 3.4, 5.7, 4, 7.4), *grip("olive", 2), *guard(7.6, 9.8, 5.7, 1.7),
        mid("olive", 2.1, 7, 8.6, 13, 21), mid("olive", 2.1, 4.2, 5.6, 15.6, 21), mid("olive", 2.1, 5.6, 7, 18, 21), mid("olive", 2.2, 8.6, 9.5, 15, 19.4), mid("rubber", 2.2, 4, 8.8, 21, 21.9)]),
    "hunting_rifle": dict(sights=(9.8, 2.4), muzzle=(8.3, -14.6, 1.1), tilt=38, boxes=[
        *round_("steel", 1.2, 7.7, 8.9, -14.6, 3), mid("hole", 0.6, 8, 8.6, -14.66, -14.5), mid("steel_light", 1.8, 7.3, 9.1, 3, 12), mid("steel", 0.6, 8.9, 9.8, -13.6, -12.6), *notch(9.8, 1.6, 2.4, 8.9, 1.4),
        mid("wood", 2.2, 5.9, 7.9, -7, 3), mid("wood_red", 2.25, 6, 7.4, -7.5, -6.4), mid("wood", 2.3, 5.5, 7.7, 3, 12.4), *bolt(8.2, 9.6),
        mid("wood", 2, 3.6, 7.2, 11, 13.8, (-22.5, 7.2, 12)), mid("wood", 1.9, 5, 7.9, 13, 16), mid("wood", 2, 4.2, 7.7, 16, 18.8), mid("wood", 2, 3.5, 7.5, 18.8, 21.6), mid("rubber", 2.1, 3.3, 7.6, 21.6, 22.3),
        mid("steel", 1.5, 5, 5.6, 4.4, 7.4), *guard(7.4, 10.6, 5.6, 1.6)]),
    "shotgun": dict(sights=(9.9, 13), muzzle=(8.6, -13.6, 1.5), tilt=36, boxes=[
        *round_("steel", 1.6, 7.8, 9.4, -13.6, 3), mid("hole", 0.9, 8.15, 9.05, -13.66, -13.5), *round_("steel", 1.4, 6.1, 7.5, -12, 3), mid("steel", 1, 7.2, 8, -11.6, -10.8), mid("brass", 0.5, 9.4, 9.9, -13, -12.4),
        mid("wood", 2.6, 5.5, 7.9, -7, -0.6), *[mid("wood_red", 2.7, 5.8, 7.6, z, z + 0.5) for z in (-6.2, -4.7, -3.2, -1.7)],
        mid("steel", 2.3, 5.6, 9.5, 3, 13), box("steel_light", (6.75, 7.4, 5), (7, 8.8, 9)), mid("wood", 1.9, 3.8, 8, 11.6, 14.2, (-22.5, 7.8, 13)),
        mid("wood", 1.9, 5, 8.3, 14, 16.4), mid("wood", 2, 4.2, 8.2, 16.4, 19), mid("wood", 2, 3.4, 8.1, 19, 21.6), mid("rubber", 2.1, 3.2, 8.2, 21.6, 22.4), *guard(7.4, 10.8, 5.7, 1.7)]),
    "clip_shotgun": dict(sights=(10.8, 12.6), muzzle=(7.9, -11.6, 1.9), tilt=34, boxes=[
        mid("steel", 2.5, 5.8, 9, 2.2, 14), mid("polymer", 2.1, 9, 9.7, 3.2, 13.6), mid("polymer", 2.9, 6, 8.9, -4.2, 2.2), *[mid("steel", 2.95, 6.9, 7.5, z, z + 1.2) for z in (-3.6, -1.8, 0)], mid("polymer", 1.7, 8.9, 9.9, -3.6, 1.8),
        *round_("steel", 1.7, 7, 8.7, -9.8, -4.2), *round_("steel", 2.1, 6.8, 8.9, -11.6, -9.8), mid("hole", 1, 7.4, 8.4, -11.66, -11.5), mid("steel", 0.8, 8.7, 10.8, -9.4, -8.6), *notch(10.8, 11.8, 12.6, 9.7),
        *bolt(8, 6), *curved("polymer", 2.2, -2.2, 5.8, 3, 7, 4, 0.3), mid("red", 2.25, 1.6, 2, 2.9, 6.2), *grip("rubber", 2), *guard(7.4, 9.8, 5.9, 1.7),
        mid("polymer", 1.6, 7, 8.6, 14, 20.6), mid("polymer", 1.5, 4.6, 5.6, 16.4, 20.6), mid("polymer", 1.5, 5.6, 7, 14, 15.6), mid("rubber", 2, 4, 9, 20.6, 21.6)]),
}


# the gap between its cylinder and barrel would let the bang out (Gun.silenceable)
LOUD = ("revolver", "judge_shotgun")


def silencer(gun):
    y, z, width = GUNS[gun]["muzzle"]
    w, long = width + 1, 5.5 if gun != "pistol" else 4.5
    long = min(long, z + 15.95)  # no model reaches past -16
    if long < 3: z, long = -16 + 3.9 + 0.05, 3.9  # a long barrel: it sits over the end
    return [*round_("polymer", w, y - w / 2, y + w / 2, z - long, z + 0.6), mid("steel_light", w + 0.06, y - w * 0.31, y + w * 0.31, z - long + 0.6, z - long + 1), mid("hole", 0.8, y - 0.4, y + 0.4, z - long - 0.04, z - long + 0.1)]


# ---- model JSON --------------------------------------------------------------------------------------------------------------------------------

def pieces(b):
    """A face shows at most a tile, so a longer box is cut up along the gun."""
    (x0, y0, z0), (x1, y1, z1) = b["a"], b["b"]
    n = max(1, math.ceil((z1 - z0) / 15))
    for i in range(n): yield (x0, y0, z0 + (z1 - z0) * i / n), (x1, y1, z0 + (z1 - z0) * (i + 1) / n), i == 0, i == n - 1


def faces(a, b, first, last):
    w, h, l = (b[i] - a[i] for i in range(3))
    f = {"up": [1, 1, 1 + w, 1 + l], "down": [1, 1, 1 + w, 1 + l], "west": [1, 0, 1 + l, h], "east": [1, 0, 1 + l, h]}
    if first: f["north"] = [1, 0, 1 + w, h]
    if last: f["south"] = [1, 0, 1 + w, h]
    return f


def r3(v): return round(v, 3) + 0.0


def model(boxes, display):
    used, elements = [], []
    for b in boxes:
        if b["mat"] not in used: used.append(b["mat"])
        for lo, hi, first, last in pieces(b):
            assert all(-16 <= c <= 32 for c in (*lo, *hi)), (b, "is too far out for a model")
            e = {"from": [r3(c) for c in lo], "to": [r3(c) for c in hi]}
            if b["turn"]: e["rotation"] = {"angle": b["turn"][0], "axis": "x", "origin": [8, r3(b["turn"][1]), r3(b["turn"][2])]}
            e["faces"] = {s: {"uv": [r3(c) for c in uv], "texture": "#" + b["mat"]} for s, uv in faces(lo, hi, first, last).items()}
            elements.append(e)
    return {"gui_light": "front", "textures": {**{m: f"gunner:item/gun/{m}" for m in used}, "particle": "gunner:item/gun/steel"}, "display": display, "elements": elements}


# ---- matrices, as the game multiplies them -------------------------------------------------------------------------------------------------------

def mul(a, b): return [[sum(a[i][k] * b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]
def many(*ms):
    out = ms[0]
    for m in ms[1:]: out = mul(out, m)
    return out
def move(x, y, z): return [[1, 0, 0, x], [0, 1, 0, y], [0, 0, 1, z], [0, 0, 0, 1]]
def size(x, y=None, z=None): return [[x, 0, 0, 0], [0, x if y is None else y, 0, 0], [0, 0, x if z is None else z, 0], [0, 0, 0, 1]]
def turn(axis, degrees):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    return {"x": [[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]], "y": [[c, 0, s, 0], [0, 1, 0, 0], [-s, 0, c, 0], [0, 0, 0, 1]], "z": [[c, -s, 0, 0], [s, c, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]}[axis]
def at(m, p): return tuple(sum(m[i][k] * p[k] for k in range(3)) + m[i][3] for i in range(3))


def angles(m):
    """A rotation as the x, y and z degrees of a display transform, which turns about z first."""
    y = math.asin(max(-1, min(1, m[0][2])))
    if abs(math.cos(y)) < 1e-6: return [0, math.degrees(y), math.degrees(math.atan2(m[1][0], m[1][1]))]
    return [math.degrees(math.atan2(-m[1][2], m[2][2])), math.degrees(y), math.degrees(math.atan2(-m[0][1], m[0][0]))]


def transform(d, left=False):
    """Display transform to matrix: what the game does to a model before drawing it, from pixels about the middle of the model to blocks."""
    (rx, ry, rz), t, s, k = d["rotation"], d["translation"], d["scale"], -1 if left else 1
    return many(move(k * t[0] / 16, t[1] / 16, t[2] / 16), turn("x", rx), turn("y", k * ry), turn("z", k * rz), size(*s), move(-.5, -.5, -.5), size(1 / 16))


def corners(boxes):
    for b in boxes:
        m = turned(b)
        for i in range(8): yield at(m, [(b["a"], b["b"])[i >> k & 1][k] for k in range(3)])


def turned(b):
    if not b["turn"]: return size(1)
    angle, y, z = b["turn"]
    return many(move(8, y, z), turn("x", angle), move(-8, -y, -z))


def fitted(boxes, rotation, room, most=9):
    """The whole gun in the middle of a square this many pixels wide."""
    lo, hi = [1e9] * 2, [-1e9] * 2
    for p in corners(boxes):
        q = at(rotation, [c - 8 for c in p])
        for i in range(2): lo[i], hi[i] = min(lo[i], q[i]), max(hi[i], q[i])
    s = min(most, room / max(hi[0] - lo[0], hi[1] - lo[1]))
    return s, [-(lo[i] + hi[i]) / 2 * s for i in range(2)]


HAND, OWN = 0.62, 0.66
# how far from the eye the nearer sight is, aimed
AIMED, AIMED_PISTOL = 0.5, 0.75
PAIRS = ("pistol", "revolver", "judge_shotgun")


def display(boxes, tilt, one_handed):
    side = many(turn("z", -tilt), turn("y", 90))
    back = mul(turn("y", 180), side)
    def d(rotation, translation, scale): return {"rotation": [r3(c) for c in rotation], "translation": [r3(c) for c in translation], "scale": [r3(scale)] * 3}
    s, (x, y) = fitted(boxes, side, 15.6, 1.2)
    gui = d(angles(side), [x, y, 0], s)
    level = turn("y", 90)
    s, (x, y) = fitted(boxes, level, 15, 0.85)
    fixed = d(angles(mul(turn("y", 180), level)), [-x, y, 0], s)
    off = [8 - g for g in GRIP]
    hand = d([0, 0, 0], [off[0] * HAND, off[1] * HAND - 1.4, off[2] * HAND + 0.3], HAND)
    # your own view: nearer the middle than a tool, and a long gun turned in a little
    own = d([0, 3 if one_handed else 4, 0], [off[0] * OWN - (1.6 if one_handed else 2.6), off[1] * OWN + 0.6, off[2] * OWN + (0.8 if one_handed else 0.2)], OWN)
    return {"gui": gui, "fixed": fixed, "ground": d([0, 0, 0], [0, 1, 0], 0.5), "thirdperson_righthand": hand, "firstperson_righthand": own}


def aimed(gun):
    """
    What brings the gun in your own hand up until you look along its sights: degrees about y, then a move in blocks, both before all else the game does to it.
    The sights come to lie straight ahead of the eye, the nearer one this far off.
    """
    if "sights" not in GUNS[gun]: return None
    boxes, pair = GUNS[gun]["boxes"], gun in PAIRS
    y, z = GUNS[gun]["sights"]
    d = display(boxes, 0, pair)["firstperson_righthand"]
    hand = many(move(.56, -.52, -.72), transform(d))
    back = turn("y", -d["rotation"][1])
    near = at(mul(back, hand), (8, y, z))
    return [r3(-d["rotation"][1])] + [round(c, 4) + 0.0 for c in (-near[0], -near[1], -(AIMED_PISTOL if pair else AIMED) - near[2])]


def build(gun):
    boxes = GUNS[gun]["boxes"]
    plain = display(boxes, GUNS[gun]["tilt"], gun in PAIRS)
    quiet = boxes + silencer(gun)
    return (boxes, plain), (quiet, display(quiet, GUNS[gun]["tilt"], gun in PAIRS))


def dump(path, o):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(o, separators=(",", ":")) + "\n")


def write():
    for name, rows in TILES.items(): png(ASSETS / f"textures/item/gun/{name}.png", rows)
    for gun in GUNS:
        (plain, shown), (quiet, quiet_shown) = build(gun)
        dump(ASSETS / f"models/item/{gun}.json", model(plain, shown))
        if gun in LOUD:
            (ASSETS / f"models/item/{gun}_silenced.json").unlink(missing_ok=True)
            dump(ASSETS / f"items/{gun}.json", {"model": {"type": "minecraft:model", "model": f"gunner:item/{gun}"}})
            continue
        dump(ASSETS / f"models/item/{gun}_silenced.json", model(quiet, quiet_shown))
        which = {"type": "minecraft:condition", "property": "minecraft:has_component", "component": "gunner:silenced",
                 "on_true": {"type": "minecraft:model", "model": f"gunner:item/{gun}_silenced"}, "on_false": {"type": "minecraft:model", "model": f"gunner:item/{gun}"}}
        dump(ASSETS / f"items/{gun}.json", {"model": which})
    dump(ASSETS / "aim.json", {gun: aimed(gun) for gun in GUNS if aimed(gun)})  # client/Sights reads it
    print("wrote", len(GUNS), "guns and", len(TILES), "materials")


# ---- pictures ------------------------------------------------------------------------------------------------------------------------------------

class Picture:
    def __init__(self, w, h, back):
        self.w, self.h, self.px, self.depth = w, h, [[back] * w for _ in range(h)], [[-1e9] * w for _ in range(h)]

    def quad(self, pts, uvs, tile, light):
        """Four corners (x, y on the picture, and a depth that grows toward the eye, with 1/w for perspective), two triangles."""
        for tri in ((0, 1, 2), (0, 2, 3)):
            (ax, ay, az, aw), (bx, by, bz, bw), (cx, cy, cz, cw) = (pts[i] for i in tri)
            area = (bx - ax) * (cy - ay) - (cx - ax) * (by - ay)
            if abs(area) < 1e-9: continue
            (au, av), (bu, bv), (cu, cv) = (uvs[i] for i in tri)
            for y in range(max(0, int(min(ay, by, cy))), min(self.h, int(max(ay, by, cy)) + 2)):
                for x in range(max(0, int(min(ax, bx, cx))), min(self.w, int(max(ax, bx, cx)) + 2)):
                    px, py = x + .5, y + .5
                    b = ((px - ax) * (cy - ay) - (cx - ax) * (py - ay)) / area
                    c = ((bx - ax) * (py - ay) - (px - ax) * (by - ay)) / area
                    a = 1 - b - c
                    if a < -1e-6 or b < -1e-6 or c < -1e-6: continue
                    z = a * az + b * bz + c * cz
                    if z <= self.depth[y][x]: continue
                    w = a * aw + b * bw + c * cw
                    u, v = (a * au * aw + b * bu * bw + c * cu * cw) / w, (a * av * aw + b * bv * bw + c * cv * cw) / w
                    p = tile[min(len(tile) - 1, max(0, int(v)))][min(len(tile[0]) - 1, max(0, int(u)))] if isinstance(tile, list) else tile
                    if not p[3]: continue
                    self.depth[y][x] = z
                    self.px[y][x] = (*(min(255, int(k * light)) for k in p[:3]), 255)


CORNERS = {"up": ((0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)), "down": ((0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)), "north": ((1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)),
           "south": ((0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)), "west": ((0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)), "east": ((1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0))}
LIGHTS = [(0.2, 1, -0.7), (-0.2, 1, 0.7)]


def draw(pic, boxes, m, project, flat=False):
    """m takes model pixels to the eye's blocks (x right, y up, -z ahead)."""
    for b in boxes:
        whole = mul(m, turned(b))
        for a, c, first, last in pieces(b):
            for side, (u0, v0, u1, v1) in faces(a, c, first, last).items():
                pts = [at(whole, [(a, c)[k[i]][i] for i in range(3)]) for k in CORNERS[side]]
                n = cross(sub(pts[1], pts[0]), sub(pts[2], pts[0]))
                length = math.sqrt(sum(k * k for k in n)) or 1
                n = [k / length for k in n]
                light = 1 if flat else min(1, 0.4 + 0.6 * sum(max(0, sum(p * q for p, q in zip(n, l)) / math.sqrt(sum(q * q for q in l))) for l in LIGHTS))
                shown = [project(p) for p in pts]
                if any(s is None for s in shown): continue
                # seen from behind
                if sum((shown[i][0] * shown[(i + 1) % 4][1] - shown[(i + 1) % 4][0] * shown[i][1]) for i in range(4)) > 0: continue
                pic.quad(shown, [(u0, v0), (u0, v1), (u1, v1), (u1, v0)], TILES.get(b["mat"]) or b["mat"], light)


def sub(a, b): return [p - q for p, q in zip(a, b)]
def cross(a, b): return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]


def flat_view(w, h, blocks, cx=0, cy=0):
    k = h / blocks
    return lambda p: (w / 2 + (p[0] - cx) * k, h / 2 - (p[1] - cy) * k, p[2], 1)


def lens(w, h, fov):
    k = h / 2 / math.tan(math.radians(fov / 2))
    return lambda p: None if p[2] > -0.05 else (w / 2 - p[0] / p[2] * k, h / 2 + p[1] / p[2] * k, 1 / -p[2], 1 / -p[2])


def slot(boxes, shown, px):
    """A slot of the inventory, this many pixels wide, drawn four times as fine and averaged."""
    pic = Picture(px, px, (139, 139, 139, 255))
    draw(pic, boxes, transform(shown["gui"]), flat_view(px, px, 1), True)
    return pic.px


def own_view(boxes, shown, pair, w=400, h=225, aim=None):
    pic = Picture(w, h, (120, 160, 200, 255))
    if aim:
        draw(pic, boxes, many(move(*aim[1:]), turn("y", aim[0]), move(.56, -.52, -.72), transform(shown["firstperson_righthand"])), lens(w, h, 70))
        pic.px[h // 2][w // 2] = (255, 255, 255, 255)
        return pic.px
    for k in (1, -1) if pair else (1,):
        draw(pic, boxes, many(move(k * .56, -.52, -.72), transform(shown["firstperson_righthand"], k < 0)), lens(w, h, 70))
    for i in range(-5, 6):
        for x, y in ((w // 2 + i, h // 2), (w // 2, h // 2 + i)): pic.px[y][x] = (255, 255, 255, 255)
    return pic.px


SKIN, SHIRT, PANTS = (190, 140, 110, 255), (70, 130, 150, 255), (60, 60, 120, 255)


def body(color, a, b): return {"mat": color, "a": a, "b": b, "turn": None}


def their_view(boxes, shown, pair, yaw, w=260, h=225):
    """A player aiming level, by the numbers of PlayerEntityModel, CrossbowPosing.hold and HeldItemFeatureRenderer."""
    pic = Picture(w, h, (150, 180, 140, 255))
    world = many(move(0, -.15, -2), turn("y", yaw), size(.9375), size(-1, -1, 1), move(0, -.5, 0), size(1 / 16))
    view = flat_view(w, h, 2.3)
    draw(pic, [body(SKIN, (-4, -8, -4), (4, 0, 4)), body(SHIRT, (-4, 0, -2), (4, 12, 2)), body(PANTS, (-4, 12, -2), (0, 24, 2)), body(PANTS, (0, 12, -2), (4, 24, 2))], world, view)
    rad = 180 / math.pi
    poses = [((-5, 2, 0), -90, -.06 * rad, 1), ((5, 2, 0), -90, .06 * rad, -1)] if pair else [((-5, 2, 0), -90 + .1 * rad, -.3 * rad, 1), ((5, 2, 0), -1.5 * rad, .6 * rad, 0)]
    for (x, y, z), pitch, turn_y, hand in poses:
        arm = many(world, move(x, y, z), turn("y", turn_y), turn("x", pitch))
        draw(pic, [body(SKIN, (-3, 4, -2) if x < 0 else (-1, 4, -2), (1, 10, 2) if x < 0 else (3, 10, 2)), body(SHIRT, (-3, -2, -2) if x < 0 else (-1, -2, -2), (1, 4, 2) if x < 0 else (3, 4, 2))], arm, view)
        if hand:
            held = many(arm, size(16), turn("x", -90), turn("y", 180), move(hand / 16, .125, -.625), transform(shown["thirdperson_righthand"], hand < 0))
            draw(pic, boxes, held, view)
    return pic.px


def ground_view(boxes, shown, w=160, h=112):
    pic = Picture(w, h, (110, 150, 90, 255))
    draw(pic, boxes, many(move(0, -.1, -2), turn("x", 25), turn("y", 55), transform(shown["ground"])), flat_view(w, h, .9))
    return pic.px


def grow(rows, k): return [[p for p in row for _ in range(k)] for row in rows for _ in range(k)]


def shrink(rows, k): return [[tuple(sum(rows[y * k + j][x * k + i][c] for i in range(k) for j in range(k)) // (k * k) for c in range(4)) for x in range(len(rows[0]) // k)] for y in range(len(rows) // k)]


def beside(pictures, gap=4, back=(40, 40, 44, 255)):
    h = max(len(p) for p in pictures)
    out = [[] for _ in range(h)]
    for p in pictures:
        for y in range(h): out[y] += (list(p[y]) if y < len(p) else [back] * len(p[0])) + [back] * gap
    return out


def below(pictures, gap=4, back=(40, 40, 44, 255)):
    w = max(len(p[0]) for p in pictures)
    out = []
    for p in pictures: out += [list(r) + [back] * (w - len(r)) for r in p] + [[back] * w for _ in range(gap)]
    return out


def preview(where, only):
    slots = []
    for gun in only or GUNS:
        (plain, shown), (quiet, quiet_shown) = build(gun)
        if gun in LOUD: quiet, quiet_shown = plain, shown
        pair = gun in PAIRS
        big = slot(plain, shown, 224)
        sheet = [beside([big, own_view(plain, shown, False), their_view(plain, shown, False, 140), their_view(plain, shown, False, 90)]),
                 beside([slot(quiet, quiet_shown, 224), own_view(quiet, quiet_shown, pair), their_view(quiet, quiet_shown, pair, 215), below([ground_view(plain, shown), grow(slot(plain, shown, 32), 3)])])]
        if aimed(gun): png(where / f"{gun}_aimed.png", own_view(plain, shown, False, 800, 450, aimed(gun)))
        png(where / f"{gun}.png", below(sheet))
        slots.append(beside([grow(slot(plain, shown, 48), 2), grow(slot(quiet, quiet_shown, 48), 2)]))
        print("drew", where / f"{gun}.png")
    if not only: png(where / "inventory.png", below([beside(slots[i:i + 4]) for i in range(0, len(slots), 4)]))


if __name__ == "__main__":
    write()
    if "--preview" in sys.argv:
        i = sys.argv.index("--preview")
        preview(Path(sys.argv[i + 1]), sys.argv[i + 2:])
