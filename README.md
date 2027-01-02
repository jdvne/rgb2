<p align="center"><img src="assets/rgb2.png" alt="Rubies, Guns, Briars, and Bamboos" width="480"></p>

<h1 align="center">Rubies, Guns, Briars, and Bamboos</h1>

Our friend group's Minecraft mod pack (Fabric **1.21.4**). Mods we write live in `mods/`, glue between them lives in `synergies/`, and `packs/*.json` decides what ships. Our mods: **Cheloniculture** (turtle farming), **Rubies** (rubies, sapphires, lithium and copper-wire power), **Eat Everything** (every animal drops food, plus coleslaw), **Briars** (thorny annoyances, and a few things to make of the thorns), **Paratech** (anomalous machines, power and storage, designed by Noah), **Gunner** (lead, guns and grenades), **cmd-and-ctrl** (tweaks to controls and settings) and **Try It Out** (in-game tutorials).

New to the pack? Press **H** in game: Try It Out builds a working example of each mechanic in a sandbox for you to play with, then puts you back where you were.

### Cheloniculture (turtle farming)
Turtles now have genomes: a **type**, five **gene values** and up to five **gene slots**. Breed them (vanilla turtle breeding) to unlock red, yellow and blue turtles and work up the tree to block-producing ones (dirt → moss, gravel → sand, stone), each with its own texture. Use the **Genome Scanner** on a turtle to see its genetics and the reusable **Tagging Pliers** to keep a turtle: they clip a name tag from your inventory onto the flipper nearest you (and name the turtle if the tag was renamed). Untagged bred adults swim away; sneak + use the pliers to cut a tag off. Build an **Incubator** (and feed it name tags and fuel) near your turtles' beach: it absorbs laid clutches, hatches them faster, and tags the hatchlings. In a **Turtle Tank**, brewed Gene Catalyst / Genetic Stabilizer potions change how a clutch's genes pass down. Full design and roadmap: [docs/cheloniculture.md](docs/cheloniculture.md). Op-only debug commands: `/cheloniculture spawn <type>`, `info`, `simulate <a> <b> <n>`, `selftest`.

### Rubies (gems, lithium, copper power)
Formerly DevineMod. **Ruby ore** generates in dense patches deep underground (mostly below y 32, about one patch every eight chunks): mine it with an iron pickaxe for **Raw Ruby**, smelt that into **Rubies**, or grind either into **Ruby Dust**. **Sapphire ore** is the same, nearer the surface. **Lithium ore** is everywhere underground (more under deserts, badlands and savannas) and smelts into lithium ingots. A **Simple Generator** burns fuel into SPU (power) and sends it down **copper dust** laid like redstone to a **Burr Mill** (grinds ingots and raw ore into dust, doubling ore, and stone down to sand), a **Machining Table** (a powered 4×2 crafting grid) and a **Battery Buffer** that drains **Lithium Batteries** onto the wire. A machine without enough power pulses its arrow red and says how much it needs. Details: [docs/rubies.md](docs/rubies.md). Op-only: `/rubies rig <name>`, `ff`, `energy`, `ore [lithium|ruby|sapphire]`, `kit`, `selftest`.

### Eat Everything
Every animal drops something to eat (cook it first), from Calamari to Horse Steak to Seared Strider, and so do villagers and illagers (Testifibrisket, plain or brined). Plus coleslaw, the best food in the game: grow mustard and cabbage, pick peppercorns off jungle vines, brew honey into mead into vinegar, and press seeds into oil for mayonnaise. With Rubies, coleslaw goes industrial: the burr mill grinds mustard powder, black pepper and oil drops, which replace the hand recipes. With Briars, kudzu cooks into Kudzu Chips. Details: [docs/eateverything.md](docs/eateverything.md).

### Briars
Annoyances, mostly without an upside. **Thistles** grow everywhere and **briar patches** in every climate (brambles, greenbrier, prickly pear cactus, gooseberry thorns): they slow you and hurt worse than sweet berry bushes, prick you when you pick or break them bare-handed, and raw berries fill nothing and hurt to eat (jam or singe some of them first). **Kudzu** carpets the ground and climbs the trees (and your walls) of jungles, swamps and dark forests, building up into thick mats and killing the grass under it. It only spreads under open sky, so roofs keep it out; `/gamerule doKudzuSpread false` stops it. **Quicksand** pools lie in jungles: wade to the edge and hold jump, or have a friend reel you in, before it closes over your head (`/gamerule doQuicksand false` makes it harmless). Use an axe on anything thorny, cacti included, to cut **briars** off it (a dethorned cactus is safe to touch until its thorns grow back). They make briar patches to strew where people walk, and a **Crown of Thorns** that hurts whoever hits you and, now and then, you. **Bushwhacker** boots or leggings (an enchantment) cut through all of it, kudzu too: nothing hurts or slows you. Details and the list of future annoyances: [docs/briars.md](docs/briars.md).

### Paratech (anomalies, machines, automation)
Designed by Noah (Blu90). Salvage **Scrantonum** from dead **drones**, record anomalies with the **Anomalous Data Tool**, and rebuild them at a **Reconstitution Table** into things physics doesn't allow, starting with generators that run on nothing. Their power runs **machines** that craft, smelt, alloy, break and place blocks and turn metals into stranger materials, all joined up by **item tubes**, filters and bulk **containers**. Out in the world are odd places to find, from quiet libraries to buried factories, and glyphs in deep caves that you'd rather not look at. Details: [docs/paratech.md](docs/paratech.md). Op-only: `/paratech rig <name>`, `ff`, `energy`, `data`, `hazard`, `kit`, `find`, `selftest`.

### Gunner (lead, guns, grenades)
Needs Rubies and Paratech. Mine **lead**, machine gun parts from carbon steel at the machining table, and craft them into eleven guns, from a pistol to a sniper rifle that charges and hits heads through its scope. Left click fires, right click looks through the scope or along the sights, **R** reloads (all can be rebound). Hold a pistol, revolver or judge shotgun in each hand to fire both. An **Ammunition Satchel**, carried or worn on the chest, holds 12 stacks of rounds that guns load from. Aiming and crouching, left and right **lean** round a corner; crouch at a sprint to **slide**, `` ` `` to **crawl**, and tap left or right twice to **dash**. Against all that, a **Bulletproof Vest**, **SWAT Gear** and a slow, blast-proof **Bomb Suit**. Netherite silencers, frag and impact grenades (which break no blocks), and enchantments: Bottomless Clip, Shattering and Heavy Recoil beside Power, Piercing, Unbreaking and Mending. Once you have had a gun, a few monsters have them too, and you can arm **allays** and **golems**; and every 20 days a band of **Doglins** comes barking for you; more of them hold **Outposts** far from spawn. Take a gun to the **Ender Dragon** and it grows two miniguns. Details: [docs/gunner.md](docs/gunner.md). Op-only: `/gunner rig <name>`, `kit`, `numbers`, `hear`, `ore`, `armed`, `dragon`, `doglin`, `outpost`, `find outpost`, `wave`, `selftest`.

### cmd-and-ctrl
Small tweaks to controls and settings. The pause menu has a button, **Switch to Devine Preferences**, that sets Josh's favorite controls, view and volumes at once; the same button puts yours back. Details: [docs/cmd_and_ctrl.md](docs/cmd_and_ctrl.md).

### Try It Out
Press **H** (or `/tryitout`) for tutorials grouped by mod. Each step either explains, builds a working scene in your own plot of a sandbox dimension (creative, or survival where there is something to mine), or acts on it (fast-forward, add turtles). Leaving the sandbox restores your position, inventory, XP and health, so nothing made there comes out. **J** moves to the next step. Details: [docs/tryitout.md](docs/tryitout.md).

### What's in the pack
- **Ours:** Cheloniculture, Rubies, Eat Everything, Briars, Paratech, Gunner, cmd-and-ctrl, Try It Out, Pack Core (shared library), plus the synergies that join them
- **Recipes:** REI (Roughly Enough Items), with Cheloniculture's genome, breeding tree and production pages, Rubies' burr mill and machining table recipes (Gunner's parts too), Paratech's machine recipes and Gunner's silencers, and without its tab of item tags
- **Performance:** Sodium, Lithium, FerriteCore, ImmediatelyFast
- **OptiFine-style extras:** Iris (shader support), Sodium Extra (video settings, FPS/coords overlays), LambDynamicLights (a torch in the hand, or lying on the ground, lights what is around it), Zoomify (zoom key)
- **Multiplayer:** Essential (invite friends, no server needed)
- **Libraries:** Fabric API, YACL, Fabric Language Kotlin

---

## 🐢 Friends: install & play (5 minutes, no coding)

1. Install [Prism Launcher](https://prismlauncher.org/) (you already have it) and sign in with your Minecraft account.
2. In Prism: **Add Instance → Import**, paste this link, **OK**:
   ```
   https://github.com/jdvne/rgb2/releases/latest/download/Rubies-Guns-Briars-and-Bamboos.zip
   ```
3. Launch the new **Rubies, Guns, Briars, and Bamboos** instance. A small updater runs first and downloads everything.
4. **Join the host:** when the host says they're live, press **Esc → Invite/Friends** (provided by the [Essential](https://essential.gg) mod), accept the invite, and you're in. No port forwarding, no server addresses.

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
| `./dev client [name] [--name "…"]` | Dev client with all enabled mods (offline account `Dev`, so your inventory persists). Auto-joins the persistent creative `dev` world. Pass a different `name` for a 2nd player; `--name` labels the build on screen (default: the git branch). |
| `./dev make-world` / `./dev creative` | Create the `dev` world once / switch it to creative + cheats + peaceful in place (never regenerates). |
| `./dev server` | Dev server on `localhost:25565`; join from dev clients via Multiplayer → `localhost`. |
| `./dev smoke [seed]` | **The test for every change**, about half a minute: a headless server with a flat world runs every enabled mod's self-test, then every tutorial scene. Also validates the playtest checklists. See [docs/testing.md](docs/testing.md). |
| `./dev worldgen [seed]` | The checks that need real terrain, about a minute: run it too after changing world generation. |
| `./dev play` | Builds, installs into the Prism instance *Rubies, Guns, Briars, and Bamboos (dev)*, and launches it. Use this to test with real accounts + Essential. |
| `./dev install` | Same as `play` without launching. |
| `./dev pack` | Builds `dist/Rubies-Guns-Briars-and-Bamboos.mrpack` (what friends import). |
| `./dev new-mod <id> "Name"` | Scaffolds `mods/<id>` and enables it in `packs/default.json`. |
| `./dev new-synergy <modA> <modB>` | Scaffolds a glue module that only exists when both mods are in the pack. |
| `./dev lock [--update]` | Pins third-party mods (Modrinth) in `packs/<pack>.lock.json`. |
| `./dev playtest-archive [label]` | Retire the current checklists and results before the next playtest session. |
| `./dev playtest-check` | Validates the checklists (also part of `smoke`). |
| `./dev results` | Summary of your in-game **playtest checklist** (pass/fail + notes). See [docs/playtesting.md](docs/playtesting.md). |
| `./dev logs` | Tail the latest dev log. |

### Mods, synergies, enable/disable

- **Mod** = `mods/<id>/` (folder name = mod id). Depends on `packcore`, and sometimes on others of ours (Gunner on Rubies and Paratech): without them in the pack it is off too.
- **Enable/disable (hard):** `packs/default.json` → `"mods": { "cheloniculture": true }`. Disabled mods aren't compiled into the dev runner or shipped in the `.mrpack`. Use `PACK=other ./dev client` with another `packs/other.json` for alternate packs.
- **Enable/disable (soft, in-game config):** add the id to `config/packcore.json` → `"disabled": [...]`; mods check `PackCore.isEnabled(id)` at startup.
- **Synergies:** `synergies/syn_<a>_<b>/` is a normal Fabric mod that `depends` on both mods. It's auto-included exactly when both are enabled, so cross-mod code (shared recipes, mixed mechanics) never loads without its partners. For a one-liner inside a single mod use `PackCore.ifEnabled("other_mod", () -> ...)`. Try It Out tutorials are not synergies: each mod declares its own through the `tryitout` entrypoint ([docs/tryitout.md](docs/tryitout.md)).
- **Third-party mods:** `packs/default.json` → `"external": { "modrinth-slug": true }`. Versions get pinned in the lock file so everyone gets identical builds.

### Releasing

Bump `mod_version` in `gradle.properties`, commit, then `git tag vX.Y.Z && git push --tags`. GitHub Actions builds the Release
(the `.mrpack`, the auto-update instance zip and our jars) and pushes that tag's [packwiz](https://packwiz.infra.link) pack to
the `pack` branch. Friends' auto-update instances read `pack.toml` from that branch on every launch, so **only tags reach
them**, never work on `main` (that goes to [snapshots](#snapshots)). To roll everyone back, run **Actions → Release → Run workflow** with an older tag.

### Snapshots

Every push to `main` that passes `./dev smoke` and `./dev worldgen` in CI is published to the snapshot channel, for testing before a release. It
is a second Prism instance beside the normal one, with its own mods, worlds and settings. Testers import it once
(**Add Instance → Import**), and every launch then brings it up to the newest snapshot:

```
https://raw.githubusercontent.com/jdvne/rgb2/pack-snapshot/Rubies-Guns-Briars-and-Bamboos-Snapshot.zip
```

- If either fails, testers stay on the last good snapshot. A new one can take about 5 minutes to show up after CI finishes.
- Snapshots include the playtest checklist ([docs/playtesting.md](docs/playtesting.md)), whose panel names the snapshot (`Snapshot 42-abc1234`).
- Use a separate world for snapshots, and the normal instance for playing with everyone else: mod versions may differ.
- The `pack-snapshot` branch is generated by `.github/workflows/ci.yml` (`tools/pack.py snapshot`); don't edit it.

### Notes
- The dev client is offline, so Essential/online play only works via `./dev play`.
- Loom is pinned to 1.17.x because newer Loom needs Java 25.
