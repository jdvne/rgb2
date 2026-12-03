#!/usr/bin/env python3
"""Generate the goading rod item texture: a stick with a red rag tied to its tip (stdlib only)."""
import struct, zlib
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "mods/cheloniculture/src/main/resources/assets/cheloniculture/textures/item/goading_rod.png"
COLORS = {".": (0, 0, 0, 0), "o": (0x3C, 0x2A, 0x12, 255), "w": (0x89, 0x67, 0x27, 255),
          "d": (0x6E, 0x10, 0x16, 255), "r": (0xB8, 0x22, 0x2A, 255), "l": (0xE8, 0x4A, 0x48, 255)}
ART = [
    "................",
    "..........ddd...",
    ".........drlld..",
    ".........drrlld.",
    "..........drrrd.",
    "..........wddrd.",
    ".........wo..dd.",
    "........wo......",
    ".......wo.......",
    "......wo........",
    ".....wo.........",
    "....wo..........",
    "...wo...........",
    "..wo............",
    ".wo.............",
    "................",
]


def chunk(tag, body):
    return struct.pack(">I", len(body)) + tag + body + struct.pack(">I", zlib.crc32(tag + body))


raw = b"".join(b"\0" + bytes(v for c in row for v in COLORS[c]) for row in ART)
OUT.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))
