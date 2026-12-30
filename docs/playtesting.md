# Playtesting

The dev-only **playtest** mod puts a checklist on your screen while you play, so you never tab out to check what to test next. It lives in `mods/playtest`, is listed under `"dev"` in `packs/default.json`, loads in `./dev client` / `./dev play` and in the snapshot instance (README, "Snapshots"), and is **never** in a release.

## Which build is this?

The panel's header and the window title name the build, so several agents' work can't be mixed up. Agents name it after
their session: `./dev client --name "Open issues"` (also `./dev play --name …`, or `BUILD_NAME`). Without a name it is the
git branch, plus the folder in a worktree. The line under it gives the commit and when it was launched; `./dev results`
repeats both.

## Keys (rebind under Controls → Playtest)

| Key | Does |
|---|---|
| `Y` | mark the current item **passed** and jump to the next pending one |
| `N` | mark it **failed** and open the note box (type what's wrong, Enter saves) |
| `,` | skip it |
| `[` `]` | previous / next item |
| `'` | **run the item's setup commands** (give kits, spawn things, fast-forward the incubator) |
| `;` | add / edit a note on the current item |
| `U` | choose a checklist (progress per list, **submit & quit**, Reset) |
| `\` | hide / show the panel |

Items marked `(auto)` tick themselves when the game sees the thing happen (item in inventory, block nearby, or an event Cheloniculture announced like "scanner screen opened"). A green line under the panel tells you when one fires. You can still fail an auto-passed item with `N`.

Setup commands are sent as chat commands, so cheats must be on (the `dev` world is creative with cheats).

## Closing the loop

Fastest: press `U`, then **Submit results to Claude & quit**. The game closes and `./dev client` prints `=== PLAYTEST SUBMITTED ===` followed by the report. If the agent launched the client it sees this by itself.

Results save continuously to `config/playtest/results.json` (for `./dev client`: `runner/run/config/playtest/results.json`). Tell the agent "check my playtest results", or run:

```bash
./dev results
```

which prints pass/fail counts, every **FAILED** item with your note, and other notes. The agent fixes failures and re-runs `./dev smoke`; you press `F3+T` (assets) or relaunch (Java) and carry on.

## One session at a time

The checklists in the repo are **only what needs testing right now**. When work starts on something new:

```bash
./dev playtest-archive breeding-tree
```

moves the old checklists, their results and a readable `report.txt` into `playtest-archive/<date>_<label>/` (not shipped in any jar). Then write one fresh, short list for the new changes, carrying over only failed or untested items that still matter.

## Writing checklists

Add a JSON file at `assets/<modid>/playtest/<date>_<label>.json` (a new name each session, so old marks can't carry over). `F3+T` hot-reloads them.

```json
{ "title": "Incubator", "items": [
  { "id": "place", "text": "An incubator placed within 4 blocks of sand shows an empty clutch list",
    "setup": "Gives you an incubator",
    "hint": "shown under the current item",
    "auto": { "block_near": "cheloniculture:incubator", "radius": 8 },
    "run":  [ "give @s cheloniculture:incubator" ] }
] }
```

- `text` is the **acceptance criteria**: what is true when it works, not steps. No key instructions in it.
- `setup` says in plain words what `'` does; the panel shows it under the current item, set off by blank lines like the hint
  and the note. Required whenever `run` is set (`./dev playtest-check` enforces it).
- Give every item a `run` that gets the tester straight to the thing being tested (teleport, kit, build, fast-forward);
  add debug commands when none exist.

`auto` is one of: `{"inventory_has": "modid:item", "count": 1}`, `{"block_near": "modid:block", "radius": 8}` (max 12), or `{"signal": "modid:event"}`. Signals come from code: call `PackCore.signal("modid:event")` where the thing is observable on the client (see `client/PlaytestProbes.java`; probes only run when the playtest mod is installed). `./dev playtest-check` (also part of `./dev smoke`) validates every checklist and fails if a `signal` isn't emitted anywhere.

When you add or change a mechanic, put items for it in the current session's list in the same change.

## Debug commands that remove waiting

- `/cheloniculture lay <type> [eggs]`: pretend a turtle just laid here (an incubator within 4 blocks absorbs it)
- `/cheloniculture incubate <ticks>`: fast-forward the nearest incubator
- `/cheloniculture wildclutch <nest|lab|gravel|soul|end>`: a wild clutch (parents secret) into the incubator next to you, placing one if needed
- `/cheloniculture nesteggs pool <nest|lab|gravel|soul|end>`: two nest eggs as a nest or ruin would roll them (secret parents in chat); `eggkit`: wild and bred egg items to compare
- `/cheloniculture pair <a> [b]`: two adult turtles already in love (stand on a sand beach by water; they mate and the mother lays nearby)
- `/cheloniculture carrier <type> [baby]`: a carrier with a **bred** turtle (spawn eggs make wild ones, worth no pearls)
- `/cheloniculture tank <w> <d>`: build a tank to your east; `/cheloniculture machines <ticks>`: fast-forward nearby tubes and machines
- **Turtle spawn eggs** (Cheloniculture creative tab, one per type; the plain turtle uses vanilla's Turtle Spawn Egg): right-click the ground for an adult, sneak for a baby
- `/cheloniculture lineup`: one tagged adult of every type in a fenced pen south of you
- `/cheloniculture clutch <a> <b>`: a clutch of 3 eggs from an `a` and a `b` turtle on sand 2 blocks ahead (for the Net)
- `/rubies rig <power|range|climb|redstone|battery|hoppers|table>`: a Rubies test setup in front of you; `/rubies ff <seconds>`: run nearby machines forward; `/rubies energy <spu>`: set nearby machines' SPU; `/rubies ore [lithium|ruby]`: teleport to the nearest lithium or ruby ore; `/rubies kit`: every machine plus materials
- `/paratech rig <alloy|table|data|power|spawner|crafting|machine|storage|tubes|drones|staircase|obelisk|wire|monsters|gateway|generators|upgrade|creative|alloy_machine|breaking|processing|processing_recipes|compression|encoding>`: a Paratech setup in front of you; `ff <seconds>`, `energy <rf>`, `data` (a full data tool), `kit`, `find <large_drone|small_drone|scrap|staircase|obelisk>`, `walker [ahead|behind|stop]` (a stand-in for a second player in the staircase nearby)
- `/eateverything pen|garden|kit|grow|find vines|find wild`: every animal in a glass box, the coleslaw garden, its ingredients, ripen crops, jump to fresh chunks
- **Gene Editor** (creative tab, creative + op only): edit a turtle's gene values and slot genes on the spot
- `/cheloniculture showcase <type>`: an adult and a baby of one type in front of you (replaces the last pair)
- `/cheloniculture tidegate`: a water-filled tide gate frame 5 blocks ahead (bottom row on the ground, dark prismarine corners, slabs in front) with 7 of 8 pearls (you get the 8th); `tidegate dry` has all 8 pearls but no water (you get a bucket: empty it onto any frame); `tidegate open` opens it and sends in three bred turtles plus a tagged one; `tidegate turtles` spawns three releasable turtles where you stand
- `/cheloniculture hoppers`: a row of incubator, tide gate, nursery and tank controller ahead, each with hoppers on top, at the side and underneath (into a chest)
- `/cheloniculture nursery [nether|end]`: a nursery 3 blocks ahead built from that realm's floors (sand + water, soul sand + lava, end stone), with an Overworld, a Nether and an End hatchling and 16 seagrass
- `/cheloniculture demo`: builds a stocked tank → incubator → nursery → tank / tide gate chain south-east of you (clears that area); `machines <ticks>` fast-forwards it
- `/cheloniculture miner [worn|mending|nofuel]`: a fueled mining turtle 3 blocks ahead facing a stone wall, chest with a spare pickaxe and kelp behind it (worn: 2 uses left; mending: worn Mending pickaxe; nofuel: no kelp, so it digs slower); `miner pair`: two switched-off miners on sand plus seagrass; `miner ff <ticks>`: run the nearest miner's job now
- `/cheloniculture farmer [nofuel]`: a 9x9 field 3 blocks ahead, about half ripe, a farmer set to Field on its near left corner and a chest behind it; `farmer stationary`: a farmer in ripe wheat, chest behind, bone meal; `farmer vines`: a wall of ripe peppercorn vines (Eat Everything) beside ripe berry bushes, farmer set to a 2x6x3 field; `farmer ripen`: ripen every crop, bush and vine within 16; `farmer ff <ticks>`: run the nearest farmer's job now
- `/cheloniculture spawn <type> [baby]`, `info`, `simulate <a> <b> <n>`, `selftest`

## Sending a build to Noah (or any other tester)

Each GitHub issue carries its own testing notes, and the assignee says whose turn it is.

1. Push the change to `main`: once CI passes, it is in the tester's snapshot instance (README, "Snapshots"). In commit messages write `For #13`, not `Fixes #13`: that would close the
   issue before anyone tested it.
2. Comment on the issue: the snapshot to be on (the playtest panel shows its number), how to get to the thing quickly (`/cheloniculture spawn clay`), what should
   happen, and any question we chose an answer to. One comment per round, only what changed since the last one.
3. Add the `ready for review` label and assign the tester.

The tester's checklist marks stay on their computer, in the snapshot instance's `config/playtest/results.json`. They can
attach that file to the issue, or just comment.

The tester's list is always
[open, `ready for review`, assigned to them](https://github.com/jdvne/rgb2/issues?q=is%3Aopen+label%3A%22ready+for+review%22+assignee%3A%40me).
If it's good, they close the issue. If not, they comment what's wrong and assign it back to Josh, who (or an agent) takes the
label off, fixes it and starts again at 1. `in progress` means that a Claude session (`/implement`) is working on it right now. A new idea gets a new issue.
