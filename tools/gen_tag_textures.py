#!/usr/bin/env python3
"""Generate the ear-tag entity texture and the Tagging Pliers icon, in the vanilla name tag's colour scheme (stdlib only).

    python3 tools/gen_tag_textures.py
Palette below is sampled from vanilla's item/name_tag.png: parchment tan, dark brown outline, grey-brown speckles, silver loop.
"""
import struct, zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "mods/cheloniculture/src/main/resources/assets/cheloniculture/textures"

def c(h): return ((h >> 16) & 255, (h >> 8) & 255, h & 255, 255)

TAN, TAN_D = c(0xE6C78C), c(0xCEAC6D)             # parchment
BROWN = c(0x5C4417)                                # outline
INK, INK_D = c(0x7A7162), c(0x6A6152)              # speckles
SILVER, SILVER_M, SILVER_D, BLUE = c(0xE0EFEF), c(0xADBCBC), c(0x8D9B9F), c(0x5A8499)   # loop
STEEL, STEEL_D = c(0xD4DCE2), c(0x8A949C)          # pliers metal
RED, RED_D, PIV = c(0xD83C34), c(0x982226), c(0x3C444A)


def write_png(path, w, h, px):
    raw = b"".join(b"\x00" + b"".join(bytes(px(x, y)) for x in range(w)) for y in range(h))
    def ch(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)) + ch(b"IDAT", zlib.compress(raw, 9)) + ch(b"IEND", b""))


def entity_tag(x, y):
    """16x16 sheet. uv(0,0): the tab box (2 x 2.2 x 3 -> 10 x 5.2 px). uv(0,8): the silver clip box (1 x 0.5 x 1 -> 4 x 1.5 px)."""
    if y < 6 and x < 10:                       # tab: parchment, brown rim, a few ink speckles
        if x in (0, 9) or y in (0, 5): return BROWN
        h = (x * 7 + y * 13) % 9
        return INK if h == 0 else INK_D if h == 4 else TAN_D if (x + y) % 3 == 0 else TAN
    if 8 <= y < 10 and x < 4:                  # clip: silver loop with the vanilla blue-grey shadow
        return SILVER if y == 8 and x < 2 else SILVER_M if y == 8 else SILVER_D if x < 2 else BLUE
    return TAN


def pliers():
    g = {}
    def put(x, y, col):
        if 0 <= x < 16 and 0 <= y < 16: g[(x, y)] = col
    def line(a, b):
        (x0, y0), (x1, y1) = a, b; n = max(abs(x1 - x0), abs(y1 - y0))
        return [(round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n)) for i in range(n + 1)]
    P = (8, 8)
    for end, off in (((1, 12), (0, 1)), ((4, 15), (1, 0))):          # handles with red grips
        pts = line(P, end)
        for i, (x, y) in enumerate(pts):
            grip = i > len(pts) * 0.45
            put(x, y, RED if grip else STEEL); put(x + off[0], y + off[1], RED_D if grip else STEEL_D)
    for end, off in (((12, 3), (1, 0)), ((13, 6), (0, 1))):          # jaws
        for x, y in line(P, end):
            put(x, y, STEEL); put(x + off[0], y + off[1], STEEL_D)
    for x, y, col in ((13, 3, TAN), (14, 3, TAN), (13, 4, TAN_D), (14, 4, BROWN), (13, 5, TAN_D), (14, 5, BROWN), (12, 4, BROWN),
                      (12, 2, SILVER), (13, 2, SILVER_M), (14, 2, SILVER_D)):   # name-tag-coloured tag in the jaws, silver loop on top
        put(x, y, col)
    put(8, 8, PIV); put(9, 8, PIV); put(8, 9, PIV)
    return lambda x, y: g.get((x, y), (0, 0, 0, 0))


if __name__ == "__main__":
    write_png(TEX / "entity/turtle/tag.png", 16, 16, entity_tag)
    write_png(TEX / "item/tagging_pliers.png", 16, 16, pliers())
    print("wrote entity/turtle/tag.png and item/tagging_pliers.png")
