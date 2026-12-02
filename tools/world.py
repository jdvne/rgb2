#!/usr/bin/env python3
"""Edit a world's level.dat in place (no regeneration): world.py creative <world dir>

Sets creative mode, cheats on, peaceful difficulty. Keeps a backup as level.dat_devbak. Binary-patches the three
tags (GameType int, allowCommands byte, Difficulty byte) so no NBT library is needed.
"""
import gzip, shutil, sys
from pathlib import Path

PATCHES = [  # (tag type, name, size, new value)
    (3, "GameType", 4, 1),          # 1 = creative
    (1, "allowCommands", 1, 1),     # cheats
    (1, "Difficulty", 1, 0),        # peaceful
]


def patch(data: bytes) -> bytes:
    out = bytearray(data)
    for ttype, name, size, value in PATCHES:
        key = bytes([ttype]) + len(name).to_bytes(2, "big") + name.encode()
        i = out.find(key)
        if i < 0:
            sys.exit(f"tag {name} not found in level.dat")
        start = i + len(key)
        out[start:start + size] = value.to_bytes(size, "big")
    return bytes(out)


def main():
    if len(sys.argv) != 3 or sys.argv[1] != "creative":
        sys.exit(__doc__)
    level = Path(sys.argv[2]) / "level.dat"
    if not level.exists():
        sys.exit(f"{level} not found")
    bak = level.with_name("level.dat_devbak")
    if not bak.exists():
        shutil.copy2(level, bak)
    level.write_bytes(gzip.compress(patch(gzip.decompress(level.read_bytes()))))
    print(f"{level.parent.name}: creative mode, cheats on, peaceful")


if __name__ == "__main__":
    main()
