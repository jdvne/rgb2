# Paratech

Designed by **Noah (Blu90)**: anomalous metal from dead drones, machines that build things physics doesn't allow, and power
from nothing. Every tunable number is in `mods/paratech/src/main/java/org/devines/paratech/Rf.java`.

## Scrantonum and the drones

| Where | What |
|---|---|
| Dead Large Drone | Surface of every overworld biome (the sea floor in oceans), as rare as a ruined portal. A jellyfish head on four claw legs. |
| Dead Small Drone | Underground, buried or on a cave floor; more common. Three arms. |
| Drone Scrap | One or two blocks in the bedrock layers, about as common as diamond ore. Never replaces bedrock. |

All are made of **Drone Shell** (slow to mine, smelts into 3 Scrantonum Nuggets) and **Drone Component** (faster, smelts into 1 ingot).
Both need a diamond pickaxe. Nothing else gives scrantonum.

## Alloy Furnace

Three inputs in any order, one of each per ingot, 10 seconds. Lava buckets only: one lasts 100 alloys.

| Ingot | Ingredients |
|---|---|
| Electronum | copper + iron + gold ingot |
| Carbon Steel | iron ingot + coal |
| Blurite | obsidian + lapis lazuli + redstone |
| Balance | scrantonum + netherite ingot |

## Data and reconstitution

The **Anomalous Data Tool** outlines anomalies near you while held (green: not recorded, gray: recorded). Sneak and use to
record. With another tool in the off hand, use copies its data over. Each tier is recorded separately.

| Data | Source |
|---|---|
| T1 Perpetual Motion | flowing water |
| T2 Perpetual Motion | a Perpetual Motion Generator 1 (nothing uses it yet) |
| T1 Formation | a monster spawner |
| T1 Spatial | the anomaly in a Paraspatial Staircase (nothing uses it yet) |

The **Reconstitution Table** has a 3x3 grid, four outer corners, and a data slot whose tool is read, not used up.
Recipes are `paratech:reconstitution` JSON (`pattern`, `corners` as top left, top right, bottom left, bottom right, `data`).

```
W . . . .      Perpetual Motion Generator 1: T1 Perpetual Motion
. k E k .      W water bucket (comes back empty), k cobblestone, E electronum
. E . E .
. k E k .
. . . . W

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
- `synergies/syn_paratech_rubies`: copper dust carries power both ways between the two mods' machines.

## Machines

**Crafting Machine** and **Reconstitution Machine**: click items into the recipe side, then supply stock by hand, hopper or tube.
Each stock slot takes only its cell's item. 100 RF a tick, one second a craft. The Reconstitution Machine needs the data tool in its slot.

## Storage and tubes

- **Slot Container** 64 of one item; **Catalog Container** 64 each of 64 items, set by hand; **Barrel Container** 64 stacks of one item.
- **Item Tube**: joins tubes and containers. Click an end at a container to make it take items out (8 every half second). Items go
  first down branches whose filter names them, then to the nearest container with room.
- **Tube Filter**: use in the air to pick up to nine items; use on an extracting end, or on the tube itself, to fit it. Sneak and
  use with an empty hand to take it back. A blank filter lets everything through.

## Paraspatial Staircase

A concrete hut on dry, fairly level land in any biome. The stairs (`world/StaircaseLayout`) repeat every 12 blocks, and invisible
`spatial_loop` blocks in the fourth turn's doorway put the player 12 higher, so the way down never ends. The layout must stay exactly
periodic: no random decay. Breaking a block beside the loop clears all of it; the real bottom is an empty landing. No light inside, and the structure's
bounds allow no mob spawning.

## Choices made where the design was open

- The Reconstitution Machine's recipe listed itself; it uses a Reconstitution Table there.
- Coils had no recipe: four ingots in the corners and a stick in the middle.
- The bank's capacity, machine buffers and craft times are ours.
- Blurite, the gearboxes and the higher cogs mostly have no use yet; they await later tiers.

## Commands (op)

`/paratech rig <alloy|table|data|power|spawner|crafting|machine|storage|tubes|drones|staircase>`, `ff <seconds>`, `energy <rf>`, `data` (a full data tool), `kit`,
`find <large_drone|small_drone|scrap|staircase>`, `selftest`. Rigs live in `command/Rigs` and are shared with the tutorials and the self test.
Textures: `tools/gen_paratech_textures.py`.
