# Rubies, Guns, and Briars – agent guide

Fabric 1.21.4 multi-mod monorepo for a friend group. Java 21, Gradle (wrapper), Loom 1.17.x (newer needs Java 25 – don't bump).

## Layout
- `mods/<id>/` – a mod (folder name == mod id == Gradle project name). `mods/packcore` is the shared library (always included).
- `synergies/syn_<a>_<b>/` – glue modules depending on both mods; auto-enabled when all their local deps are enabled.
- `packs/<name>.json` – manifest: which local mods (`mods`) and Modrinth mods (`external`) ship. `packs/<name>.lock.json` pins externals.
- `runner/` – Gradle project that runs a client/server with all enabled projects and stages jars (`stagePack`). Root `build.gradle` computes the enabled set.
- `tools/pack.py`, `tools/scaffold.py` – Prism install, mrpack, scaffolding (stdlib Python).
- `./dev` – the only entry point you need (`./dev help`).

## Workflow
1. Edit code. Use `./dev new-mod` / `./dev new-synergy` rather than hand-making projects.
2. **Verify with `./dev smoke`** (headless server boot + `/cheloniculture selftest`; fails on exceptions or failed checks). Add new invariants to `ChelonicultureCommand.selftest` when you add mechanics. Do this after every change; it takes ~15s warm.
3. For visual/client changes use `./dev client` (GUI) or `./dev play` (real Prism instance with Essential). Logs: `./dev logs`.
4. Mod code should start with `if (!PackCore.isEnabled(MOD_ID)) return;`.
5. Item/block assets use 1.21.4 format: `assets/<id>/items/<name>.json` (item model definition), `models/item/`, `textures/item/`, `lang/en_us.json`. Items need `Item.Settings().registryKey(key)`.
6. Mappings are Yarn; client-only code must stay out of common classes (client entrypoint classes are fine).

## Don'ts
- Don't commit `run*/`, `build/`, `dist/`. Don't edit `*.lock.json` by hand (`./dev lock --update`).
- Releases are tag-driven (`v*`); don't hand-build release artifacts.

## Cheloniculture notes
- Design/roadmap: `docs/cheloniculture.md`. Genetics rules are pure functions in `genetics/` (tune types/rates in `TurtleTypes`/`Genetics`); vanilla hooks are mixins in `mixin/` calling `TurtleHooks`.
- Turtles stay vanilla `TurtleEntity`; genome/tag live in Fabric attachments (`ModAttachments`), synced to clients. Tint rendering is a client mixin on `LivingEntityRenderer.getMixColor`.
- Vanilla sources for reference: `./gradlew :cheloniculture:genSources` (jar under `.gradle/loom-cache/minecraftMaven`).
