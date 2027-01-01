#!/usr/bin/env python3
"""Draws every stage and frame of the handheld instruments (tools/handhelds.py), enlarged, beside vanilla items. Needs Pillow.

    python3 tools/handhelds_sheet.py <out.png> [out.gif] [folder with vanilla item textures] [an older handhelds.py, to compare with]
"""
import importlib.util, sys
from pathlib import Path
from PIL import Image, ImageDraw
import handhelds as h

SLOT, Z = (139, 139, 139, 255), 6


def picture(fs, f):
    im = Image.new("RGBA", (16, 16))
    for fn in fs: im.alpha_composite(layer(fn, f))
    return im


def layer(fn, f):
    im = Image.new("RGBA", (16, 16))
    im.putdata([fn(x, y, f) for y in range(16) for x in range(16)])
    return im




def rows(h):
    return [("scanner", [h.scanner])] + [(f"data: core {s}, lights {n}", [h.data_body, h.data_lights(n), h.data_core(s)]) for s, n in ((0, 0), (1, 1), (2, 3), (3, 5), (4, 7), (5, 8))] + [
        ("link", [h.linking(False)]), ("link, first bridge chosen", [h.linking(True)])]


ROWS, OLD = rows(h), []
if len(sys.argv) > 4:
    spec = importlib.util.spec_from_file_location("older", sys.argv[4])
    older = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(older)
    OLD = rows(older)
vanilla = [Image.open(p).convert("RGBA") for n in ("spyglass", "recovery_compass_00", "brush", "clock_00", "diamond_pickaxe") for p in [Path(sys.argv[3]) / f"{n}.png"] if p.exists()] if len(sys.argv) > 3 else []


def put(sheet, im, x, y, z):
    sheet.paste(SLOT, (x, y, x + 18 * z, y + 18 * z))
    sheet.alpha_composite(im.resize((16 * z, 16 * z), 0), (x + z, y + z))


sheet = Image.new("RGBA", (h.FRAMES * 19 * Z + 20, len(ROWS) * (19 * Z + 14) + 14 + 150 * (2 if OLD else 1) + 10), (40, 42, 48, 255))
draw = ImageDraw.Draw(sheet)
for i, (name, fs) in enumerate(ROWS):
    y = 10 + i * (19 * Z + 14)
    draw.text((10, y - 2), name, fill="white")
    for f in range(h.FRAMES): put(sheet, picture(fs, f), 10 + f * 19 * Z, y + 10, Z)
y = len(ROWS) * (19 * Z + 14) + 14
for k, line in enumerate([[picture(fs, 3) for _, fs in ROWS] + vanilla] + ([[picture(fs, 3) for _, fs in OLD]] if OLD else [])):
    draw.text((10, y + k * 150 - 2), "before" if k else "now, beside vanilla", fill="white")
    for i, im in enumerate(line):
        put(sheet, im, 10 + i * 19 * 5, y + 12 + k * 150, 5)
        put(sheet, im, 10 + i * 40, y + 108 + k * 150, 2)
sheet.save(sys.argv[1])
if len(sys.argv) > 2:
    gif = []
    for f in range(h.FRAMES):
        g = Image.new("RGBA", (len(ROWS) * 19 * 8 + 8, 19 * 8 + 8), (40, 42, 48, 255))
        for i, (_, fs) in enumerate(ROWS): put(g, picture(fs, f), 8 + i * 19 * 8, 8, 8)
        gif.append(g.convert("RGB"))
    gif[0].save(sys.argv[2], save_all=True, append_images=gif[1:], duration=150, loop=0)
