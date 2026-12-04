#!/usr/bin/env python3
"""Generate the egg net and gene editor item textures (stdlib only). Edit the ART here and re-run; don't hand-edit the PNGs."""
import struct, zlib
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "mods/cheloniculture/src/main/resources/assets/cheloniculture/textures/item"

# Egg net: a wooden handle into a round hoop with a string mesh.
NET_COLORS = {".": (0, 0, 0, 0), "o": (0x3C, 0x2A, 0x12, 255), "w": (0x89, 0x67, 0x27, 255),
              "h": (0x5A, 0x40, 0x1C, 255), "s": (0xE8, 0xE4, 0xD8, 255), "m": (0xB8, 0xB2, 0xA2, 255)}
NET = [
    "................",
    "........hhhh....",
    "......hhsmsmhh..",
    ".....hmsmsmsmh..",
    ".....hsmsmsmsmh.",
    "....hmsmsmsmsmh.",
    "....hsmsmsmsmsh.",
    "....hmsmsmsmsh..",
    ".....hsmsmsmh...",
    "....wohhmsmhh...",
    "...wo...hhh.....",
    "..wo............",
    ".wo.............",
    "wo..............",
    "o...............",
    "................",
]

# Gene editor: a glass syringe holding a glowing double helix, with a gold plunger.
GENE_COLORS = {".": (0, 0, 0, 0), "g": (0xD8, 0xF0, 0xF0, 255), "e": (0x7C, 0x9C, 0xA4, 255),
               "p": (0xE0, 0x40, 0xE8, 255), "c": (0x40, 0xE0, 0xD8, 255), "y": (0xF4, 0xC8, 0x3C, 255),
               "d": (0xA0, 0x7C, 0x1C, 255), "n": (0x9C, 0xA4, 0xB0, 255)}
GENE = [
    "..............yd",
    ".............yd.",
    "............yd..",
    "...........ddd..",
    "..........egge..",
    ".........epcge..",
    "........egcpe...",
    ".......epgpce...",
    "......egcge.....",
    ".....epcpe......",
    "....egpge.......",
    "...eeggee.......",
    "...eee..........",
    "..n.............",
    ".n..............",
    "n...............",
]


def chunk(tag, body):
    return struct.pack(">I", len(body)) + tag + body + struct.pack(">I", zlib.crc32(tag + body))


def write(name, art, colors):
    assert len(art) == 16 and all(len(r) == 16 for r in art), name
    raw = b"".join(b"\0" + bytes(v for c in row for v in colors[c]) for row in art)
    (OUT / f"{name}.png").write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
                                     + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))


write("egg_net", NET, NET_COLORS)
write("gene_editor", GENE, GENE_COLORS)
