<p align="center"><img src="assets/rgb2.png" alt="Rubies, Guns, Briars, and Bamboos" width="480"></p>

<h1 align="center">Rubies, Guns, Briars, and Bamboos</h1>

Our friend group's Minecraft mod pack (Fabric **1.21.4**). Mods we write live in `mods/`, glue between them lives in `synergies/`, and `packs/*.json` decides what ships. First mod: **Cheloniculture** (turtle farming).

### Cheloniculture (turtle farming)
Turtles now have genomes: a **type**, five **gene values** and up to five **gene slots**. Breed them (vanilla turtle breeding) to unlock red, yellow and blue turtles and work up the tree to block-producing ones (dirt → moss, gravel → sand, stone), each with its own texture. Use the **Genome Scanner** on a turtle to see its genetics and the reusable **Tagging Pliers** to keep a turtle: they clip a name tag from your inventory onto the flipper nearest you (and name the turtle if the tag was renamed). Untagged bred adults swim away; sneak + use the pliers to cut a tag off. Build an **Incubator** (and feed it name tags, fuel and brewed Gene Catalyst / Genetic Stabilizer potions) near your turtles' beach: it absorbs laid clutches, hatches them faster, and tags the hatchlings. Full design and roadmap: [docs/cheloniculture.md](docs/cheloniculture.md). Op-only debug commands: `/cheloniculture spawn <type>`, `info`, `simulate <a> <b> <n>`, `selftest`.

### What's in the pack
- **Ours:** Cheloniculture, Pack Core
- **Performance:** Sodium, Lithium, FerriteCore, ImmediatelyFast
- **OptiFine-style extras:** Iris (shader support), Sodium Extra (video settings, FPS/coords overlays), Zoomify (zoom key)
- **Multiplayer:** Essential (invite friends, no server needed)
- **Libraries:** Fabric API, YACL, Fabric Language Kotlin

---

## 🐢 Friends: install & play (5 minutes, no coding)

1. Install [Prism Launcher](https://prismlauncher.org/) (you already have it) and sign in with your Minecraft account.
2. Download **`Rubies-Guns-Briars-and-Bamboos-autoupdate.zip`** from the [Releases page](../../releases/latest) (don't unzip it).
3. In Prism: **Add Instance → Import** → drop in the zip (or paste its download link) → **OK**.
4. Launch the new **Rubies, Guns, Briars, and Bamboos** instance. A small updater runs first and downloads everything.
5. **Join the host:** when the host says they're live, press **Esc → Invite/Friends** (provided by the [Essential](https://essential.gg) mod), accept the invite, and you're in. No port forwarding, no server addresses.

**Updating:** nothing to do. Every time you press Play, the updater brings the instance up to the latest release (only what changed is downloaded), so everyone stays on the same version. Your worlds and settings are left alone.

Prefer no auto-updates? Import the plain `.mrpack` from the Releases page instead, and re-import each new one yourself.

**Something broke?** Prism → right-click instance → **Logs/Folder**, and send the `latest.log` to Josh.

---

## 🎮 Host: running a game with friends

- **Quick (Essential):** launch the pack, open or create a world, press Esc → invite friends. Everyone needs the same pack version.
- **Dedicated server (optional):** `./dev server` runs the pack on `localhost:25565` in offline mode (dev only, not for exposing to the internet).

---

## 🛠 Developers (Josh + agents)

Requirements: JDK 21 (installed), Python 3, Prism Launcher. Everything goes through `./dev`:

| Command | What it does |
|---|---|
| `./dev client [name]` | Dev client with all enabled mods (offline account `Dev`, so your inventory persists). Auto-joins the persistent creative `dev` world. Pass a different `name` for a 2nd player. |
| `./dev make-world` / `./dev creative` | Create the `dev` world once / switch it to creative + cheats + peaceful in place (never regenerates). |
| `./dev server` | Dev server on `localhost:25565`; join from dev clients via Multiplayer → `localhost`. |
| `./dev smoke` | **Headless boot + self-test.** Starts the server, runs `/cheloniculture selftest` (genetics invariants, egg→hatchling path), fails on any exception or failed check. Fast loop for agents/CI. |
| `./dev play` | Builds, installs into the Prism instance *Rubies, Guns, Briars, and Bamboos (dev)*, and launches it. Use this to test with real accounts + Essential. |
| `./dev install` | Same as `play` without launching. |
| `./dev pack` | Builds `dist/Rubies-Guns-Briars-and-Bamboos.mrpack` (what friends import). |
| `./dev new-mod <id> "Name"` | Scaffolds `mods/<id>` and enables it in `packs/default.json`. |
| `./dev new-synergy <modA> <modB>` | Scaffolds a glue module that only exists when both mods are in the pack. |
| `./dev lock [--update]` | Pins third-party mods (Modrinth) in `packs/<pack>.lock.json`. |
| `./dev playtest-archive [label]` | Retire the current checklists and results before the next playtest session. |
| `./dev results` | Summary of your in-game **playtest checklist** (pass/fail + notes). See [docs/playtesting.md](docs/playtesting.md). |
| `./dev logs` | Tail the latest dev log. |

### Mods, synergies, enable/disable

- **Mod** = `mods/<id>/` (folder name = mod id). Depends on `packcore`.
- **Enable/disable (hard):** `packs/default.json` → `"mods": { "cheloniculture": true }`. Disabled mods aren't compiled into the dev runner or shipped in the `.mrpack`. Use `PACK=other ./dev client` with another `packs/other.json` for alternate packs.
- **Enable/disable (soft, in-game config):** add the id to `config/packcore.json` → `"disabled": [...]`; mods check `PackCore.isEnabled(id)` at startup.
- **Synergies:** `synergies/syn_<a>_<b>/` is a normal Fabric mod that `depends` on both mods. It's auto-included exactly when both are enabled, so cross-mod code (shared recipes, mixed mechanics) never loads without its partners. For a one-liner inside a single mod use `PackCore.ifEnabled("other_mod", () -> ...)`.
- **Third-party mods:** `packs/default.json` → `"external": { "modrinth-slug": true }`. Versions get pinned in the lock file so everyone gets identical builds.

### Releasing

Bump `mod_version` in `gradle.properties`, commit, then `git tag v0.4.0 && git push --tags`. GitHub Actions builds the Release
(the `.mrpack`, the auto-update instance zip and our jars) and pushes that tag's [packwiz](https://packwiz.infra.link) pack to
the `pack` branch. Friends' auto-update instances read `pack.toml` from that branch on every launch, so **only tags reach
them**, never work on `main`. To roll everyone back, run **Actions → Release → Run workflow** with an older tag.

### Notes
- The dev client is offline, so Essential/online play only works via `./dev play`.
- Loom is pinned to 1.17.x because newer Loom needs Java 25.
