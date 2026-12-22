#!/usr/bin/env python3
"""Pack tooling (stdlib only). Run via ./dev; see README.

  pack.py instance            create the dedicated Prism dev instance
  pack.py install             stage->Prism: copy local jars + external mods into the dev instance's mods/
  pack.py mrpack              build dist/<name>.mrpack that friends import into Prism
  pack.py lock [--update]     (re)resolve external mods from Modrinth into packs/<pack>.lock.json
  pack.py packwiz <tag>       build dist/packwiz/ (the auto-update pack published on the `pack` branch for <tag>)
  pack.py autoupdate [jar]    build dist/<name>.zip: a Prism instance that syncs to the latest release on launch
"""
import hashlib, json, os, re, shutil, sys, urllib.parse, urllib.request, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACK = os.environ.get("PACK", "default")
MANIFEST = json.loads((ROOT / "packs" / f"{PACK}.json").read_text())
LOCK = ROOT / "packs" / f"{PACK}.lock.json"
STAGED = ROOT / "runner" / "build" / "pack" / "mods"
STAGED_DEV = ROOT / "runner" / "build" / "pack" / "dev-mods"   # dev-only mods: installed into the dev instance, never packed
CACHE = ROOT / ".cache" / "mods"
PRISM = Path(os.environ.get("PRISM_DIR", Path.home() / "Library/Application Support/PrismLauncher"))
INSTANCE = os.environ.get("PRISM_INSTANCE", f'{MANIFEST["name"]} (dev)')
UA = "friendpack-tools/1.0"


def http(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA})) as r:
        return r.read()


def modrinth_versions(slug):
    q = urllib.parse.urlencode({"game_versions": json.dumps([MANIFEST["minecraft"]]), "loaders": json.dumps([MANIFEST["loader"]])})
    return json.loads(http(f"https://api.modrinth.com/v2/project/{slug}/version?{q}"))


def resolve_externals(update=False):
    """Resolve enabled external mods (+ required deps) to pinned files. Keeps existing pins unless update.
    Lock is keyed by Modrinth slug; deps are de-duplicated by project id."""
    lock = json.loads(LOCK.read_text()) if LOCK.exists() else {}
    by_id = {e["id"]: s for s, e in lock.items() if "id" in e}
    result, seen, queue = {}, set(), [s for s, on in MANIFEST.get("external", {}).items() if on]
    while queue:
        ref = queue.pop(0)
        slug = by_id.get(ref, ref)
        if slug in lock and not update:
            entry = lock[slug]
        else:
            proj = json.loads(http(f"https://api.modrinth.com/v2/project/{ref}"))
            slug = proj["slug"]
            vs = modrinth_versions(slug)
            vs = [v for v in vs if v["version_type"] == "release"] or vs
            if not vs:
                sys.exit(f"No {MANIFEST['loader']} {MANIFEST['minecraft']} build of '{slug}' on Modrinth")
            v = vs[0]
            f = next((x for x in v["files"] if x["primary"]), v["files"][0])
            entry = {"id": proj["id"], "version": v["version_number"], "filename": f["filename"], "url": f["url"], "size": f["size"],
                     "sha1": f["hashes"]["sha1"], "sha512": f["hashes"]["sha512"],
                     "client": proj["client_side"], "server": proj["server_side"],
                     "deps": [d["project_id"] for d in v["dependencies"] if d["dependency_type"] == "required" and d.get("project_id")]}
            print(f"  resolved {slug} -> {entry['version']}")
        if entry["id"] in seen:
            continue
        seen.add(entry["id"]); by_id[entry["id"]] = slug
        result[slug] = entry
        queue.extend(entry.get("deps", []))
    LOCK.write_text(json.dumps(result, indent=2, sort_keys=True) + "\n")
    return result


def download(entry):
    CACHE.mkdir(parents=True, exist_ok=True)
    p = CACHE / entry["filename"]
    if not p.exists() or hashlib.sha1(p.read_bytes()).hexdigest() != entry["sha1"]:
        p.write_bytes(http(entry["url"]))
    return p


def local_jars():
    jars = sorted(STAGED.glob("*.jar")) if STAGED.exists() else []
    if not jars:
        sys.exit("No staged jars. Run ./dev stage first.")
    return jars


def cmd_lock(args):
    resolve_externals(update="--update" in args)
    print(f"Wrote {LOCK.relative_to(ROOT)}")


def cmd_instance(_):
    inst = PRISM / "instances" / INSTANCE
    if inst.exists():
        print(f"Instance already exists: {inst}")
        return
    (inst / "minecraft" / "mods").mkdir(parents=True)
    # Component list mirrors a plain Fabric instance: LWJGL, Minecraft, Intermediary, Fabric Loader.
    mc, ld = MANIFEST["minecraft"], MANIFEST["loaderVersion"]
    comps = [
        {"uid": "net.minecraft", "version": mc, "important": True},
        {"uid": "net.fabricmc.intermediary", "version": mc, "dependencyOnly": True},
        {"uid": "net.fabricmc.fabric-loader", "version": ld},
    ]
    (inst / "mmc-pack.json").write_text(json.dumps({"components": comps, "formatVersion": 1}, indent=4))
    icons = PRISM / "icons"; icons.mkdir(exist_ok=True)
    shutil.copy2(ROOT / "assets" / "rgb2.png", icons / "rgb2.png")
    (inst / "instance.cfg").write_text(f"[General]\nConfigVersion=1.3\nInstanceType=OneSix\nname=\"{INSTANCE}\"\nAutomaticJava=true\niconKey=rgb2\n")
    print(f"Created Prism instance '{INSTANCE}'. Prism picks it up automatically (restart Prism if it is open and doesn't show it).")


def cmd_install(_):
    inst = PRISM / "instances" / INSTANCE
    if not inst.exists():
        cmd_instance([])
    mods = inst / "minecraft" / "mods"
    mods.mkdir(parents=True, exist_ok=True)
    marker = mods / ".friendpack-managed.json"
    for old in (json.loads(marker.read_text()) if marker.exists() else []):
        (mods / old).unlink(missing_ok=True)
    managed = []
    for j in local_jars() + (sorted(STAGED_DEV.glob("*.jar")) if STAGED_DEV.exists() else []):
        shutil.copy2(j, mods / j.name); managed.append(j.name)
    for entry in resolve_externals().values():
        shutil.copy2(download(entry), mods / entry["filename"]); managed.append(entry["filename"])
    marker.write_text(json.dumps(managed, indent=1))
    print(f"Installed {len(managed)} jars into '{INSTANCE}':\n  " + "\n  ".join(managed))


def cmd_mrpack(_):
    ext = resolve_externals()
    version = (ROOT / "gradle.properties").read_text().split("mod_version=")[1].split()[0]
    files = [{"path": f"mods/{e['filename']}", "hashes": {"sha1": e["sha1"], "sha512": e["sha512"]},
              "env": {"client": e.get("client", "required"), "server": e.get("server", "required")}, "downloads": [e["url"]], "fileSize": e["size"]} for e in ext.values()]
    index = {"formatVersion": 1, "game": "minecraft", "versionId": version, "name": MANIFEST["name"],
             "summary": MANIFEST.get("summary", ""), "files": files,
             "dependencies": {"minecraft": MANIFEST["minecraft"], "fabric-loader": MANIFEST["loaderVersion"]}}
    out = ROOT / "dist"; out.mkdir(exist_ok=True)
    target = out / (re.sub(r"[^A-Za-z0-9]+", "-", MANIFEST["name"]).strip("-") + ".mrpack")
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("modrinth.index.json", json.dumps(index, indent=2))
        for j in local_jars():
            z.write(j, f"overrides/mods/{j.name}")
    print(f"Wrote {target.relative_to(ROOT)} ({len(files)} downloaded + {len(local_jars())} bundled mods)")


REPO = os.environ.get("GITHUB_REPOSITORY", "jdvne/rgb2")
# where friends' instances read the pack from; the Release workflow pushes each tag's pack here
PACK_URL = f"https://raw.githubusercontent.com/{REPO}/pack/pack.toml"
SIDES = {("required", "required"): "both", ("required", "optional"): "both", ("optional", "required"): "both",
         ("optional", "optional"): "both", ("required", "unsupported"): "client", ("optional", "unsupported"): "client",
         ("unsupported", "required"): "server", ("unsupported", "optional"): "server"}


def toml_str(v):
    return json.dumps(v)  # a TOML basic string is a JSON string for our plain values


def cmd_packwiz(args):
    """packwiz pack for a release tag: Modrinth mods by their pinned URLs, our own jars from the tag's release assets."""
    if not args:
        sys.exit("usage: pack.py packwiz <tag>")
    tag = args[0]
    out = ROOT / "dist" / "packwiz"
    shutil.rmtree(out, ignore_errors=True)
    (out / "mods").mkdir(parents=True)
    metas = {}
    for slug, e in sorted(resolve_externals().items()):
        side = SIDES.get((e.get("client", "required"), e.get("server", "required")), "both")
        metas[f"mods/{slug}.pw.toml"] = (
            f"name = {toml_str(slug)}\nfilename = {toml_str(e['filename'])}\nside = {toml_str(side)}\n\n"
            f"[download]\nurl = {toml_str(e['url'])}\nhash-format = \"sha512\"\nhash = {toml_str(e['sha512'])}\n\n"
            f"[update.modrinth]\nmod-id = {toml_str(e['id'])}\nversion = {toml_str(e['version'])}\n")
    for j in local_jars():
        name = j.name.rsplit("-", 1)[0] if re.search(r"-\d", j.name) else j.stem
        url = f"https://github.com/{REPO}/releases/download/{tag}/{urllib.parse.quote(j.name)}"
        metas[f"mods/{name}.pw.toml"] = (
            f"name = {toml_str(name)}\nfilename = {toml_str(j.name)}\nside = \"both\"\n\n"
            f"[download]\nurl = {toml_str(url)}\nhash-format = \"sha512\"\nhash = {toml_str(hashlib.sha512(j.read_bytes()).hexdigest())}\n")
    index = "hash-format = \"sha256\"\n"
    for path, text in sorted(metas.items()):
        (out / path).write_text(text)
        index += f"\n[[files]]\nfile = {toml_str(path)}\nhash = {toml_str(hashlib.sha256(text.encode()).hexdigest())}\nmetafile = true\n"
    (out / "index.toml").write_text(index)
    (out / "pack.toml").write_text(
        f"name = {toml_str(MANIFEST['name'])}\nversion = {toml_str(tag.lstrip('v'))}\npack-format = \"packwiz:1.1.0\"\n\n"
        f"[index]\nfile = \"index.toml\"\nhash-format = \"sha256\"\nhash = {toml_str(hashlib.sha256(index.encode()).hexdigest())}\n\n"
        f"[versions]\nminecraft = {toml_str(MANIFEST['minecraft'])}\nfabric = {toml_str(MANIFEST['loaderVersion'])}\n")
    print(f"Wrote {out.relative_to(ROOT)} for {tag} ({len(metas)} mods), served from {PACK_URL}")


def cmd_autoupdate(args):
    """A Prism instance zip (Add Instance > Import) whose pre-launch step syncs it to the published pack."""
    boot = Path(args[0]) if args else ROOT / ".cache" / "packwiz-installer-bootstrap.jar"
    if not boot.exists():
        sys.exit(f"Need {boot} (the Release workflow downloads it from packwiz/packwiz-installer-bootstrap)")
    name = MANIFEST["name"]
    comps = [{"uid": "net.minecraft", "version": MANIFEST["minecraft"], "important": True},
             {"uid": "net.fabricmc.intermediary", "version": MANIFEST["minecraft"], "dependencyOnly": True},
             {"uid": "net.fabricmc.fabric-loader", "version": MANIFEST["loaderVersion"]}]
    # the working directory of a pre-launch command is the instance's game folder; -g skips the installer's window.
    # Prism reads instance.cfg as Qt INI: the value must be quoted as a whole, with the inner quotes escaped (a bare
    # leading quote eats the space after it: "javaw.exe-jar")
    cfg = (f"[General]\nConfigVersion=1.3\nInstanceType=OneSix\nname={name}\nAutomaticJava=true\niconKey=rgb2\n"
           f"OverrideCommands=true\nPreLaunchCommand=\"\\\"$INST_JAVA\\\" -jar packwiz-installer-bootstrap.jar -g {PACK_URL}\"\n")
    out = ROOT / "dist"; out.mkdir(exist_ok=True)
    # Prism names the imported instance after the file, so it carries just the pack's name
    target = out / (re.sub(r"[^A-Za-z0-9]+", "-", name).strip("-") + ".zip")
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("instance.cfg", cfg)
        z.writestr("mmc-pack.json", json.dumps({"components": comps, "formatVersion": 1}, indent=4))
        z.write(ROOT / "assets" / "rgb2.png", "rgb2.png")
        z.write(boot, "minecraft/packwiz-installer-bootstrap.jar")
    print(f"Wrote {target.relative_to(ROOT)} (syncs from {PACK_URL})")


if __name__ == "__main__":
    cmds = {"name": lambda _: print(INSTANCE), "config-dir": lambda _: print(PRISM / "instances" / INSTANCE / "minecraft" / "config"),
            "instance": cmd_instance, "install": cmd_install, "mrpack": cmd_mrpack, "lock": cmd_lock,
            "packwiz": cmd_packwiz, "autoupdate": cmd_autoupdate}
    if len(sys.argv) < 2 or sys.argv[1] not in cmds:
        sys.exit(__doc__)
    cmds[sys.argv[1]](sys.argv[2:])
