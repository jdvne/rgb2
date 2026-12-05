#!/usr/bin/env python3
"""Generate the machines' empty-slot silhouettes (incubator, nursery, tide gate, mining turtle fuel) (stdlib only), like vanilla's empty armor-slot outlines.

Each silhouette is the alpha outline of a real vanilla item texture filled with one flat color, so an empty slot hints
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
    "slot_biome": ["mod:biome_sample"],
    "slot_dye": ["white_dye"],
}


# machine GUIs (deep teal slots): a darker outline. Sources starting with "mod:" are this mod's own item textures.
TEAL = (0x2C, 0x55, 0x5E, 255)
MACHINE = {"slot_nursery_biome": "mod:biome_sample", "slot_nursery_dye": "white_dye", "slot_seagrass": "seagrass", "slot_pearl": "mod:pearl", "slot_carrier": "mod:turtle_carrier"}


# plain vanilla-style slots (gray, like the empty armor slots): a darker gray outline.
GRAY = (0x6E, 0x6E, 0x6E, 255)
PLAIN = {"slot_kelp": "kelp"}


def machine_icons(z):
    for name, source in MACHINE.items():
        data = (OUT.parent / "item" / f"{source[4:]}.png").read_bytes() if source.startswith("mod:") else z.read(f"assets/minecraft/textures/item/{source}.png")
        w, h, px = read_png(data)
        write_png(OUT / f"{name}.png", 16, 16, [[TEAL if px[y][x][3] > 0 else (0, 0, 0, 0) for x in range(16)] for y in range(16)])
        print("wrote", f"{name}.png")


def main():
    jar = glob.glob(str(ROOT / ".gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged-*/*/minecraft-merged-*-v2.jar"))
    if not jar: sys.exit("Minecraft jar not found; run ./gradlew :cheloniculture:genSources once first")
    z = zipfile.ZipFile(jar[0])
    for name, parts in SOURCES.items():
        mask = [[False] * 16 for _ in range(16)]
        for part in parts:
            data = (OUT.parent / "item" / f"{part[4:]}.png").read_bytes() if part.startswith("mod:") else z.read(f"assets/minecraft/textures/item/{part}.png")
            w, h, px = read_png(data)
            for y in range(16):
                for x in range(16):
                    if px[y][x][3] > 0: mask[y][x] = True
        write_png(OUT / f"{name}.png", 16, 16, [[COLOR if mask[y][x] else (0, 0, 0, 0) for x in range(16)] for y in range(16)])
        print("wrote", f"{name}.png")
    machine_icons(z)
    for name, source in PLAIN.items():
        w, h, px = read_png(z.read(f"assets/minecraft/textures/item/{source}.png"))
        write_png(OUT / f"{name}.png", 16, 16, [[GRAY if px[y][x][3] > 0 else (0, 0, 0, 0) for x in range(16)] for y in range(16)])
        print("wrote", f"{name}.png")
    if "--sheet" in sys.argv:
        files = [str(OUT / f"{n}.png") for n in SOURCES]
        subprocess.run(["magick", "-background", "#4A3322", "-filter", "point", *files, "+append", "-resize", "1000%", sys.argv[sys.argv.index("--sheet") + 1]], check=True)


if __name__ == "__main__":
    main()
