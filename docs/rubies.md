# Rubies

Called DevineMod until 0.11.0 (`devinemod:` ids in old worlds load as `rubies:`, see `mixin/RenamedNamespaceMixin`).
Rubies, lithium and a small copper-wire power network: a generator makes **SPU** (Standard Power Units),
copper dust carries it, and machines spend it. Ported from the standalone 1.21.1 mod (`~/git/devinemod`) into this pack;
this folder is now its home.

Power is stored and moved in RF, the pack's small unit (1 SPU = 10 RF, `packcore/Power`); amounts here are in SPU, as `Spu.java` writes them (`Power.spu(n)`).

All tunable numbers live in `mods/rubies/src/main/java/org/devines/rubies/Spu.java`.

## Materials

| Thing | Notes |
|---|---|
| Lithium Ore / Deepslate Lithium Ore | Veins of up to 7, 4 tries per chunk at any height, plus extra tries under deserts, badlands and savannas. Needs a stone pickaxe. Drops Raw Lithium (fortune applies) and 2 to 5 XP; silk touch keeps the block. |
| Ruby Ore / Deepslate Ruby Ore | Dense patches: a `random_patch` of 10 small veins (size 6) packed into about 9×5×9 blocks, one patch every ~8 chunks, y -56 to 32 (most around -40 to 0). Needs an iron pickaxe. Drops Raw Ruby (fortune applies) and 3 to 7 XP; silk touch keeps the block. `worldgen/*/ruby_ore_patch.json`. |
| Sapphire Ore / Deepslate Sapphire Ore | The ruby's twin, 40 blocks higher: the same patches as often, y -16 to 72 (most around 12 to 44), so mostly in stone. Counted in 289 chunks: 4.7 ruby ore a chunk at y -11 on average, 4.4 sapphire ore at y 26. Same pickaxe, XP and drops (Raw Sapphire). `worldgen/*/sapphire_ore_patch.json`. |
| Raw Ruby → Ruby | Furnace or blast furnace. Raw ruby and ruby came from Cheloniculture (`cheloniculture:ruby`/`raw_ruby` load as the Rubies items); `syn_cheloniculture_rubies` keeps raw ruby in Cheloniculture's brushing loot. Textures: `tools/gen_item_textures.py`. |
| Ruby Dust | Burr mill: one from a ruby, two from raw ruby. No uses yet, and none for the ruby. |
| Raw Sapphire, Sapphire, Sapphire Dust | As the ruby's: furnace or blast furnace, and one dust from a gem, two from a raw one. No uses yet. Not in Cheloniculture's brushing loot. |
| Raw Lithium or the ore → Lithium Ingot | Furnace or blast furnace. |
| Lithium Dust | Burr mill: two from raw lithium. Smelts or blasts into an ingot, so a raw lithium makes two. |
| Lithium Plate | 2×2 lithium ingots at the machining table. |
| Copper Dust | Grind a copper ingot (one dust) or raw copper (two) in the burr mill; the only way to make it. It is the wire, and smelts back into a copper ingot. |
| Iron Dust, Gold Dust | Ground in the burr mill: one from an ingot, two from raw ore (ore doubling). Smelt or blast back into ingots. |
| Stone and earth | Burr mill, one into one: stone → cobblestone → gravel → sand; deepslate → cobbled deepslate → gravel; mossy cobblestone → gravel; dirt → a block of clay (as vanilla's dripstone does with mud). With Cheloniculture, end stone → crushed end stone (`synergies/syn_cheloniculture_rubies`), the same as by hand. |
| Scrantonum Dust | With Paratech (`synergies/syn_paratech_rubies`): one from any block of a drone, shell or component, or from a Scrantonum Ingot. Smelts or blasts into an ingot, so a shell makes one where the furnace alone gets 3 nuggets; a component makes one either way. |
| Burr | Iron ingots `I I ` over `IIII` at the machining table. Two go into a burr mill. |

## Copper power

- **Copper dust** is laid like redstone (redstone's model shapes, with each flat layer at its own height so branches don't z-fight; its own copper-grain dust textures from
  `tools/gen_rubies_textures.py`, tinted by glow). It links to dust beside it, climbs onto the block beside it (unless
  a solid block sits over the lower dust; glass doesn't count), and drops off ledges. It can lie on anything with a full
  top or a hopper, and climbing uses the same test, so every link goes both ways. It breaks when the block under it
  goes. It never interacts with vanilla redstone.
- Powered dust glows (tint), gives light 1 to 4, and throws electric sparks; each machine that receives a push throws a
  spark too.
- The glow is recomputed at the end of the tick around whatever changed, two reaches (30 dust) out, so its cost doesn't grow with
  the network. Nothing in the network code loads chunks, or tells neighbors about a glow (that would): dust or machines in unloaded
  chunks are just not connected, and dust in a chunk that loads is worked out again.
- A dust **touches** the blocks on its four sides and the block under it. Machines it touches join the network.
- A source's network starts at the dust touching it (hop 1) and reaches **15 hops**. The glow (POWER 15 down to 1) shows
  the reach: dust past 15 stays dark.
- Once a second a live source gives up to **20 SPU** to each machine in its network that has room, nearest first, while its
  own SPU lasts. It pays for exactly what was taken (`CopperEnergySink.receiveCopperEnergy` returns that), down to the last RF. Several sources add up. Machines right next to the source count too. All rates in `Spu.java` are per second; power moves once a
  second (`Spu.PULSE`).
- Sources: the generator and the battery buffer. Sinks: the burr mill, both machining tables and the buffer. Buffers never
  feed other buffers.
- One rule set (`power/CopperWire`) drives both the glow and the pushes, so what glows is what gets power.

## Machines

| Machine | Holds | What it does |
|---|---|---|
| Simple Generator | 400 SPU | Burns any furnace fuel (bucket remainders come back). 4 SPU per second of burning (coal = 320 SPU). When full, the burn pauses (no fuel wasted) and resumes once power is drawn. Charges a Lithium Battery in its second slot 20 SPU per second. Lit while burning. The screen: fuel, three flames over an arrow that fills toward the next SPU, battery. |
| Burr Mill | 100 SPU | Grinds ingots into one dust, raw ore into two, and stone and earth a step finer, 5 seconds each, 10 SPU charged when a grind completes. Waits below 10 SPU. |
| Machining Table | 100 SPU | A 4×2 grid. Patterns match anywhere on the grid and mirrored left to right. 10 SPU per craft. Recipes are `rubies:machining` JSON (pattern + key). |
| Auto Machining Table | 200 SPU | Makes one machining recipe over and over, 5 seconds and 20 SPU each (twice the hand table's price), charged when it is done. Set the recipe as ghost items: click a cell with the item on the cursor (an empty cursor clears it), or the + on an REI page. Each cell has a stock slot under it that takes only its item, so no part can crowd out another; a craft draws from any of them. Changing a cell throws out the stock it no longer takes. Waits, and uses nothing, without power, parts or room. What a recipe gives back (an empty bucket; no recipe does yet) goes in a slot beside the product. Crafted from the hand table, a crafter, 4 lithium plates and 3 copper dust. Its lamps are on while it works. |
| Battery Buffer | 2,000 SPU | Drains a Lithium Battery (20 SPU per second) and pushes onto the wire. Its front shows a 0 to 4 bar gauge. |

- Lithium Battery: holds 200 SPU, with an item bar and tooltip. Crafted from plates, a lithium ingot and copper dust.
- A machine shows a small copper socket, sunk into its casing (a flat overlay on its texture), at the bottom middle of
  each side a copper wire runs into. Dust lying on top of a machine still powers it but shows no socket.
- Breaking a machine keeps its SPU on the item (`rubies:energy` component, shown as "Stored: N SPU"), and placing it
  back restores the SPU. Items in it drop.
- **Old saves** counted in SPU. Machines now save `Rf` (the old key, `Energy`, is only read), and the component is saved as `{rf: n}` (a bare
  number is read as SPU), so everything is converted once, whenever it is next loaded.
- **Hoppers**:
  - Generator: fuel and batteries go in from the top and sides. Full batteries and non-fuel leftovers (buckets) come out
    the bottom.
  - Mill: anything with a grinding recipe goes in from the top and sides. The product comes out the bottom.
  - Buffer: batteries go in from the top and sides, and empty ones come out the bottom.
  - Table: no hopper access.
  - Auto table: what its pattern needs goes in from any side; what it makes comes out of any (a hopper: the bottom).
- GUIs are drawn in code (`client/Gui`, `client/MachineScreen`), vanilla style. Empty slots show gray silhouettes
  (`textures/gui/slot_*.png`, generated); the SPU gauge's tooltip is just the number. A starved mill or table pulses
  its arrow red and shows a red lightning bolt with "Needs N SPU" under it. No other explanation text. The button above the last inventory column switches every power
  number that player sees between SPU and RF (1 SPU = 10 RF).
- **REI**: `synergies/syn_rei_rubies` has a Burr Mill and a Machining Table page, filled from every `rubies:grinding` and
  `rubies:machining` recipe whichever mod adds it, with the time and power. A machining pattern whose mirror image is another layout
  flips between the two, a second each, and recipes that differ only in what goes in (the stones that grind into gravel) share a page the same way
  (`synergies/syn_packcore_rei`, `Merging` has the rule). A click on a machine's arrow opens its page, and
  the + there moves the ingredients in (or sets the auto table's pattern, `PatternTransferHandler`). If a screen's arrow moves, move its click area in `ReiClientPlugin` too.

## Balance

Rubies is the stage before Paratech's free power. In RF, with what each number is measured against:

| | Rubies | Paratech |
|---|---|---|
| Generator | 40 a second, 3,200 per coal, 45 coal an hour | Perpetual Motion 1: 200 a second, so five generators; 2: 500 |
| Wire, to each machine | 200 a second: one Perpetual Motion 1 | Electronum Wire: 500,000 a tick, needed from the second generator on |
| Battery | 2,000 | 5,000 |
| Block store | 20,000 | 100,000 |
| A piece of work | grind or craft 100 (32 per coal), craft by machine 200 | break or place a block 500, craft 2,000, smelt 5,000, alloy 50,000 (0.16, 0.6, 1.6 and 16 coal) |

## Changes from the standalone mod

- The foods (squid, parrot) moved to their own mod, Eat Everything (`docs/eateverything.md`).

- Ported from 1.21.1 to 1.21.4: registry keys, the new recipe/item-model/loot JSON formats, data components for energy,
  the fuel registry, and the new block update methods.
- Copper dust is now its own block. It used to be a redstone-wire subclass with a mixin. The glow used to spread only
  horizontally while energy spread in 6 directions; now they share one rule set.
- Adjacent machines get power through the same wire push instead of a separate direct feed.
- Retuned: every rate is per second (numbers under "Balance"), and a full generator pauses its burn. Raw ore grinds into two dust, and dust smelts back into ingots.
- Implemented battery charging (generator) and draining (buffer), which were stubs before. Added battery, buffer, port and new machining table
  textures (`tools/gen_rubies_textures.py`). Downscaled the 256px burr mill textures to 16px.
- Added tool tags so ores and machines mine at the right speed and need the right tool. Fixed the silk-touch loot predicate.
- Added the SPU-keeping drops that the old README promised.
- Hoppers can no longer push into output slots.
- The generator no longer pretends to emit redstone power.

## Dev tools

- `/rubies rig <power|range|climb|redstone|battery|hoppers|table|auto|grinding>`: build a test setup in front of you (`auto`: two auto tables fed and emptied by hoppers, on a burr and on whichever mod's recipe has the most kinds of parts; `grinding`: a charged mill for each kind of stone, earth and so on, and a drone's blocks; a synergy adds its own to `RubiesCommand.GRINDS`).
- `/rubies ff <seconds>`: run machines within 24 blocks forward. Ticks are interleaved, so wire pushes land mid-run.
- `/rubies energy <spu>`: set the energy, in SPU, of machines within 8 blocks.
- `/rubies ore [lithium|ruby|sapphire]`: count that ore in the 7×7 chunks around you and take you to the nearest; if there is none
  (chunks made before the ore existed), it tries fresh terrain 2048, 4096 and 6144 blocks ahead.
- `/rubies kit`: every machine, a battery, dust and ingots.
- New grinding recipes: one item in, so the self-test can follow it through every cooking, stonecutting, crafting and grinding recipe that takes one kind
  of item and fail if anything can be worked into more of itself.
- `/rubies selftest`: what `./dev smoke` runs (`RUBIES_SELFTEST PASS/FAIL`).
- `/rubies worldgen`: what `./dev worldgen` runs: counts both gems in the 169 chunks around spawn (`command/OreChecks`).
- Tutorials: `tutorial/RubiesTutorials` (the `tryitout` entrypoint). Textures for the battery, buffer, both tables, ports, ruby and sapphire ore, and ruby, sapphire, lithium and scrantonum dust: `tools/gen_rubies_textures.py`; gems and raw gems: `tools/gen_item_textures.py`.
