#!/usr/bin/env python3
"""Generate the incubator's empty-slot silhouettes (stdlib only), like vanilla's empty armor-slot outlines.

Each silhouette is the alpha outline of a real vanilla item texture filled with one flat colour, so an empty slot hints
"put this kind of item here" without looking like an item that is already there.

    python3 tools/gen_slot_icons.py [--sheet out.png]    # sheet needs ImageMagick
"""
import glob, subprocess, sys, zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_item_textures import ROOT, read_png, write_png  # noqa: E402

OUT = ROOT / "mods/cheloniculture/src/main/resources/assets/cheloniculture/textures/gui"
COLOR = (0x7E, 0x5C, 0x40, 255)   # a step lighter than the slot background (#4A3322) so it reads, but stays quiet
SOURCES = {                        # silhouette name -> vanilla item textures whose outlines are merged
    "slot_name_tag": ["name_tag"],
    "slot_potion": ["potion", "potion_overlay"],
    "slot_fuel": ["coal"],
}


def main():
    jar = glob.glob(str(ROOT / ".gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged-*/*/minecraft-merged-*-v2.jar"))
    if not jar: sys.exit("Minecraft jar not found; run ./gradlew :cheloniculture:genSources once first")
    z = zipfile.ZipFile(jar[0])
    for name, parts in SOURCES.items():
        mask = [[False] * 16 for _ in range(16)]
        for part in parts:
            w, h, px = read_png(z.read(f"assets/minecraft/textures/item/{part}.png"))
            for y in range(16):
                for x in range(16):
                    if px[y][x][3] > 0: mask[y][x] = True
        write_png(OUT / f"{name}.png", 16, 16, [[COLOR if mask[y][x] else (0, 0, 0, 0) for x in range(16)] for y in range(16)])
        print("wrote", f"{name}.png")
    if "--sheet" in sys.argv:
        files = [str(OUT / f"{n}.png") for n in SOURCES]
        subprocess.run(["magick", "-background", "#4A3322", "-filter", "point", *files, "+append", "-resize", "1000%", sys.argv[sys.argv.index("--sheet") + 1]], check=True)


if __name__ == "__main__":
    main()
