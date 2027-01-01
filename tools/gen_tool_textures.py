#!/usr/bin/env python3
"""Generate the egg net, gene editor and genome scanner item textures (stdlib only; the scanner is drawn in handhelds.py). Edit the ART here and re-run; don't hand-edit the PNGs."""
import struct, zlib
from pathlib import Path
import handhelds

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

# Gene editor: electronic scissors. Steel blades open to the top right around a gold pivot; the handles are a dark
# electronic grip with a cyan status light and a magenta gene strip. Pixels are placed by coordinate, then outlined.
GENE_COLORS = {".": (0, 0, 0, 0), "o": (0x1C, 0x20, 0x26, 255), "s": (0xE6, 0xEC, 0xF2, 255), "d": (0x86, 0x92, 0x9E, 255),
               "y": (0xF4, 0xC8, 0x3C, 255), "b": (0x34, 0x3C, 0x4A, 255), "h": (0x5E, 0x6A, 0x7E, 255),
               "c": (0x48, 0xF0, 0xE8, 255), "p": (0xE8, 0x48, 0xF0, 255)}


def scissors():
    g = [["."] * 16 for _ in range(16)]
    def put(x, y, c):
        if 0 <= x < 16 and 0 <= y < 16: g[y][x] = c
    # blade A: shallow, out to the right, edge below
    for x, y in [(7, 9), (8, 9), (9, 8), (10, 8), (11, 7), (12, 7), (13, 6), (14, 6)]:
        put(x, y + 1, "d"); put(x, y, "s")
    put(15, 5, "s")
    # blade B: steep, up, edge on the right
    for x, y in [(6, 8), (6, 7), (7, 6), (7, 5), (8, 4), (8, 3), (9, 2), (9, 1)]:
        put(x + 1, y, "d"); put(x, y, "s")
    put(10, 0, "s")
    # two finger rings in a dark electronic housing, joined to the pivot by short shanks
    for x, y in [(1, 11), (2, 11), (3, 11), (1, 12), (3, 12), (1, 13), (2, 13), (3, 13)]: put(x, y, "b")
    for x, y in [(4, 13), (5, 13), (6, 13), (4, 14), (6, 14), (4, 15), (5, 15), (6, 15)]: put(x, y, "b")
    for x, y in [(1, 11), (1, 12), (4, 13), (4, 14)]: put(x, y, "h")
    for x, y in [(4, 10), (5, 10), (6, 10), (6, 11), (6, 12)]: put(x, y, "h")
    put(2, 11, "c"); put(3, 13, "c")  # status lights
    put(5, 13, "p"); put(5, 10, "p")  # gene strip
    put(6, 9, "y")  # pivot
    out = [row[:] for row in g]
    for y in range(16):
        for x in range(16):
            if g[y][x] == "." and any(0 <= x + dx < 16 and 0 <= y + dy < 16 and g[y + dy][x + dx] != "."
                                      for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                out[y][x] = "o"
    return ["".join(r) for r in out]


GENE = scissors()


def chunk(tag, body):
    return struct.pack(">I", len(body)) + tag + body + struct.pack(">I", zlib.crc32(tag + body))


def write(name, art, colors):
    assert len(art) == 16 and all(len(r) == 16 for r in art), name
    png(name, [[colors[c] for c in row] for row in art])


def png(name, rows):
    raw = b"".join(b"\0" + bytes(v for color in row for v in color) for row in rows)
    (OUT / f"{name}.png").write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, len(rows), 8, 6, 0, 0, 0))
                                     + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))


write("egg_net", NET, NET_COLORS)
write("gene_editor", GENE, GENE_COLORS)
png("genome_scanner", [[handhelds.scanner(x, y, f) for x in range(16)] for f in range(handhelds.FRAMES) for y in range(16)])
(OUT / "genome_scanner.png.mcmeta").write_text('{ "animation": { "frametime": %d } }\n' % handhelds.TICKS)
