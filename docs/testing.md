# Testing

Which test to run when, what the output means, and how to write a check that gives the same answer every time.

| Command | World | Run it | Takes |
|---|---|---|---|
| `./dev smoke` | flat | after **every** change; must pass before a merge | about half a minute, plus compiling |
| `./dev worldgen` | real terrain | also, after changing world generation: a structure, a feature, its placement or its finder | about a minute |
| `./dev smoke 7`, `./dev worldgen 7` | another seed, other dice | if you like, before a release; **never a gate** | the same |

CI runs the first two side by side on every pull request and push to `main`; a snapshot needs both to pass. It ships the jars `smoke` was run with.

Both boot a headless server with a new world, seed 1, the same dice (`mods/playtest`, `Steady`), and any free port, so worktrees can run at the same
time (two or three at once is what a 16 GB Mac takes). Don't start the same command twice in one worktree. The runner is `tools/smoke.py`; its `SUITES` table
lists each mod's command, marker and time limit.

## Reading the result

- `SMOKE OK` or `SMOKE FAILED`, then how long each suite took and any part that took over a second.
- `- ` lines are failed checks. `! ` lines are anything else that fails a run: an exception or error in the log, an entity the world refused
  (`UUID of added entity already exists`), a timeout, a server that died.
- The whole log is `runner/run-smoke/smoke.log` or `runner/run-worldgen/worldgen.log`.
- **A failure is real until shown otherwise.** Run the same command again. The same failure: fix the code or the check. A different result: the check
  depends on something it shouldn't; fix that (below). Never rerun until it passes, and never loosen a check without knowing why it failed.
- A failure on another seed only is a finding, not a blocker: fix it if it is a bug in the mod (one was: a turtle that stopped just out of reach in a
  duel), else note it in an issue and go on.

## Where a check goes

1. The mod's self-test (`/<mod> selftest`), if it can be shown on something the test builds itself. Nearly everything can.
2. The mod's `worldgen` command (Paratech's `command/WorldgenChecks`, Cheloniculture's `command/NestChecks`, Rubies' `command/OreChecks`), only if it needs the real world generator: that a structure is found, stands in the right
   ground, comes out whole. Another mod's first such check needs a `worldgen` command of its own and a line in `SUITES`.
3. The playtest checklist ([playtesting.md](playtesting.md)), if only a player can see it: rendering, GUIs, feel.

A check in the self-test that needs caves, hills or structures fails in the flat world. Build what it needs (as the glyph experiment digs its shafts) rather than
moving it to `worldgen`.

## Writing one

- **Test a rule, once.** Say in the message what should be true, and add what was found (`"..., got " + n`). Leave out what another check or the compiler shows already.
- **Build it, run it, look.** Set up a rig, call the ticks yourself (`Rig.fastForward`), check the outcome. Never wait for the server's own ticks: a suite is one long tick.
- **No clocks.** Nothing may pass or fail by how fast the computer is, and code with a time budget needs a way to test it without (`Blasts.tick(world, nanos)`).
  Don't put speed measurements in a self-test.
- **Dice** come from `world.getRandom()`, `Random.create()` or a fixed seed, never `Math.random()` or `new java.util.Random()`: `Steady` doesn't reach those.
  Entity ids start from a fixed number for each suite too (vanilla merges experience orbs by them: count an orb's `Count`, not the orbs).
  A check of odds takes enough rolls that any seed passes.
- **Chunks round spawn** are ready for entities when a suite starts: `Steady` waits for the ones spawn keeps loaded (three chunks each way), which the server doesn't
  before it says it is done. An entity spawned in a chunk that isn't ready never enters the world until the suite is over, so build near spawn.
- **Light** is worked out on another thread: call `Light.settle` (packcore) after building and before looking at crops, spawning or growth.
- **Terrain** is made on other threads too, so its details vary a little even on one seed. In `worldgen`, check what must hold for any terrain, not exact counts,
  and allow for a vanilla structure standing in ours.
- **Clean up** what you place and spawn, and put a fake player back as it was: the next suite uses the same world.
- **Keep it quick.** A part over a second shows up in the output; most of that is usually new chunks. Put rigs near spawn, and don't load land far away without a reason.
  In a big suite, run each part through `Sections` (packcore): it takes the time, and an exception in one part doesn't hide the rest.
