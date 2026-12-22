#!/usr/bin/env python3
"""Playtest results + checklist validation (stdlib only).

    playtest_report.py                 summarise the latest in-game results (what the dev marked pass/fail, with notes)
    playtest_report.py --validate      sanity-check every playtest checklist JSON (also run by ./dev smoke)
    playtest_report.py --file PATH     read a specific results.json
    playtest_report.py --archive [label]  retire the current session: move its checklists (and results) to playtest-archive/
"""
import contextlib, datetime, glob, io, json, os, re, shutil, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PRISM = Path(os.environ.get("PRISM_DIR", Path.home() / "Library/Application Support/PrismLauncher"))
AUTO_TYPES = {"inventory_has", "block_near", "signal"}


def checklists():
    return sorted(glob.glob(str(ROOT / "mods/*/src/main/resources/assets/*/playtest/*.json")))


def signal_prefixes():
    """Every PackCore.signal("...") literal in the Java sources; a literal ending in ':' or '_' is a prefix for dynamic ids."""
    lits = set()
    for f in [f for g in ("mods", "synergies") for f in glob.glob(str(ROOT / g / "*/src/main/java/**/*.java"), recursive=True)]:
        lits |= set(re.findall(r'signal\("([^"]+)"', Path(f).read_text()))
    return lits


def validate():
    errors, lits = [], signal_prefixes()
    files = checklists()
    for f in files:
        rel = os.path.relpath(f, ROOT)
        try:
            data = json.loads(Path(f).read_text())
        except json.JSONDecodeError as e:
            errors.append(f"{rel}: invalid JSON ({e})"); continue
        seen = set()
        for i, it in enumerate(data.get("items", [])):
            where = f"{rel} item #{i + 1} ({it.get('id', '?')})"
            if not it.get("id") or not it.get("text"): errors.append(f"{where}: needs id and text")
            if it.get("id") in seen: errors.append(f"{where}: duplicate id")
            seen.add(it.get("id"))
            auto = it.get("auto")
            if auto:
                kinds = [k for k in auto if k in AUTO_TYPES]
                if len(kinds) != 1: errors.append(f"{where}: auto needs exactly one of {sorted(AUTO_TYPES)}")
                elif kinds[0] == "signal":
                    sig = auto["signal"]
                    if not any(sig == l or (l[-1] in ":_" and sig.startswith(l)) for l in lits):
                        errors.append(f"{where}: nothing emits signal '{sig}' (no matching PackCore.signal in the code)")
            if not all(isinstance(c, str) for c in it.get("run", [])): errors.append(f"{where}: run must be a list of command strings")
            if it.get("run") and not it.get("setup"): errors.append(f"{where}: items with run commands need a 'setup' line saying what the ' key does")
            if it.get("text", "").startswith("'") or "press '" in it.get("text", ""):
                errors.append(f"{where}: text is the acceptance criteria; put what the ' key does in 'setup'")
    if errors:
        print("PLAYTEST CHECKLIST PROBLEMS:"); [print("  -", e) for e in errors]; return 1
    print(f"playtest checklists OK ({len(files)} lists)")
    return 0


def find_results():
    cands = [ROOT / "runner/run/config/playtest/results.json"] + [Path(p) for p in glob.glob(str(PRISM / "instances/*/minecraft/config/playtest/results.json"))]
    cands = [c for c in cands if c.exists()]
    return max(cands, key=lambda c: c.stat().st_mtime) if cands else None


def known_items():
    """{list id: {item ids}} from the current checklist files, so results for renamed/removed items are ignored."""
    out = {}
    for f in checklists():
        ns, name = Path(f).parts[-3], Path(f).stem
        out[f"{ns}:{name}"] = {i["id"] for i in json.loads(Path(f).read_text()).get("items", [])}
    return out


def report(path):
    data = json.loads(Path(path).read_text())
    known = known_items()
    for lid in list(data.get("lists", {})):
        if lid not in known: del data["lists"][lid]; continue
        data["lists"][lid]["items"] = {k: v for k, v in data["lists"][lid]["items"].items() if k in known[lid]}
    print(f"Playtest results ({path})\nupdated {data.get('updated')} on Minecraft {data.get('game')}" + (f"\nbuild {data['build']}" if data.get("build") else "") + "\n")
    total = {"pass": 0, "fail": 0, "skip": 0, "pending": 0}
    fails, notes = [], []
    for lid, l in data.get("lists", {}).items():
        items = l["items"]
        c = {s: sum(1 for i in items.values() if i["state"] == s) for s in total}
        for s in total: total[s] += c[s]
        print(f"{l['title']}: {c['pass']} pass, {c['fail']} FAIL, {c['skip']} skip, {c['pending']} pending ({len(items)} recorded)")
        for iid, i in items.items():
            if i["state"] == "fail": fails.append((l["title"], i))
            elif i["note"]: notes.append((l["title"], i))
    print(f"\nTOTAL: {total['pass']} pass, {total['fail']} fail, {total['skip']} skip")
    if fails:
        print("\nFAILED:")
        for t, i in fails: print(f"  [{t}] {i['text']}" + (f"\n      note: {i['note']}" if i["note"] else ""))
    if notes:
        print("\nNOTES:")
        for t, i in notes: print(f"  [{t}] ({i['state']}) {i['text']}\n      note: {i['note']}")
    print("\n(Items never touched are not recorded; see the checklist JSON for the full list.)")


def client_running():
    """True if a dev client started from this checkout is open (it would rewrite results.json from memory)."""
    for pid in subprocess.run(["pgrep", "-f", "KnotClient"], capture_output=True, text=True).stdout.split():
        cwd = subprocess.run(["lsof", "-a", "-p", pid, "-d", "cwd", "-Fn"], capture_output=True, text=True).stdout
        if f"n{ROOT}/runner/run\n" in cwd: return True
    return False


def archive(label):
    files = checklists()
    if not files: print("Nothing to archive."); return 0
    name = datetime.date.today().isoformat() + (f"_{label}" if label else "")
    dest, n = ROOT / "playtest-archive" / name, 2
    while dest.exists(): dest, n = ROOT / "playtest-archive" / f"{name}-{n}", n + 1
    dest.mkdir(parents=True)
    results = find_results()
    if results:
        out = io.StringIO()
        with contextlib.redirect_stdout(out): report(results)
        (dest / "report.txt").write_text(out.getvalue().replace(str(Path.home()), "~"))
        shutil.copy(results, dest / "results.json")
        if not client_running(): results.unlink()
    for f in files:
        f = Path(f)
        shutil.move(f, dest / f"{f.parts[-3]}__{f.name}")
    print(f"Archived {len(files)} checklist(s) to {dest.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    if "--archive" in sys.argv:
        rest = sys.argv[sys.argv.index("--archive") + 1:]
        sys.exit(archive(rest[0] if rest else ""))
    if "--validate" in sys.argv: sys.exit(validate())
    p = Path(sys.argv[sys.argv.index("--file") + 1]) if "--file" in sys.argv else find_results()
    if not p or not p.exists(): sys.exit("No results file yet. Playtest in-game first (results save to config/playtest/results.json).")
    report(p)
