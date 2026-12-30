#!/usr/bin/env python3
"""Pack tooling (stdlib only). Run via ./dev; see README.

  pack.py instance            create the dedicated Prism dev instance
  pack.py install             stage->Prism: copy local jars + external mods into the dev instance's mods/
  pack.py mrpack              build dist/<name>.mrpack that friends import into Prism
  pack.py lock [--update]     (re)resolve external mods from Modrinth into packs/<pack>.lock.json
  pack.py packwiz <tag>       build dist/packwiz/ (the auto-update pack published on the `pack` branch for <tag>)
  pack.py autoupdate [jar]    build dist/<name>.zip: a Prism instance that syncs to the latest release on launch
  pack.py snapshot <run>-<commit> [previous-dir]
                              build dist/snapshot/ (the `pack-snapshot` branch: the auto-update pack, our jars and a
                              Prism instance zip that syncs to it)
"""
import hashlib, json, os, re, shutil, subprocess, sys, tempfile, urllib.parse, urllib.request, zipfile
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
SLUG = re.sub(r"[^A-Za-z0-9]+", "-", MANIFEST["name"]).strip("-")   # file name of what friends download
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
    target = out / f"{SLUG}.mrpack"
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("modrinth.index.json", json.dumps(index, indent=2))
        for j in local_jars():
            z.write(j, f"overrides/mods/{j.name}")
    print(f"Wrote {target.relative_to(ROOT)} ({len(files)} downloaded + {len(local_jars())} bundled mods)")


REPO = os.environ.get("GITHUB_REPOSITORY", "jdvne/rgb2")
# where friends' instances read the pack from; the Release workflow pushes each tag's pack here
PACK_URL = f"https://raw.githubusercontent.com/{REPO}/pack/pack.toml"
# the snapshot channel: CI pushes every main commit that passes smoke and worldgen here
SNAPSHOT_URL = f"https://raw.githubusercontent.com/{REPO}/pack-snapshot/pack.toml"
SIDES = {("required", "required"): "both", ("required", "optional"): "both", ("optional", "required"): "both",
         ("optional", "optional"): "both", ("required", "unsupported"): "client", ("optional", "unsupported"): "client",
         ("unsupported", "required"): "server", ("unsupported", "optional"): "server"}


def toml_str(v):
    return json.dumps(v)  # a TOML basic string is a JSON string for our plain values


def meta(name, filename, side, url, sha512, extra=""):
    return (f"name = {toml_str(name)}\nfilename = {toml_str(filename)}\nside = {toml_str(side)}\n\n"
            f"[download]\nurl = {toml_str(url)}\nhash-format = \"sha512\"\nhash = {toml_str(sha512)}\n{extra}")


def external_metas():
    """slug -> (lock entry, packwiz metafile) for the Modrinth mods, by their pinned URLs."""
    return {slug: (e, meta(slug, e["filename"], SIDES.get((e.get("client", "required"), e.get("server", "required")), "both"),
                           e["url"], e["sha512"], f"\n[update.modrinth]\nmod-id = {toml_str(e['id'])}\nversion = {toml_str(e['version'])}\n"))
            for slug, e in sorted(resolve_externals().items())}


def mod_name(jar):
    return jar.name.rsplit("-", 1)[0] if re.search(r"-\d", jar.name) else jar.stem


def write_pack(out, name, version, metas, index_name="index.toml"):
    """Writes pack.toml, the index and the metafiles. packwiz installs a file into its metafile's folder, relative to the index."""
    index = "hash-format = \"sha256\"\n"
    for path, text in sorted(metas.items()):
        (out / path).parent.mkdir(parents=True, exist_ok=True)
        (out / path).write_text(text)
        index += f"\n[[files]]\nfile = {toml_str(path)}\nhash = {toml_str(hashlib.sha256(text.encode()).hexdigest())}\nmetafile = true\n"
    (out / index_name).write_text(index)
    (out / "pack.toml").write_text(
        f"name = {toml_str(name)}\nversion = {toml_str(version)}\npack-format = \"packwiz:1.1.0\"\n\n"
        f"[index]\nfile = {toml_str(index_name)}\nhash-format = \"sha256\"\nhash = {toml_str(hashlib.sha256(index.encode()).hexdigest())}\n\n"
        f"[versions]\nminecraft = {toml_str(MANIFEST['minecraft'])}\nfabric = {toml_str(MANIFEST['loaderVersion'])}\n")


def cmd_packwiz(args):
    """packwiz pack for a release tag: Modrinth mods by their pinned URLs, our own jars from the tag's release assets."""
    if not args:
        sys.exit("usage: pack.py packwiz <tag>")
    tag = args[0]
    out = ROOT / "dist" / "packwiz"
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True)
    metas = {f"mods/{slug}.pw.toml": text for slug, (_, text) in external_metas().items()}
    for j in local_jars():
        url = f"https://github.com/{REPO}/releases/download/{tag}/{urllib.parse.quote(j.name)}"
        metas[f"mods/{mod_name(j)}.pw.toml"] = meta(mod_name(j), j.name, "both", url, hashlib.sha512(j.read_bytes()).hexdigest())
    write_pack(out, MANIFEST["name"], tag.lstrip("v"), metas)
    print(f"Wrote {out.relative_to(ROOT)} for {tag} ({len(metas)} mods), served from {PACK_URL}")


def cmd_snapshot(args):
    """The snapshot channel's branch, with our jars (the dev-only ones too) inside it, so one push publishes a build.
    GitHub caches every file for ~5 minutes, so apart from pack.toml each path carries the build id or its content's hash:
    nobody gets a mix of two builds. For whoever is still served the last pack.toml, the two builds before this one are
    kept from previous-dir (a checkout of the branch); builds/<id>.txt lists each build's files."""
    if len(args) < 1 or not re.fullmatch(r"\d+-\w+", args[0]):
        sys.exit("usage: pack.py snapshot <run number>-<commit> [previous-dir]")
    build, previous = args[0], Path(args[1]) if len(args) > 1 else None
    base = SNAPSHOT_URL.rsplit("/", 1)[0]
    out = ROOT / "dist" / "snapshot"
    shutil.rmtree(out, ignore_errors=True)
    (out / "files").mkdir(parents=True)
    metas = {f"mods/{slug}-{e['sha1'][:10]}.pw.toml": text for slug, (e, text) in external_metas().items()}

    def bundle(path, folder, name, key=None):
        data = path.read_bytes()
        sha = hashlib.sha512(data).hexdigest()
        stem = f"{name}-{key or sha[:10]}"
        (out / "files" / (stem + path.suffix)).write_bytes(data)
        metas[f"{folder}/{stem}.pw.toml"] = meta(name, path.name, "both", f"{base}/files/{stem}{path.suffix}", sha)

    jars = local_jars() + (sorted(STAGED_DEV.glob("*.jar")) if STAGED_DEV.exists() else [])
    for j in jars:
        bundle(j, "mods", mod_name(j))
    with tempfile.TemporaryDirectory() as tmp:  # names the build on the playtest panel and in the window title
        subprocess.run([sys.executable, str(ROOT / "tools" / "build_name.py"), tmp, f"Snapshot {build}"], check=True)
        bundle(Path(tmp) / "build.json", "config/playtest", "build", build)
    name = f"{MANIFEST['name']} (snapshot)"
    write_pack(out, name, f"snapshot-{build}", metas, f"index-{build}.toml")
    files = sorted(p.relative_to(out).as_posix() for p in out.rglob("*") if p.is_file() and p.name != "pack.toml")
    (out / "builds").mkdir()
    (out / "builds" / f"{build}.txt").write_text("\n".join(files) + "\n")
    write_instance(out / f"{SLUG}-Snapshot.zip", name, SNAPSHOT_URL, [])
    older = sorted((previous / "builds").glob("*.txt"), key=lambda p: int(p.name.split("-")[0])) if previous else []
    for listing in [p for p in older if p.stem != build][-2:]:
        for f in [f"builds/{listing.name}", *listing.read_text().split()]:
            if not (out / f).exists():
                (out / f).parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(previous / f, out / f)
    print(f"Wrote {out.relative_to(ROOT)} for snapshot {build} ({len(metas) - 1} mods), served from {SNAPSHOT_URL}")


def write_instance(target, name, pack_url, args):
    """A Prism instance zip (Add Instance > Import) whose pre-launch step syncs it to the pack at pack_url."""
    boot = Path(args[0]) if args else ROOT / ".cache" / "packwiz-installer-bootstrap.jar"
    if not boot.exists():
        sys.exit(f"Need {boot} (the workflows download it from packwiz/packwiz-installer-bootstrap)")
    comps = [{"uid": "net.minecraft", "version": MANIFEST["minecraft"], "important": True},
             {"uid": "net.fabricmc.intermediary", "version": MANIFEST["minecraft"], "dependencyOnly": True},
             {"uid": "net.fabricmc.fabric-loader", "version": MANIFEST["loaderVersion"]}]
    # the working directory of a pre-launch command is the instance's game folder; -g skips the installer's window.
    # Prism reads instance.cfg as Qt INI: the value must be quoted as a whole, with the inner quotes escaped (a bare
    # leading quote eats the space after it: "javaw.exe-jar")
    cfg = (f"[General]\nConfigVersion=1.3\nInstanceType=OneSix\nname={name}\nAutomaticJava=true\niconKey=rgb2\n"
           f"OverrideCommands=true\nPreLaunchCommand=\"\\\"$INST_JAVA\\\" -jar packwiz-installer-bootstrap.jar -g {pack_url}\"\n")
    target.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("instance.cfg", cfg)
        z.writestr("mmc-pack.json", json.dumps({"components": comps, "formatVersion": 1}, indent=4))
        z.write(ROOT / "assets" / "rgb2.png", "rgb2.png")
        z.write(boot, "minecraft/packwiz-installer-bootstrap.jar")
    print(f"Wrote {target.relative_to(ROOT)} (syncs from {pack_url})")


def cmd_autoupdate(args):
    # Prism names the imported instance after the file, so it carries just the pack's name
    write_instance(ROOT / "dist" / f"{SLUG}.zip", MANIFEST["name"], PACK_URL, args)


if __name__ == "__main__":
    cmds = {"name": lambda _: print(INSTANCE), "config-dir": lambda _: print(PRISM / "instances" / INSTANCE / "minecraft" / "config"),
            "instance": cmd_instance, "install": cmd_install, "mrpack": cmd_mrpack, "lock": cmd_lock,
            "packwiz": cmd_packwiz, "autoupdate": cmd_autoupdate, "snapshot": cmd_snapshot}
    if len(sys.argv) < 2 or sys.argv[1] not in cmds:
        sys.exit(__doc__)
    cmds[sys.argv[1]](sys.argv[2:])
