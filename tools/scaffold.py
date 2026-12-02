#!/usr/bin/env python3
"""Scaffold a new mod or synergy module.   scaffold.py mod <id> "Display Name"   |   scaffold.py synergy <modA> <modB>"""
import json, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def pascal(s): return "".join(p.capitalize() for p in re.split(r"[_-]", s))


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)


def make(kind, mid, name, desc, depends, init_extra=""):
    if not re.fullmatch(r"[a-z][a-z0-9_]{1,63}", mid):
        sys.exit("id must be lowercase letters/digits/underscores, e.g. 'turtle_tech'")
    base = ROOT / kind / mid
    if base.exists():
        sys.exit(f"{base} already exists")
    pkg = f"org.devines.{mid}"
    cls = pascal(mid)
    res, java = base / "src/main/resources", base / "src/main/java" / pkg.replace(".", "/")
    write(base / "build.gradle", 'apply from: "${rootProject.projectDir}/gradle/mod.gradle"\n' + (
        "\ndependencies {\n" + "".join(f"\timplementation project(path: ':{d}', configuration: 'namedElements')\n" for d in depends if d not in ("packcore",)) + "}\n" if kind == "synergies" else ""))
    deps = {"fabricloader": ">=0.16.0", "minecraft": "~1.21.4", "java": ">=21", "fabric-api": "*", "packcore": "*", **{d: "*" for d in depends}}
    write(res / "fabric.mod.json", json.dumps({"schemaVersion": 1, "id": mid, "version": "${version}", "name": name, "description": desc,
          "authors": ["Josh"], "license": "MIT", "environment": "*", "entrypoints": {"main": [f"{pkg}.{cls}"]}, "depends": deps}, indent="\t") + "\n")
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
        x, y = sorted(a[1:])
        mid = f"syn_{x}_{y}"
        make("synergies", mid, f"Synergy: {x} + {y}", f"Glue between {x} and {y}. Only active when both are in the pack.", [x, y],
             "\t\t// Both mods are guaranteed present here. Hook their APIs together.\n")
        print(f"Created synergies/{mid} (auto-enabled whenever both '{x}' and '{y}' are enabled)")
    else:
        sys.exit(__doc__)
