# Playtesting

The dev-only **playtest** mod puts a checklist on your screen while you play, so you never tab out to check what to test next. It lives in `mods/playtest`, is listed under `"dev"` in `packs/default.json`, loads in `./dev client` / `./dev play`, and is **never** in the `.mrpack` friends download.

## Keys (rebind under Controls → Playtest)

| Key | Does |
|---|---|
| `Y` | mark the current item **passed** and jump to the next pending one |
| `N` | mark it **failed** and open the note box (type what's wrong, Enter saves) |
| `,` | skip it |
| `[` `]` | previous / next item |
| `'` | **run the item's setup commands** (give kits, spawn things, fast-forward the incubator) |
| `;` | add / edit a note on the current item |
| `U` | choose a checklist (shows progress per list; has Reset) |
| `\` | hide / show the panel |

Items marked `(auto)` tick themselves when the game sees the thing happen (item in inventory, block nearby, or an event Cheloniculture announced like "scanner screen opened"). A green line under the panel tells you when one fires. You can still fail an auto-passed item with `N`.

Setup commands are sent as chat commands, so cheats must be on (the `dev` world is creative with cheats).

## Closing the loop

Results save continuously to `config/playtest/results.json` (for `./dev client`: `runner/run/config/playtest/results.json`). Tell the agent "check my playtest results", or run:

```bash
./dev results
```

which prints pass/fail counts, every **FAILED** item with your note, and other notes. The agent fixes failures and re-runs `./dev smoke`; you press `F3+T` (assets) or relaunch (Java) and carry on.

## Writing checklists

Drop a JSON file in any mod at `assets/<modid>/playtest/<name>.json` (files sort by name, so prefix with `1_`, `2_` …). `F3+T` hot-reloads them.

```json
{ "title": "Incubator", "items": [
  { "id": "place", "text": "Place it near sand", "hint": "shown under the current item",
    "auto": { "block_near": "cheloniculture:incubator", "radius": 8 },
    "run":  [ "give @s cheloniculture:incubator" ] }
] }
```

`auto` is one of: `{"inventory_has": "modid:item", "count": 1}`, `{"block_near": "modid:block", "radius": 8}` (max 12), or `{"signal": "modid:event"}`. Signals come from code: call `PackCore.signal("modid:event")` where the thing is observable on the client (see `client/PlaytestProbes.java`; probes only run when the playtest mod is installed). `./dev playtest-check` (also part of `./dev smoke`) validates every checklist and fails if a `signal` isn't emitted anywhere.

When you add a mechanic, add checklist items for it in the same change.

## Debug commands that remove waiting

- `/cheloniculture lay <type> [eggs]`: pretend a turtle just laid here (an incubator within 4 blocks absorbs it)
- `/cheloniculture incubate <ticks>`: fast-forward the nearest incubator
- `/cheloniculture pair <a> [b]`: two adult turtles already in love (stand on a sand beach by water; they mate and the mother lays nearby)
- `/cheloniculture spawn <type> [baby]`, `info`, `simulate <a> <b> <n>`, `selftest`
