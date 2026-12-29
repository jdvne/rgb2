# Paratech

Designed by **Noah (Blu90)**: anomalous metal from dead drones, machines that build things physics doesn't allow, and power
from nothing. Every tunable number is in `mods/paratech/src/main/java/org/devines/paratech/Rf.java`.

## Scrantonum and the drones

| Where | What |
|---|---|
| Dead Large Drone | Sunk into the surface of every overworld biome (the sea floor in oceans) up to its rim, as rare as a ruined portal. A jellyfish head on four claw legs. A feature, so no `/locate`; `find large_drone` replays the worldgen dice. |
| Dead Small Drone | Underground, buried or on a cave floor; more common. Three arms. |
| Drone Scrap | One or two Deepslate Embedded blocks in the bedrock layers, about as common as diamond ore. Never replaces bedrock. |

All are made of **drone shell** (20 seconds with a diamond pickaxe, smelts into 3 Scrantonum Nuggets) and **drone components** (about one
second, smelts into 1 ingot). Both need a diamond pickaxe. Nothing else gives scrantonum. Each comes in variants that convert alike
(block tags `paratech:drone_shells`, `paratech:drone_components`): shell plain, ridge, vented, scorched and deepslate embedded; component
plain, core, conduit and deepslate embedded. The works are sealed in shell on every side; only the large drone's knee joints show.

## Alloy Furnace

Three inputs in any order, one of each per ingot, 10 seconds. Lava buckets only: one lasts 16 alloys. `synergies/syn_paratech_rei` puts these and the reconstitution recipes in REI.

| Ingot | Ingredients |
|---|---|
| Electronum | copper + iron + gold ingot |
| Carbon Steel | iron ingot + coal |
| Blurite | obsidian + lapis lazuli + redstone |
| Balance | scrantonum + netherite ingot |

## Data and reconstitution

The **Anomalous Data Tool** outlines anomalies near you while held (green: not recorded, gray: recorded). Sneak and use to
record; monsters only from 5 blocks away (`Rf.CAPTURE_RANGE`, eyes to hitbox) and outlined only then: ghasts and wardens are meant to be hard. With another tool in the off hand, use copies its data over. A higher tier replaces the
lower ones of its kind and does for their recipes.

| Data | Source |
|---|---|
| T1 Perpetual Motion | flowing water |
| T2 Perpetual Motion | a Perpetual Motion Generator 1 (nothing uses it yet) |
| T1 Formation | a monster spawner |
| T1 Spatial | the anomaly in a Paraspatial Staircase, or an End Gateway |
| T2 Spatial | what a Gateway Experiment leaves where it puts someone (nothing uses it yet) |
| T1 Thaumaturgy | an enchanting table or a brewing stand (nothing uses it yet) |
| T1 Null | the void: look straight down into it, or be in it (nothing uses it yet) |
| T1 Monster | any other hostile mob (nothing uses it yet) |
| T2 Monster | blaze, enderman, ghast, piglin brute, guardian, shulker, evoker (entity tag `paratech:monster_data_2`; nothing uses it yet) |
| T3 Monster | ender dragon, wither, warden, elder guardian (`paratech:monster_data_3`; nothing uses it yet) |

The **Reconstitution Table** has a 3x3 grid, four outer corners, and a data slot whose tool is read, not used up.
Recipes are `paratech:reconstitution` JSON (`pattern`, `corners` as top left, top right, bottom left, bottom right, `data`).

```
W . . . .      Perpetual Motion Generator 1: T1 Perpetual Motion
. k E k .      W water bucket (comes back empty), k cobblestone, E electronum
. E . E .
. k E k .
. . . . W

B . . . .      Gateway Experiment: T1 Spatial
. . L C .      B blurite, L log, C electronum coil, S sapling of the same wood (one recipe per wood)
. L S L .
. C L . .
. . . . B

E . . . E      Spawner Generator: T1 Formation
. # T # .      E electronum, # iron bars, T carbon steel, S scrantonum
. T S T .
. # T # .
E . . . E
```

## Power

RF; with Rubies, 1 RF = 1 SPU. A source feeds the machines it touches once a second. Banks don't feed banks.

- **Perpetual Motion Generator 1**: 10 RF a tick.
- **Spawner Generator**: 100 RF a tick per block that stands in a monster spawner's spawning space (4 sideways, 1 up or down).
  Touching blocks pool their power.
- **Electronum Battery** 5,000 RF. **Electronum Battery Bank** 100,000 RF, keeps its charge when broken, drains one battery and charges another.
- **Electronum Wire** (2 electronum and 1 carbon steel make 8) joins wire and machines on all six sides: up to 500,000 RF a tick per run, any distance, no loss (`power/ElectronumWire`).
- `synergies/syn_paratech_rubies`: copper dust carries power both ways between the two mods' machines, and electronum wire joins Rubies' machines.

## Gateway Experiment

A half block. Use it, and for 50,000 RF (all it stores) it puts the player at a random spot in its own chunk, from above the bedrock layers to
the build limit, safe or not. It leaves a `gateway_residue` entity there: invisible, untouchable, gone after 10 minutes. The data tool outlines it like any anomaly
and records T2 Spatial from it, within 5 blocks. It is there around you as you arrive, so the quickest way is to record at once.

## Machines

**Crafting Machine** and **Reconstitution Machine**: click items into the recipe side, then supply stock by hand, hopper or tube.
Each stock slot takes only its cell's item, shown faded when it is out; slots without a cell are gray. 100 RF a tick, one second a craft. The Reconstitution Machine needs the data tool in its slot.

## Storage and tubes

- **Slot Container** 64 of one item; **Catalog Container** 64 each of 64 items, set by hand; **Barrel Container** 64 stacks of one item.
  They show what they hold on their sides; the catalog goes through its items, one a second.
- **Item Tube**: joins tubes and containers. Click an end at a container to make it take items out (8 every half second). Items go
  first down branches whose filter names them, then to the nearest container with room.
- Items move at once; `tube/TubeShow` tells nearby clients the route, and they draw the item gliding along it. The **Opaque Item Tube** (crafted 1:1
  from a tube and back) hides them.
- **Tube Filter**: use in the air to pick up to nine items; use on an extracting end, or on the tube itself, to fit it. Sneak and
  use with an empty hand to take it back. A blank filter lets everything through.

## Paraspatial Staircase

An industrial shed on dry, fairly level land in any biome: gray concrete, deepslate and andesite, with an iron door and a lantern, and by Noah's
wish nothing bright and no copper. The stairs (`world/StaircaseLayout`) repeat every 12 blocks, and invisible
`spatial_loop` blocks in the fourth turn's doorway put the player 12 higher, so the way down never ends. The layout must stay exactly
periodic: no random decay. Breaking a block beside the loop clears all of it; the real bottom is an empty landing. No light inside, and the structure's
bounds allow no mob spawning. While the loop is intact, one player at a time can be inside the structure's bounds (`world/StaircaseGuard`); others are
put back where they were.

## Basalt obelisk

After [SCP-9429](https://scp-wiki.wikidot.com/scp-9429) by Ampyrsand (CC BY-SA 3.0): the idea only, no text. In forests only (forest, flower, birch, old growth birch, dark forest, pale garden), a 23-wide, 53-high
block of basalt with one walkway climbing round it to the roof (`world/ObeliskLayout`). It is antimemetic: a client doesn't draw it until its
player is within 10 blocks or has stared at it for 3 seconds, and forgets it past 48 blocks, where staring does nothing (rules in `world/ObeliskLayout`, applied by `client/ObeliskMemory`). It stays solid, keeps its shadow and
never shows on maps. Everything on it must be an `ObeliskBlock`, or it would hang in the air.

Extremely rare: spacing 200, separation 100 chunks. The widest in vanilla is the woodland mansion's 80 and 20. Counting valid sites over three
seeds gives one obelisk per 12,000 blocks square, against one mansion per 9,000: a bit over half as many. `find obelisk` looks 12 cells (about
38,000 blocks) out.

## Choices made where the design was open

- The Reconstitution Machine's recipe listed itself; it uses a Reconstitution Table there.
- Coils had no recipe: four ingots in the corners and a stick in the middle.
- The bank's capacity, machine buffers and craft times are ours.
- Blurite, the gearboxes and the higher cogs mostly have no use yet; they await later tiers.

## Commands (op)

`/paratech rig <alloy|table|data|power|spawner|crafting|machine|storage|tubes|drones|staircase|obelisk|wire|monsters|gateway>`, `ff <seconds>`, `energy <rf>`, `data` (a full data tool), `kit`,
`find <large_drone|small_drone|scrap|staircase|obelisk>`, `selftest`. Rigs live in `command/Rigs` and are shared with the tutorials and the self test.
Textures: `tools/gen_paratech_textures.py`.
