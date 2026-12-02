#!/usr/bin/env python3
"""Scaffold a new mod or synergy module.   scaffold.py mod <id> "Display Name"   |   scaffold.py synergy <modA> <modB>
A synergy side that is not one of ours is written <modrinth-slug>:<fabric-mod-id>, e.g. rei:roughlyenoughitems."""
import json, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def pascal(s): return "".join(p.capitalize() for p in re.split(r"[_-]", s))


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)


def make(kind, mid, name, desc, depends, init_extra="", external=()):
    if not re.fullmatch(r"[a-z][a-z0-9_]{1,63}", mid):
        sys.exit("id must be lowercase letters/digits/underscores, e.g. 'turtle_tech'")
    base = ROOT / kind / mid
    if base.exists():
        sys.exit(f"{base} already exists")
    pkg = f"org.devines.{mid}"
    cls = pascal(mid)
    res, java = base / "src/main/resources", base / "src/main/java" / pkg.replace(".", "/")
    write(base / "build.gradle", 'apply from: "${rootProject.projectDir}/gradle/mod.gradle"\n' + (
        "\ndependencies {\n" + "".join(f"\timplementation project(path: ':{d}', configuration: 'namedElements')\n" for d in depends if d != "packcore" and d not in dict(external).values()) + "}\n" if kind == "synergies" else ""))
    deps = {"fabricloader": ">=0.16.0", "minecraft": "~1.21.4", "java": ">=21", "fabric-api": "*", "packcore": "*", **{d: "*" for d in depends}}
    fmj = {"schemaVersion": 1, "id": mid, "version": "${version}", "name": name, "description": desc,
           "authors": ["Josh"], "license": "MIT", "environment": "*", "entrypoints": {"main": [f"{pkg}.{cls}"]}, "depends": deps}
    if external:
        fmj["custom"] = {"rgb2:external": [slug for slug, _ in external]}
    write(res / "fabric.mod.json", json.dumps(fmj, indent="\t") + "\n")
    write(java / f"{cls}.java", f"""package {pkg};

import net.fabricmc.api.ModInitializer;
import org.devines.packcore.PackCore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class {cls} implements ModInitializer {{
	public static final String MOD_ID = "{mid}";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {{
		if (!PackCore.isEnabled(MOD_ID)) return;
{init_extra}		LOGGER.info("{name} loaded");
	}}
}}
""")
    write(res / "assets" / mid / "lang" / "en_us.json", "{\n}\n")
    return base


def enable_in_packs(mid):
    for p in (ROOT / "packs").glob("*.json"):
        if p.name.endswith(".lock.json"): continue
        data = json.loads(p.read_text())
        if p.stem == "default":
            data.setdefault("mods", {})[mid] = True
            p.write_text(json.dumps(data, indent=2) + "\n")


if __name__ == "__main__":
    a = sys.argv[1:]
    if len(a) == 3 and a[0] == "mod":
        make("mods", a[1], a[2], f"{a[2]} - part of the friend pack.", [])
        enable_in_packs(a[1]); print(f"Created mods/{a[1]} and enabled it in packs/default.json")
    elif len(a) == 3 and a[0] == "synergy":
        sides = sorted((s.split(":", 1) if ":" in s else [s, None]) for s in a[1:])
        for slug, modid in sides:
            if modid is None and not (ROOT / "mods" / slug).is_dir():
                sys.exit(f"'{slug}' is not a local mod; write external mods as <modrinth-slug>:<fabric-mod-id>")
        x, y = (s for s, _ in sides)
        mid = f"syn_{x}_{y}".replace("-", "_")
        make("synergies", mid, f"Synergy: {x} + {y}", f"Glue between {x} and {y}. Only active when both are in the pack.",
             [modid or slug for slug, modid in sides],
             "\t\t// Both mods are guaranteed present here. Hook their APIs together.\n",
             external=[(slug, modid) for slug, modid in sides if modid])
        print(f"Created synergies/{mid} (auto-enabled whenever both '{x}' and '{y}' are enabled)")
    else:
        sys.exit(__doc__)
