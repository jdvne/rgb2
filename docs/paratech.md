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
second, smelts into 1 ingot). Both need a diamond pickaxe. Nothing else gives scrantonum; with Rubies, its burr mill
grinds either into one Scrantonum Dust, which smelts into an ingot. Each comes in variants that convert alike
(block tags `paratech:drone_shells`, `paratech:drone_components`): shell plain, ridge, vented, scorched and deepslate embedded; component
plain, core, conduit and deepslate embedded. The works are sealed in shell on every side; only the large drone's knee joints show.

## Jewels and gearboxes

Crafting parts, all made at a crafting table. **Jewels** (redstone, lapis, diamond, gold, blurite, balance): five of the material in a plus.
**Scrantonum** and **Netherite Gearbox**: carbon steel ingots in the corners, four matching cogs on the sides. Redstone, gold and diamond
jewels are used below, and blurite ones in the bridges; the lapis and balance ones and both of these gearboxes have no use yet.

## Alloy Furnace and Alloy Machine

Three inputs in any order, one of each per ingot, 10 seconds. The furnace takes lava buckets only: one lasts 16 alloys. The **Alloy Machine** makes the same
alloys as fast on 250 RF a tick (50,000 RF an ingot, which is also what it holds), and keeps its progress when power runs short. Both are `machine/AlloyingBlockEntity`; they differ in `heat()`. `synergies/syn_paratech_rei` puts these and the reconstitution recipes in REI.

| Ingot | Ingredients |
|---|---|
| Electronum | copper + iron + gold ingot |
| Carbon Steel | iron ingot + coal |
| Blurite | obsidian + lapis lazuli + redstone |
| Balance | scrantonum + netherite ingot |

## Containment blocks

Plain blocks for building, mined with any pickaxe (`/paratech rig containment`, checks in `command/ContainmentChecks`).
```
encoded iron ingot  nether quartz  encoded iron ingot        encoded carbon steel ingot  durable plating                    encoded carbon steel ingot
nether quartz       glass          nether quartz             encoded obsidian            Light Containment Block            encoded obsidian
encoded iron ingot  nether quartz  encoded iron ingot        encoded carbon steel ingot  hyper-compressed scrantonum sheet  encoded carbon steel ingot
```
- **Light Containment Block**: takes an iron pickaxe under a second, and explosions break it.
- **Heavy Containment Block**: obsidian's blast resistance, and in `minecraft:wither_immune`, so neither a wither's skulls nor its rage break it. A thaumic blast leaves it too. An iron pickaxe takes about 6 seconds, a diamond one 5.

## Armor

Crafted from ingots in vanilla's shapes, mended with the same ingots, and enchanted and trimmed like any other. The materials are in `Armor.java`, the pieces in `ModItems`, textures (worn and not) from `ARMOR` in the texture generator.

| | Helmet, chestplate, leggings, boots | Toughness each | Durability | Enchantability |
|---|---|---|---|---|
| Iron, for comparison | 2, 6, 5, 2 | 0 | x15 | 9 |
| Carbon Steel | 2, 7, 6, 2 | 1 | x24 | 9 |
| Diamond, for comparison | 3, 8, 6, 3 | 2 | x33 | 10 |
| Scrantonum | 3, 8, 6, 3 | 2 | x66 | 10 |

**Scrantonum Armor** also keeps off magic: an eighth of it for each piece, half for a set (`Tuning.SCRANTONUM_WARD`). Magic is the damage type tag `#paratech:magical`: Witches, Evoker fangs, potions of Harming (drunk or
thrown) and Poison, which all share vanilla's two magic types, the Warden's sonic boom (not its blows), a Type Blue Being's sapping, glitched residue and the blast of a Thaumaturgy Experiment 2. All of those pass armor, and the blast and the Being pass Resistance and
enchantments too, so it isn't done with armor points but in `Armor.ward`, called by `mixin/WardMixin` just before effects and enchantments. Protection takes its usual share of what is left. The blast still does 50 hearts to
someone in a full set with Protection IV. New magical damage goes in that tag.

**Scrantonum tools** (sword, pickaxe, axe, shovel, hoe) are diamond's in speed, damage and what they can mine, with twice the durability (3,122). Recipes are vanilla's with Scrantonum Ingots, and Carbon Steel Ingots for the sticks; Scrantonum Ingots
mend them. What they do beyond diamond is in `Tools`, and goes by two tags, both `#paratech:anomalous`:
- Blocks: the pickaxe, axe, shovel and hoe mine them twice as fast, Efficiency and Haste included (`mixin/MiningMixin`). That goes for the wrong tool too, which is then twice as fast as a diamond one and still gets no drops. In it: every see-through block
  (`OPENWORK`), glyphs and the obelisk; and of vanilla's, spawners and vaults, enchanting tables, brewing stands, ender chests, beacons, conduits, respawn anchors, lodestones, crying obsidian,
  reinforced deepslate, creaking hearts, soul sand and soil, and all sculk.
  Drone shells, drone components and the Block of Scrantonum are only metal and not in it.
- Creatures: the sword does half again as much damage to them, enchantments included, before armor (`mixin/StrikeMixin`). In it: Type Blue Being, Fastfoot, Witch, Evoker, Illusioner, Vex, Warden, Enderman, Endermite, Shulker, Ender Dragon, Wither, both
  Guardians, Breeze and Creaking.

Anything new of the kind goes in the tag; the self test insists on it for `OPENWORK` and for blocks that hold data.

`/paratech rig armor` shows the sets on armor stands. The check is `command/ArmorChecks`.

## Paintings

Ten, up to 4 by 3 blocks, that hint at things in the mod. Any painting item can turn out to be one, and the creative menu has them all with vanilla's. They are data only: `data/paratech/painting_variant`, vanilla's
`placeable` tag, a title and an author in the language file, and a scene in `PAINTINGS` in the texture generator (`paint` gives it brush marks and a frame). A title may be dry, but never says what the picture is of.
With the mod switched off the variants aren't loaded, and ones already hung turn into another painting for good. `/paratech rig paintings` hangs them all; the check is `command/PaintingChecks`.

## Data and reconstitution

The **Anomalous Data Tool** outlines anomalies near you while held (green: not recorded, gray: recorded). Sneak and use to
record; monsters only from 5 blocks away (`Rf.CAPTURE_RANGE`, eyes to hitbox) and outlined only then: ghasts and wardens are meant to be hard. With another tool in the off hand, use copies its data over. A higher tier replaces the
lower ones of its kind and does for their recipes.

The tool shows what is on it (`data/DataToolLook`, worked out from whatever kinds and tiers `AnomalyData` has; the client's item model property is `client/DataToolProperty`). Each
kind lights one of the eight lights round its display. What the display shows (the "core") goes by the highest tier of each kind, added up, as a share of all there is: off (nothing), a green
beat on a line (anything), a cyan wave (20%), a blue swirl (40%), a violet storm (70%), and white-hot with flares round the casing (everything, so a new tier puts a full tool back to violet). `/paratech data stages`
gives one of each, and both looks of the Linking Tool. It, the Linking Tool and Cheloniculture's Genome Scanner are one family, drawn in `tools/handhelds.py`.
The two scanners are devices with a screen, laid out as their recipes are: here a wide display, Scrantonum between electronum under it, and a grip of iron and steel.

| Data | Source |
|---|---|
| T1 Perpetual Motion | flowing water |
| T2 Perpetual Motion | a Perpetual Motion Generator 1 |
| T3 Perpetual Motion | a Perpetual Motion Generator 2 |
| T4 Perpetual Motion | a Perpetual Motion Generator 3 |
| T5 Perpetual Motion | a Perpetual Motion Generator 4 |
| T6 Perpetual Motion | a Perpetual Motion Generator 5 |
| T7 Perpetual Motion | a Perpetual Motion Generator 6 |
| T8 Perpetual Motion | a Perpetual Motion Generator 7 |
| T9 Perpetual Motion | a Perpetual Motion Generator 8 (nothing uses it yet) |
| T1 Formation | a monster spawner |
| T1 Spatial | the anomaly in a Paraspatial Staircase, or an End Gateway |
| T2 Spatial | what a Gateway Experiment leaves where it puts someone |
| T1 Processing | a finished Processing Experiment, while it has power |
| T2 Processing | a Block of Mekhanite (nothing uses it yet) |
| T1 Thaumaturgy | an enchanting table or a brewing stand |
| T2 Thaumaturgy | a Type Blue Being |
| T3 Thaumaturgy | the orange mote a Thaumaturgy Experiment 2 leaves (nothing uses it yet) |
| T1 Memetics | any Class F glyph, or an engraved block of the basalt obelisk |
| T2 Memetics | any Class E glyph |
| T1 Null | the void: look straight down into it, or be in it (nothing uses it yet) |
| T1 Monster | any other hostile mob |
| T2 Monster | blaze, enderman, ghast, piglin brute, guardian, shulker, evoker (entity tag `paratech:monster_data_2`; nothing uses it yet) |
| T3 Monster | ender dragon, wither, warden, elder guardian (`paratech:monster_data_3`; nothing uses it yet) |

The **Reconstitution Table** has a 3x3 grid, four outer corners, and a data slot whose tool is read, not used up. A recipe that needs several kinds of data needs them all on that one tool
(record both, or copy one tool to another); the Reconstitution Machine works the same way.
Recipes are `paratech:reconstitution` JSON (`pattern`, `corners` as top left, top right, bottom left, bottom right, and `data`: one kind, a list of kinds that are all needed, or left out).

```
W . . . .      Perpetual Motion Generator 1: T1 Perpetual Motion
. k E k .      W water bucket (comes back empty), k cobblestone, E electronum
. E . E .
. k E k .
. . . . W

T . . . T      Perpetual Motion Generator 2: T2 Perpetual Motion
. c r c .      T carbon steel, c iron cog, r redstone, C electronum coil
. r C r .
. c r c .
T . . . T

R . . . G      Perpetual Motion Generator 3: T3 Perpetual Motion
. C g C .      R redstone jewel, G gold jewel, C electronum coil, g iron gearbox,
. s 2 s .      s carbon steel cog, 2 Generator 2
. C g C .
G . . . R

g . . . g      Perpetual Motion Generator 4: T4 Perpetual Motion
. B S G .      g iron gearbox, B electronum battery, S steel gearbox, G gold jewel,
. n 3 n .      n scrantonum nugget, 3 Generator 3
. G S B .
g . . . g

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

C . . . C      Processing Experiment: no data
. I s I .      C electronum coil, I iron block, s steel gearbox, c scrantonum cog
. s c s .
. I s I .
C . . . C

g . . . g      Hyper-Compression Machine: T1 Processing
. i o i .      g iron gearbox, i iron ingot, o gold coil, M basic machine core,
. M s M .      s steel gearbox, C electronum coil
. i C i .
g . . . g

i . . . T      Material Encoding Machine: T1 Processing
. o d o .      i iron ingot, T carbon steel ingot, o gold coil, d diamond,
. C G C .      C electronum coil, G glass, u copper coil, M basic machine core
. u M u .
T . . . i

z . . . w      Perpetual Motion Generator 6: T6 Perpetual Motion
. g Q e .      z, w hyper-compressed scrantonum and carbon steel sheets, g encoded gold, e encoded electronum,
. D 5 D .      Q quantum coil, D diamond jewel, 5 Generator 5
. e Q g .
w . . . z

s . . . s      Perpetual Motion Generator 5: T5 Perpetual Motion
. c i c .      s steel gearbox, c encoded copper, i hyper-compressed iron sheet, S scrantonum, 4 Generator 4
. S 4 S .
. c i c .
s . . . s

S . . . S      Perpetual Motion Generator 7: T7 Perpetual Motion
. D R D .      S hyper-compressed carbon steel sheet, D durable plating, R redstone jewel, T TNT,
. T 6 T .      6 Generator 6
. D R D .
S . . . S

D . . . D      Perpetual Motion Generator 8: T8 Perpetual Motion
. E Q E .      D durable plating, E electronic plating, Q quantum coil, L lava bucket (comes back empty),
. L 7 L .      7 Generator 7
. E Q E .
D . . . D

E . . . E      Quantum Coil: T1 Processing (the issue says "Production")
. o O o .      E encoded electronum, o gold coil, O encoded obsidian, S hyper-compressed carbon steel sheet
. o S o .
. o O o .
E . . . E

Q . . . Q      Processing Experiment 2: T1 Processing
. E c E .      Q quantum coil, E electronic plating, c encoded copper ingot, S hyper-compressed copper sheet
. c S c .
. E c E .
Q . . . Q
```

Ingredients for later things, from an ordinary crafting table (rows top to bottom):
- **Complex Machine Core**: iron ingot, electronum coil, iron ingot; carbon steel cog, basic machine core, carbon steel cog; iron ingot, electronum coil, iron ingot.
- **Durable Plating**: three iron, three carbon steel, three iron hyper-compressed sheets.
- **Electronic Plating**: three electronum, three gold, three copper hyper-compressed sheets.
- **Iron Gearbox Frame**: an iron gearbox on each side of a hyper-compressed iron sheet, encoded iron ingots in the corners. **Steel Gearbox Frame**: the same with steel gearboxes and carbon steel. Both are ordinary
  blocks as well, as hard as a block of iron.

## Power

One kind of power for the whole pack, in two unit sizes: 1 SPU = 10 RF. Code, commands and this page use RF; players read SPU unless they click the unit button on a
powered machine's screen (above the last inventory column), which is remembered on their computer (`config/packcore-client.json`) and changes every number they see. A source feeds the machines it touches once a second. Banks don't feed banks.

- **Perpetual Motion Generators 1 to 8**: 10, 25, 50, 100, 250, 500, 1,000 and 2,500 RF a tick, handed out once a second; Electronum Wire and banks take all of it, copper dust 200 RF a second to each machine. Each stores 200 ticks' worth; the eighth fills a bank in two seconds. One block class and one block entity
  (`machine/PerpetualMotionBlock` has the rate and the data).
- **Creative Generator**: for testing. No recipe, unbreakable in survival, drops nothing. It pushes 1,000,000,000 RF every tick instead of once a second, through
  carriers whose limit is per tick (`Power.Carrier.everyTick`), so each run of Electronum Wire on it moves its full 500,000 RF a tick. Copper dust still gets one push a second, and passes on its usual 200 RF.
- **Spawner Generator**: 100 RF a tick per block that stands in a monster spawner's spawning space (4 sideways, 1 up or down).
  Touching blocks pool their power.
- **Electronum Battery** 5,000 RF. **Electronum Battery Bank** 100,000 RF, keeps its charge when broken, drains one battery and charges another. **Electronum Battery Bank 2** 500,000 RF, otherwise the same (`machine/BatteryBankBlock` has the capacity; one block entity).
  Its recipe is of the type `paratech:charged`: a shaped one whose result gets the power of everything that goes in, so three full banks make one with 300,000 RF. `/paratech rig bank_2`; `command/BankChecks`.
  ```
  T B T      Electronum Battery Bank 2 (crafting table)
  B C T      T carbon steel ingot, B electronum battery bank, C electronum coil
  T B T      three banks: the right cell of the middle row is steel, as Noah wrote it
  ```
- **Electronum Wire** (2 electronum and 1 carbon steel make 8) joins wire and machines on all six sides: up to 500,000 RF a tick per run, any distance, no loss (`power/ElectronumWire`).
- `synergies/syn_paratech_rubies`: copper dust carries power both ways between the two mods' machines, up to 200 RF a second from each source to each machine whichever mod it is from (`Spu.WIRE_PER_SECOND`), and electronum wire joins Rubies' machines.

## Item Bridge, Power Bridge and Linking Tool

Two of a kind, linked, carry items or power through the air (`bridge/`, numbers in `Rf.java`). Both recipes make two and need T2 Spatial data. Click one with the **Linking Tool**, then the other; sneak and
use to clear the tool. Once a first bridge is chosen, one node of the tool is lit and beads run along an arc to the other.

```
T . . . T      Item Bridge: T2 Spatial              T . . . T      Power Bridge: T2 Spatial
. i C i .      T encoded carbon steel ingot,        . E B E .      T encoded carbon steel ingot,
. G b G .      i hyper-compressed iron sheet,       . C b C .      E encoded electronum ingot,
. i C i .      C electronum coil, b blurite         . E B E .      B electronum battery, C electronum coil,
T . . . T      jewel, G encoded gold ingot          T . . . T      b blurite jewel
```

- **Links** work both ways, one partner each, in the same dimension. Linking a linked bridge again frees its old partner; breaking one frees the other. They are kept in `Bridges`, saved with the
  dimension and not in the blocks, so both ends agree even while one isn't loaded. Distance is a straight line, to the nearest block.
- A bridge whose other end isn't loaded waits: nothing is sent, spent or loaded.
- **Item Bridge**: nine slots in, nine out. An item costs 10 RF a block, and each bridge holds 100,000 RF, so 10,000 blocks is the most. Eight items every half second, like a tube.
  - **Power goes in and stays in.** It is a sink like any machine: no bank, wire, dust or machine can take any out. It keeps its charge when broken, as machines do.
  - **Linked bridges share it**, both ways and for free, so powering one end is enough. The sender pays from its own bank first, and what it lacks for the items it is sending comes straight out of its partner's.
    Power never moves from one bank to the other, so none is made, lost or passed back and forth. When both together can't pay for one item, nothing moves. If power is short, whoever sends first gets it.
- **Power Bridge**: 0.1% lost a block, so 1% every 10, at most 999 blocks (at 1,000 nothing would arrive). It stores nothing: `receive` pushes the power out at the other end at once, by the rules of any push, so banks
  don't feed banks over it either, and there is no limit but the wires' own. One push crosses each bridge once (`crossed`), so rings of them end.
- What rounding leaves over (`owed`, thousandths of RF, 10 RF at most) comes out later, so exactly the stated share is lost. `Power.flow()` tells a bridge what kind of push it is in; anything new that calls
  `receive` from outside `Power.push` must go through `Power.flowing`.
- **Trails**: with a Linking Tool in either hand, a ribbon shows between linked bridges (blue for items, orange for power) wherever it passes within 64 blocks, and a fainter one from a bridge clicked first to
  the player. `bridge/BridgeTrails` sends holders the links near them (at most 64, out of `Bridges`, only when they change); `client/BridgeTrailView` draws the part nearby. Walls hide it.
- `/paratech rig item_bridge`, `item_bridge_shared` (only one end powered), `item_bridge_empty` (neither), `item_bridge_drain` and `power_bridge`; the checks are in `command/BridgeSelftest`.

## Gateway Experiment

A half block. Use it, and for 50,000 RF (all it stores) it puts the player at a random spot in its own chunk, from above the bedrock layers to
the build limit, safe or not. It leaves a `gateway_residue` entity there: invisible, untouchable, gone after 10 minutes. The data tool outlines it like any anomaly
and records T2 Spatial from it, within 5 blocks. It is there around you as you arrive, so the quickest way is to record at once.

## Processing Experiment

Takes in 100 iron, 10 carbon steel and 1 scrantonum cog, one a second, then works on for 100 seconds: 211 seconds at 100 RF a tick, 422,000 RF in all.
- Once complete it is a source of T1 Processing data, but only while it goes on getting its 100 RF a tick. The data tool sees block states only, so the stage is
  one (`ProcessingExperimentBlock.STAGE`: idle, working, dormant, source).
- Cogs go in by hand, hopper or tube, in any order, and never more than it still needs (`room`; tubes go through its own `storage`, since Fabric's wrapper would
  put in a whole stack at once). It gives none back except by hand.
- Short of cogs it waits and uses nothing; short of power it waits too. Broken, silk touch or not, it loses everything: progress, charge and the
  cogs in it (`MachineBlockEntity.dropsItems`). A world that should start with a finished one sets the block entity's `Processed` NBT.
- `/paratech ff 220` on `/paratech rig processing` skips the wait.

## Processing Experiment 2

The heart of a structure of 3 x 3 x 3 blocks (`machine/ProcessingStructure`). Layers from the bottom up; C any cut copper, F Steel Gearbox Frame, T any copper trapdoor, X the experiment, . the block to process:
```
C C C    C F C    C C C
C X C    F . F    C F C
C C C    C T C    C C C
```
- Using it on its own shows a blueprint to that player only: phantom blocks where something is missing, red outlines round what is in the way (`machine/Blueprints`, `client/BlueprintView`). Using it again says how many blocks are
  wrong and takes the blueprint away. Once all is right, using it takes the structure into use.
- The trapdoor can be on any of the four sides and in any position. Weathered and waxed copper counts. A block may already be in the middle.
- Nothing is replaced: the blocks stay, and `client/HullRenderer` draws the finished look over them while the experiment's state is `formed` or `charged`. It looks at the structure every tick and is `loose`
  again as soon as a part is missing; its charge stays.
- The finished look: a copper coil on every side, braces over the corners, gears on an axle in the closed sides, a deep frame round the opening, and below a collar with arrows to where the power goes in. It stands out 2 to 7
  pixels, into whatever is right beside it. The 16 lamps round each coil are a gauge of its power, and the gears turn faster as it fills. At work there are arcs from coil to coil and a glow in the middle; then a wave of gold
  (Mekhanite), torn rings in cyan and magenta (scrap) or a pale ring that falls in on itself (nothing).
  - Shapes are `models/block/hull/` from `tools/gen_paratech_models.py`, at half size as a model can't be that big. `client/HullMesh` keeps and draws them, leaves out what a full block hides, and has one of two sides draw what is on
    their edge. `client/HullMotion` adds up the gears' angle; `client/HullSparks` has the light, a function of time and state. These three are plain math, without the game.
  - Players' games know only `ProcessingExperiment2BlockEntity.Shown`: power in eighths, when the work began, what came out last and when. What comes out is sent once it has, never before.
  - From 72 blocks away only the faces that look outward are drawn, and from 64 no arcs.
- Built, it takes power from below (the only side that isn't walled in) and holds 100,000 RF. With that and a block in the middle it works for three seconds, uses up all of it, and the block becomes one of three things:
  - a **Block of Mekhanite**, if it is the right one of 15: coal, copper, iron, gold, emerald, redstone, lapis, diamond, netherite, quartz, electronum, carbon steel, blurite, scrantonum, balance;
  - **Encoded Scrap**, if it is another of those;
  - air, if it is anything else.
- The right one follows from the world's seed and how many were made in the world (`machine/Mekhanite`, pure; only the count is saved, one for all dimensions), and after each success it is a different one. Clients are never told.
  `/paratech mekhanite` tells an operator.
- It leaves its own work alone until that is taken out. It doesn't start on a container with something in it, an unbreakable block, or water and the like.
- Encoded Scrap is only decoration. Mekhanite holds T2 Processing data; any pickaxe gets it, but a diamond one takes a minute, a wooden one four.
- `/paratech rig processing_2` has the parts, `processing_2_built` a working one with two of each block. Checks: `command/Processing2Checks`.

## Iron Heart

A structure of 5 x 5 x 5 blocks round an Iron Heart Core (`heart/`; the one list of its parts is `heart/IronHeartStructure`). Layers; S Iron Sheet Frame (62), G Iron Gearbox Frame (40), B Iron Bars (20), C the core, . nothing (2):
```
bottom and top    second and fourth    middle
S S S S S         S S S S S            S S S S S
S G G G S         B G G G B            B G G G B
S G B G S         B G B G B            . G C G .
S G G G S         B G G G B            B G G G B
S S S S S         S S S S S            S S S S S
```
- The core shows its blueprint and counts mistakes as Processing Experiment 2 does, and the same use starts it once all is right. Walled in, it can't be reached, so **an empty hand on any part of the structure does the same** (`IronHearts.behind`).
  The two hollows can be along either axis, and have to be empty only to start it.
- **Nothing is replaced.** While it runs (`active` on the core), every block of it is as hard as bedrock: `IronHearts.holds` looks at the cores that are loaded, and four mixins ask it (`HeldHardnessMixin` for picks, pistons, machines and thaumic
  blasts; explosions; and `World.breakBlock` and `removeBlock` for withers and dragons). Creative players can't break it either. Commands can: if a part goes, it stops; if the core goes, so does everything about it. No block remembers anything.
- **The Heart** (`heart/TheHeart`) is an invisible mob a sixteenth of a block bigger than the structure on each side, so that whatever hits the structure hits it. It is never saved: the core makes one if it has none, and one that no core knows is gone in a tick. It
  never moves, dies or thinks, and no creature goes after it by itself.
- **Blows** count if someone, something, an explosion or a Damage Machine deals them; cactus, fire and lava don't. They add up in the core: every 10 hearts is an iron ingot, a big blow gives several, 64 at most. Vanilla's half second between two blows holds, so only
  bullets, which go past it, are quicker. The ingots land on the side of whoever struck; a Damage Machine (an ingot every two seconds, 1,000 RF) keeps them.
- It **wails** when it is hurt, at most once a second. After **10 minutes** unhurt, counted in its own ticks, it **calls**: a drone, "Your work is unfinished." once to each player, and whoever presses no movement key walks to it, screens open or not, until they stand beside it.
  A blow ends that. Wail, drone and call all reach `Tuning.HEART_RANGE`, 96 blocks. Flying players, sleepers and spectators aren't moved.
  - The server only says that it calls, twice a second (`HeartCall`); the player's own game presses the keys (`client/HeartPull`, `HeartPullMixin`) and lets go by itself a second and a half after the last word.
- **Rust**: an Iron Sheet Frame rusts at once with water on any of its six sides (still, flowing or in a waterlogged block; not rain). Mined, it is clean again. A running Iron Heart stops at 47 rusted frames of 62 (three quarters) and is left as its blocks, rust and all. Below that it cleans
  one every 10 seconds, but none that is still in water. Rusted frames don't do for building it.
- The look: `client/HeartRenderer`, with the hull of Processing Experiment 2 (`HullMesh` does sides of three and of five blocks): `models/block/hull/heart_*`. A gear of 20 teeth drives four of 8 on each side, in surges, over a glow that beats with the heart in the two hollows. What lies over a rusted frame is tinted.
- The voice: `tools/gen_paratech_sounds.py` (the same needs as Gunner's) puts its events into `sounds.json` and leaves the others alone.
- `/paratech rig iron_heart` has the parts and a table that makes a core, `iron_heart_active` a running one with a Damage Machine, `iron_heart_calling` one that calls in 5 seconds, `iron_heart_rusting` one frame short of stopping. Checks: `command/IronHeartChecks`.

## Blocks you can see into

What is rare, magical or anomalous isn't a painted cube but a model with openings, with what makes it special glowing or turning inside (`ModBlocks.OPENWORK`):

| Block | Inside |
|---|---|
| Item Bridge, Power Bridge | a tall blurite crystal in two coils; a small one between two coils and their lightning |
| Perpetual Motion Generators 1 to 8 | a water wheel under falling water, an overbalanced wheel, two meshed cogs, rings round a core, Newton's cradle, a chip in a coil over its circuit board, an explosion between two plates of dynamite, over and over (only a picture: it hurts and breaks nothing), a white-hot lump over lava between four heating elements |
| Electronum Battery Bank 1 and 2, Creative Generator | four cells with light rising in them; slimmer, banded ones round a great coil; an endless figure eight |
| Thaumaturgy Experiment | an obsidian altar on books; the diamond jewel between its horns burns like a star while it runs |
| Thaumaturgy Experiment 2 | an orange spark under four claws, ringed by motes; it flares and the base cracks open during the countdown |
| Glyph Experiment | a slate with an eye on every side over a desk of ink, orange at work |
| Processing Experiment | a core between two rings of teeth: dark, orange (working), dull green (done, no power), bright green (a source) |
| Processing Experiment 2 | a block between two loops of copper that can't settle on what it is: dull, orange (built), one material after another (charged) |
| Gateway Experiment | a ring of log round a pool of green light |
| Reconstitution Table and Machine | something being rebuilt out of light between violet crystals |
| Spawner Generator | a cage, one for all that touch, with a lump of drone metal in each block, linked up, on fire while it works |

- Everything else stays a plain cube: ordinary machines (furnaces, crafting, breaking, placing, damage, compression, encoding, handiwork, drugs) and containers.
- Models and block states come from `tools/gen_paratech_models.py`, their textures from `tools/gen_paratech_textures.py`. Run both. The first also reports anything a model names that isn't there, and block textures nothing uses.
- No block entity renderers (but for the hull of Processing Experiment 2's structure): what moves is an animated texture, and `extrude` makes such a picture solid, edges included. What glows has `light_emission`.
- They aren't opaque, so light passes through them (one level is lost). Otherwise they are solid cubes as before, for redstone, torches, mobs, suffocation and hits. The Gateway is half a block, as before.
- The generators face whoever places them; those in old worlds face north. The bridges and the bank look the same with or without power: no block state says which it is.
- What is joined to them shows (`machine/Joints`): a cable ends in a socket in the frame, in the block's own colors, and a lead with power running through it goes from there to what it feeds (coils, axle, core, cells). A tube gets a wider socket with a pipe inside, or a shut one where nothing takes items; a hopper's spout counts as a tube. Copper dust runs up to a copper block at the foot of a side and climbs from there, and on top it lies on a lid. A machine right beside one gets a cable's socket if power passes between the two (a generator and a bank, not two generators or two banks of either kind). Those that are no frames have their own answer: a clamp round a claw of Thaumaturgy Experiment 2, a terminal on the Gateway's rim and a mast on its corners. Nothing joins the first Thaumaturgy Experiment, the Glyph Experiment or the Reconstitution Table, which is for hands: tubes and wires pass it by (`TubeBlock.shuns`), and an end from an older world lets go at the tube's next update.
- No block state for that: `client/JointModel` looks at the neighbors' states when a chunk is drawn, so old worlds need nothing, and a socket is there just when the wire is drawn reaching the block. The models are `models/block/joint/<block>_<cable|tube|dust>_<side>`; another mod's blocks join through `Joints.FOREIGN` (Rubies' dust and machines, in `syn_paratech_rubies`).
- After changing a model or a joint, run `tools/check_paratech_joints.py` (about two minutes): it tries every joint alone and every two together, in all states, and finds gaps, flicker, and anything in the way of a moving part.
- Generator 1's water is vanilla's `water_flow` in the color of the biome. The wheel turns clockwise seen from its front, so the water falls on its right, as you face it, and runs off to the left below; turn one and the other has to follow.
- `/paratech rig models_connected` has all of them with cables, tubes and dust.
- `/paratech rig models` has them all, idle and working. The check is `command/ModelChecks`.

## Machines

**Crafting Machine** and **Reconstitution Machine**: click items into the recipe side, then supply stock by hand, hopper or tube.
Each stock slot takes only its cell's item, shown faded when it is out; slots without a cell are gray. 100 RF a tick, one second a craft. The Reconstitution Machine needs the data tool in its slot, unless the recipe needs no data.

**Breaking Machine**: breaks the block in front of it for 500 RF and keeps the drops in nine slots, for hands, hoppers or tubes.
- It works like plain netherite tools, whichever suits the block: the same drops (no silk touch or fortune), experience and time, but at least a second a block.
- It leaves alone, and spends nothing on: unbreakable blocks, fluids and fire. Everything else breaks, chests, machines, spawners and beehives included (the bees fly out).
- It takes in what was in the block too. `machine/Spills` breaks the block and catches the item entities it throws out (`SpillMixin`), so any mod's container works.
- When the drops and contents don't all fit it waits, with the block unbroken, until it is completely empty. Then it breaks the block anyway, keeps what fits and drops the rest
  where the block was. `Spills.contents` is the forecast for that; a container it doesn't know breaks without the wait, and still loses nothing.
- A redstone signal stops it, and a jukebox in front is one while its song plays.
- Six facings; the front faces whoever places it.
- A Tube Filter in its filter slot limits what it breaks. While one is in, the screen shows its list (nine ghost slots; the list stays on the filter) and a button: **Whitelist** breaks only what is listed,
  **Blacklist** everything else. The button's setting is the machine's. An empty list keeps nothing out in either mode, as in a tube. A block kept out costs nothing and doesn't crack.
- A block goes by its item or the one picking it gives: wheat by wheat seeds, a wall torch by the torch. What has no item (frosted ice) can't be listed.
- The filter is no drop: hoppers and tubes don't see it, and a machine with only a filter in it counts as empty. `/paratech rig breaking_filter`; `command/FilterChecks`.

**Damage Machine**: hurts one mob in the block in front of it for 10 points, 500 RF a blow, one blow a second at most, and keeps what the mobs it kills drop: items in nine slots
(hands, hoppers, tubes), experience in a store of its own.
```
hyper-compressed gold sheet  encoded diamond       hyper-compressed gold sheet
copper coil                  complex machine core  copper coil
hyper-compressed gold sheet  encoded diamond       hyper-compressed gold sheet
```
- Six facings and redstone as for the Breaking Machine. The nearest mob that can be hurt is hit; a blow that does nothing (invulnerable, or only just hurt by something else) is free. Armor counts.
- It hits every mob, villagers and bosses too, but no tamed animals, players or armor stands.
- A kill counts as a player's for the drops and nothing else: `machine/Executioner` is a fake player that the mob believes it was last hurt by, for the length of the blow. The blow itself has no attacker,
  so nothing gets angry, and no statistic, advancement or enchantment (Looting) is involved.
- `machine/Spills` catches items and orbs as the mob dies. It strikes only while one of the nine slots is free; what still doesn't fit falls where the mob was.
  What comes out after the moment of death stays outside: an Ender Dragon's experience, the small slimes.
- The button on its screen gives all the experience to whoever clicks it. Broken, the machine lets it out.

**Hyper-Compression Machine** and **Material Encoding Machine**: one material in, one item out. A sheet takes 30 seconds at 200 RF a tick (120,000 RF, more than
a battery bank holds; the machine holds 40,000), an encoded item 5 seconds at 1,000 RF a tick (100,000 RF, which is also what the machine holds). Both are
`machine/ConverterBlockEntity`, and their conversions are JSON (`paratech:compression`, `paratech:encoding`: `ingredient`, `result`, optional `count` and `time`,
whose defaults are in `Rf.java`).
- Hyper-Compressed Sheets take four ingots: copper, gold, iron, netherite, electronum, carbon steel, scrantonum, balance.
- Encoded Ingots take one: copper, iron, gold, electronum, carbon steel, blurite ingot, obsidian, diamond, emerald.
- The Hyper-Compression Machine runs only with water on one of its six sides: a source, flowing water or a waterlogged block. The water isn't used up.
- Both keep their progress while they wait for power or water. Iron sheets and most encoded ingots go into the bridges and the Linking Tool.

**Placing Machine**: the Breaking Machine's counterpart, the same block class around `machine/PlacingMachineBlockEntity`: same six facings, redstone and pace (one block a second at most).
- It places the first of the blocks and buckets in its nine slots that can go in front of it, for 500 RF. When nothing can, it spends nothing.
- The item's own placing code runs, so the rules are a player's (support, entities in the way, water and grass give way, slabs double up) and shulker boxes and battery banks keep what they hold.
  It counts as clicking the machine's front: logs lie along it, stairs and machines turn as if a player stood in its place.
- `Placement` must keep overriding `canReplaceExisting`: vanilla's automatic context calls itself forever for a slab on a slab.
- Buckets of water, lava, powder snow and mobs work as in a player's hand: the mob comes out, slabs get waterlogged, and water goes into its own water again and again, using up buckets.
  The empty ones go to a tenth slot, all that hoppers and tubes can take from. When it is full (16), full buckets wait, but blocks in the other slots are still placed.
- It takes no operator blocks.
- Facing the same spot as a Breaking Machine it makes a loop that loses nothing, shulker boxes included.

**Furnace Machine**: smelts at furnace speed on 25 RF a tick (5,000 RF for an ordinary item), using the vanilla smelting recipes, so ours with a count work too.
Only things that smelt go in. Experience builds up as in a furnace, for whoever next takes from the output by hand or breaks the machine.

**Handiwork Machine**: a button on its screen sets it to one of two modes.
- **Internal**: manual tasks on 25 RF a tick. Its one task is reading the Guide (below): a Copper Nugget every 30 seconds, 15,000 RF each, and the book stays. Hoppers and tubes
  take the nuggets, never the book. Another task goes in `HandiworkMachineBlockEntity.job` and `isValid`.
- **External**: it clicks what is in front of it as a player would, 250 RF a click: shears a sheep, milks a cow, strips a log, tills dirt, saddles a pig, turns a key in a vault, opens a door with an empty hand.
  - It reaches the block in front only, with the creature or thing nearest to it first, then the next, then the block. Players, and items on the ground, are left out.
  - It has a main hand and an off hand, tried in that order. Tagging pliers need both: the pliers in one, name tags in the other. Hoppers and tubes fill the main hand, and only top up the off hand.
  - Tools wear and stacks shrink in their slots. All else comes out in nine slots: what the click gives, what falls, and what an item turned into (milk). Without a free slot it doesn't click; what still doesn't fit falls in front.
  - A click that does nothing is free, and it tries again every two seconds. That goes for whatever needs a player who is there: screens (chests, villagers), riding, sleeping, leads, and holding a button down (bows, food).
  - Brushing is the exception: five seconds of holding the brush, for the price and wear of one click.
  - A second button: **Repeat** clicks once a second and a redstone signal stops it; **On signal** clicks once each time a signal comes on, for doors. The machine doesn't pass a signal on through itself, so one on it doesn't open the door as well.
  - Nothing is used in the air but buckets and bottles, on the fluid in front. Placing blocks is the Placing Machine's work.
  - It clicks in the name of whoever placed it (or, for an older one, first opens it): a wolf it tames is theirs, and a vault opens once for them, by hand or by machine. A vault still wakes only for a player nearby who hasn't opened it.
  - Six facings. `machine/Clicker` is the fake player; `/paratech rig handiwork_blocks` and `handiwork_mobs`; `command/ClickChecks`.

The Furnace Machine and the Handiwork Machine when internal are `machine/WorkBlockEntity`: one slot in, one out; short of power they wait and keep their progress.

## Storage and tubes

- **Slot Container** 64 of one item; **Catalog Container** 64 each of 64 items, set by hand; **Barrel Container** 64 stacks of one item.
  They show what they hold on their sides; the catalog goes through its items, one a second.
- **Item Tube**: joins tubes and containers. Click an end at a container to make it take items out (8 every half second). Items go
  first down branches whose filter names them, then to the nearest container with room.
- Items move at once; `tube/TubeShow` tells nearby clients the route, and they draw the item gliding along it. The **Opaque Item Tube** (crafted 1:1
  from a tube and back) hides them.
- **Tube Filter**: use in the air to pick up to nine items; use on an extracting end, or on the tube itself, to fit it. Sneak and
  use with an empty hand to take it back. A blank filter lets everything through.

## Quiet Library

A small birch and dark oak library, only in normal Birch Forests (not old growth), one try every 20 chunks. `/paratech find quiet_library`, `/paratech rig library`.
- `world/LibraryLayout` works everything out from the seed, so each chunk can build its own part: 63 shelves, 10 to 16 of them chiseled, with 4 to 8 enchanted books, some plain ones,
  and always exactly one Guide in a random slot. A quarter have an enchanting table; the others have a lectern there,
  and three lecterns in four hold *Things Among the Birches* (`world/LibraryPoems`): a poem a page about each of the mod's other structures, none of them named. A new structure needs a poem: add it to
  `SUBJECTS` and write its page in the language file. `/paratech rig library_poems` always has the book.
- All wood, but for the footing under it: stripped birch logs at the corners, birch plank walls on a course of dark oak.
- `world/QuietLibrary` finds level, dry ground and builds. It fills shelves through their saved form, since `setStack` needs a world and there is none during world generation.
- The floor in the aisles is wool. It really is quiet.

**Guide to Hide Tanning Vol. 3** (`GuideItem`): hold use for 30 seconds and a Copper Nugget drops, again and again; letting go starts the read over. It fits chiseled bookshelves.
For testing, `/paratech read` makes your next read take one second. **Copper Nugget**: vanilla has none in 1.21.4, so it is ours; nine to and from a copper ingot.

## Paraspatial Staircase

An industrial shed on dry, fairly level land in any biome: gray concrete, deepslate and andesite, with an iron door and a lantern, and by Noah's
wish nothing bright and no copper. The stairs (`world/StaircaseLayout`) repeat every 12 blocks, and invisible
`spatial_loop` blocks in the fourth turn's doorway put the player 12 higher, so the way down never ends. The layout must stay exactly
periodic: no random decay. Breaking a block beside the loop clears all of it; the real bottom is an empty landing. No light inside, and the structure's
bounds allow no mob spawning.

Any number of players can be inside. The loop lifts each on their own, so a friend a few steps ahead is really 12 blocks up once they are through. To hide
that, each client draws the others at the nearest copy of where they are (`Stairwell.shift`): one turn lower, one higher, or as they are.
- Nearest is measured along the stairs, half a turn's walk at most, not in height: the two ends of one flight are 6 blocks apart in height, half a turn, and in plain sight. Two people
  half a turn's walk apart always have a wall between them, so nobody is seen to switch copies or could be seen in both (the self test looks along the sight lines).
- Only from a lap and a half before the loop down. Above that, and once the loop is broken, everyone is drawn where they are. The one seam left: somebody who has been
  through, turns back and climbs a whole turn past where the loop put them drops out of the sight of a friend still in the last turn, who has not been through.
- It is drawing only (`client/StairCopies`): others are moved for the length of a frame and back, so name, shadow, light and culling go along. Whoever the loop lifts is put up there at once
  on other clients instead of gliding. Hits, clicks and sounds, footsteps included, still belong to the real spot.
- No teleport is needed for a lift, so nobody far from the server feels one (`world/StairLift`). The player's own game touches the loop first, moves them up between two ticks (`client/OwnLift`) and says so; the server, which
  got their step into the loop just before, checks that it has them in an intact loop with room above, and moves them up too before it reads their next step. If the word is false they are put back; if none comes within 10 ticks
  the server lifts them itself. It never does while a teleport is unconfirmed (`mixin/TeleportAccessor`), and it names a height, not a difference: lifts once added up, and took everyone but the host into the sky.
- Alone, `/paratech walker [ahead|behind|stop]` walks a stand-in for a second player through the nearest staircase with you, sent to your client only.

## Basalt obelisk

After [SCP-9429](https://scp-wiki.wikidot.com/scp-9429) by Ampyrsand (CC BY-SA 3.0): the idea only, no text. In forests only (forest, flower, birch, old growth birch, dark forest, pale garden), a 23-wide, 53-high
block of basalt with one walkway climbing round it to the roof (`world/ObeliskLayout`). It is antimemetic: a client doesn't draw it until its
player is within 10 blocks or has stared at it for 3 seconds, and forgets it past 48 blocks, where staring does nothing (rules in `world/ObeliskLayout`, applied by `client/ObeliskMemory`). It stays solid, keeps its shadow and
never shows on maps. Everything on it must be an `ObeliskBlock`, or it would hang in the air.

Extremely rare: spacing 200, separation 100 chunks. The widest in vanilla is the woodland mansion's 80 and 20. Counting valid sites over three
seeds gives one obelisk per 12,000 blocks square, against one mansion per 9,000: a bit over half as many. `find obelisk` looks 12 cells (about
38,000 blocks) out.

The carved blocks (`OBELISK_GLYPH`) give T1 Memetics. The data tool outlines them only once the obelisk itself is noticed.

## Cognitohazards and glyphs

A cognitohazard (`memetic/Cognitohazard`) is an attribute of a player (two of them also of mobs), not a status effect: milk does nothing, and it survives saving, logging out and
changing dimension. Death or a cure ends it, unless a Cognitohazard Blocker is at work. The numbers for this and the next few sections are in `Tuning.java`, but for Split Vision's. Class F is the mildest, then class E:

| Hazard | What it does |
|---|---|
| **Class F** | |
| Speed Reduction | 15% slower, as Slowness I |
| Hunger | as Hunger I |
| Blindness | black fog, but you see 20 blocks instead of the effect's 5 |
| No Backwards Movement | the back key does nothing on foot or in water. Riding, gliding and creative flight are free |
| **Class E** | |
| Overheating | half a heart every 4 seconds (own damage type, past armor) unless in water, powder snow, a cauldron of either, falling rain or snow, or the End. Freezing does nothing to you |
| Grounded | no jumping |
| Speed Increase | 20% faster, as Speed I |
| Tunneled | the left and right keys do nothing, as with No Backwards Movement |
| Blind Spot | a black blot over the middle of the screen, crosshair included, 18% of the screen's height in each direction, in first person only. From an orange mote only (Thaumaturgy Experiment 2); it has no glyph |
| Split Vision | the view of a prey animal: each half of the screen is its own eye, turned 33 degrees outward, and one of them is lazy. In first person only; see below |

- A player sees theirs as icons at the top right, under the status effects, and by name at the left edge of the inventory.
- Mobs can have only Overheating and Speed Increase (`Cognitohazard.mobs`), from glyphs too, and keep them until they die. A mob is any `MobEntity`, so no armor stands. Wardens have no eyes for glyphs
  (`#paratech:sees_no_glyphs`), and Overheating doesn't hurt mobs that fire can't. It runs from the mob's own tick (`mixin/MobEntityMixin`), so no list of mobs is kept.
- **Cures**: getting into a bed (all class F ones, with no need to sleep; never a class E one), Amnesia Worm Essence and amnestics.
- The fog, the blot, the split view, the icons and the back and side keys are up to the client (`client/HazardView`, `client/SplitView`, `mixin/client`), which is told only of its own player's hazards.

**Glyphs** (`memetic/GlyphBlock`), one per hazard but Blind Spot (`Cognitohazard.glyph`), each its own symbol, in a gray for class F and an orange for class E, hang flat on a wall. A glance is enough: a player who has one in view gets its hazard at once, creative players
too, from up to 32 blocks away (20 with the Blindness cognitohazard; the Blindness *effect* keeps out every glyph) and up to 35 degrees from the crosshair, which is about the top and bottom edge of the screen. Walls and doors hide a glyph if they hide all of it;
glass, plants and water don't. The server looks every 3 ticks. It never searches blocks: glyphs are points of interest (`ModBlocks.GLYPH_POI`), which the world itself keeps a list of, and only
those in view that would give something new cost any rays (a look takes some 25 microseconds), except for a player who has yet to earn Death Perception.
Mobs look once a second, each at its own moment, and share one lookup per chunk a second (`memetic/MobGlyphs`): 500 mobs cost about 70 microseconds a tick, which the self test logs.
Nothing breaks a glyph (pistons, explosions, water), but it goes with the block behind it. `world/GlyphFeature` scatters them on cave walls of plain
stone and deepslate only, ten times as likely at the bottom of the world as from y 128 up, and never within 6 blocks of the surface. Those are class F only: class E glyphs are found in structures and come from the Glyph Experiment.

### Split Vision

The geometry and its numbers are in `memetic/SplitVision`, which knows nothing of the client, so the self test can check it; `client/SplitView` draws it.

- On a 16:9 screen each eye sees 70 degrees, so together 136 (an ordinary view has 102 at a field of view of 70). They overlap by 4 degrees, right at the bridge of the nose, a dark line down the middle:
  what is straight ahead is at each half's inner edge, partly behind that line and less than half as sharp as usual. Your own field of view setting makes no difference.
- Each eye has its own crosshair, at what you truly look at: blows, digging and shots still go there. An eye that has strayed so far that it can't see that has none.
- The lazy eye (left or right, by player) drifts off now and then, in the first 4 seconds and then in three of every four stretches of 16 seconds: up to 8 degrees toward the nose, 1 away from it and 3 up or down, 3.5 seconds each way,
  so under 4 degrees a second. Vanilla's Distortion Effects option scales that; at 0 the eyes stand still, and the view splits and mends at once instead of in a second.
- Aiming takes one eye, so the view mends while it is zoomed in to three quarters or less: a raised gun, a scope, a spyglass, Zoomify. A drawn bow doesn't do it.
- It is class E because it is always in the way of whatever you do and a bed would be too easy a cure, as for Blind Spot; class F ones are a nuisance.

The world is still drawn only once a frame. Drawing it twice would mean two cameras for Sodium's list of visible chunks and for all that Iris keeps from frame to frame. `mixin/client/GameRendererMixin` widens the projection instead, for the picture (140 by 129 degrees)
and for culling, and after the world, but before the hand and the HUD, the post effect `split_vision` bends that picture into the two halves: two passes over the screen. `SplitVision.View.source` and the shader `post/split_vision.fsh` are the same mapping: change both.
With an Iris shader pack on, or if the effect won't load, the view stays whole and just gets a dark strip down the middle: shader packs draw the hand into the picture, and it would be bent too. Fabulous graphics needs nothing of its own, since it is done by the time the world is.

### Sealed Chamber

A tomb of deepslate bricks in the Deep Dark (`world/ChamberLayout`, a pure function of the seed): walls two blocks thick, no way in, six coffins along the sides and a bigger one in the middle, soul
lanterns, and 14 class E glyphs with all five kinds among them. The coffins hold nothing. Its height is anywhere the Deep Dark is at that spot with solid rock all round, each as likely. Chambers are about twice as common as ancient cities and keep
5 chunks from them (`structure_set/sealed_chambers.json`). Whoever gets inside its bounds is told at the bottom of the screen, for 6 seconds: "There are dangerous things in this chamber that cannot be unseen."
(`world/SealedChamber`); the names of the hazards they get meanwhile wait behind that.
Sculk never touches it: it spreads during worldgen into the chunks beside its own, bricks included, so every chunk next to a chamber builds it again as its last step (`BuiltPiece.generate`), before any player can be there.
It stands inside the rock, never in the open (`world/ChamberRock`). The height is chosen from the generator's own noise, caves, water and lava included, on every side of the walls and `CHAMBER_ROCK` blocks out;
where no height is all rock the best one will do if at most `CHAMBER_OPEN` of what was looked at is open, else there is no chamber (about 1 in 20 fewer than without this). Caves and ravines carved later can't be foreseen,
nor lakes and geodes, so as the chamber is built it also gets a skin of deepslate (stone higher up), one to three blocks thick, over whatever is still open. Chambers in chunks that already exist stay as they are.

### Glyph Experiment

Made on a Reconstitution Table, with T1 Memetics and T1 Thaumaturgy data on the one tool:

```
blurite ingot  ink sac  blurite ingot        corners: books
feather        diamond  feather
blurite ingot  ink sac  blurite ingot
```

Using it takes 10 experience levels and nothing else. It then lights up and draws glyphs in all chunks within 8 of its own, a chunk a tick from the nearest out: some 300 in all, one in twelve of them class E, on plain stone and
deepslate only, below y 63 and ever more of them deeper down. It never loads a chunk: it waits a minute for those that aren't there and leaves the rest. It goes on after a restart, and can be used again.
Glyphs in caves you have mined out or built in are fair game, if the wall is plain stone or deepslate.

## Amnesia Worms

One in ten blocks of dirt (plain dirt only, no silk touch) also drops an Amnesia Worm. It is gone after 30 seconds on a player or 10 on the ground, and lasts forever anywhere
else. That is a secret of the game: no description, bar, message, sound or data on the item says so. `memetic/AmnesiaWorms` keeps a clock on the server for each stack in each place, so
worms always stack, and the clock starts over whenever a stack is moved to another slot, dropped, picked up, put in or taken out of a container, or has more worms put to it. Shuffling
them to keep them is meant to work. Logging out starts it over too. The crafting grid counts as carried; in a bundle,
as in a chest, they keep, and start afresh when taken out. Three worms, in a slot each, make **Amnesia Worm Essence**: a drink
that costs one heart and, half the time, clears one class F cognitohazard. If it cleared none, it clears a class E one a fifth of the time.

## Drug Machine and amnestics

```
glass        gold jewel          glass
copper coil  basic machine core  copper coil
iron ingot   iron bars           iron ingot
```

The Drug Machine (`machine/DrugMachineBlockEntity`) makes a bottle of something from up to three kinds of item, a fluid, a glass bottle and, for some, data from a tool that is never used up. It uses 50 RF
a tick for 10 seconds, so 10,000 RF, and holds 20,000. Its tank holds four buckets of a fluid some recipe needs, and a drug takes a bottle's worth, a third of a bucket. Fill it with a bucket in hand, by the
bucket slot (the empty bucket stays there; tubes may take it out), or by pipes from other mods; what is in the tank is lost when it is broken. Tubes and hoppers keep each kind of item to one of the three slots.
Recipes are JSON (`paratech:drug`, format in `recipe/DrugRecipe`). How the items are spread over the slots doesn't matter. Where two recipes fit, the one that uses the data in the machine goes first, and
waits for its full count: with a T1 Memetics tool in it, essence becomes Class E Amnestics, without one Class F.

| | From (with water and a bottle) | Clears | Takes |
|---|---|---|---|
| Class F Amnestics | 1 Amnesia Worm Essence | every class F cognitohazard | 1 experience level |
| Class E Amnestics | T1 Memetics, and 3 Class F Amnestics or 3 Amnesia Worm Essence | every class E and F one | 3 levels |

The first two work without the levels too: they take what there is, whole levels only (nothing from creative players). They give the bottle back.

Two more are for creative mode: no recipe, no cost, and never used up (`memetic/CreativeDrugItem`).
- **Creative Amnestics** clear every cognitohazard of any class.
- **Cognitohazard Blocker**: while it works, a player's set of cognitohazards stays just as it is. None can be gained (glyphs, the orange mote, a Type Blue Being) or lost (beds, essence, amnestics, Creative Amnestics too, and `/paratech hazard`).
  It lasts through saving, the End and death, after which they still have the same ones; only taking the blocker again ends it. Its icon, a barred eye, comes first in the row of theirs. All of that is one check, `Cognitohazards.change`, which every gain and loss goes
  through. Amnestics taken meanwhile still cost their levels.

## Thaumaturgy Experiment 2

Made on a Reconstitution Table, with T2 Thaumaturgy data: a Complex Machine Core in the middle, Blue Energy Motes in the eight cells round it, Encoded Blurite Ingots in the corners. All of it is in `thaumaturgy/`.

It holds 100,000 RF. Using it when full takes that and 30 experience levels (none in creative) and starts a countdown of 7 seconds (a sprinting player gets 39 blocks away in that time), which everyone within 96 blocks reads at the bottom of the screen and hears for about 80.
Breaking it ends the countdown: the block drops, what was paid is lost. While its chunk isn't running the countdown stands still, and it goes on afterwards.

Then (`Blasts`), within 40 blocks:
- 100 hearts of damage at once to everything any part of which is inside, past armor, enchantments and Resistance (a set of Scrantonum Armor halves it, which saves nobody with ordinary health). A totem still helps, and creative players aren't hurt. Items lying about, item frames and paintings are gone,
  and so is what chest carts and chest boats hold.
- 95% of the blocks go, each with the same odds, liquids too, with no drops. A block entity is removed before its block, so containers have nothing to spill. Nothing unbreakable goes (hardness below 0), nor anything made of Scrantonum: its block, and all drone
  shells and components (the block tag `paratech:thaumic_blast_immune`). They shelter nobody behind them.
- It takes chunk sections from the middle out, for 10 ms a tick, one or two seconds in all; the self test logs the longest tick. What is left to do is saved with the world, and which blocks go is a function of a seed and
  the place, so a restart in the middle changes nothing. It never loads a chunk: parts of the crater in chunks that aren't loaded are made when they next are.
- No neighbor hears of it, so nothing floods, falls or pops off: water stands like a wall and sand hangs until something next to it changes. That is what keeps the server alive under an ocean.
- One in 30 of all places that are empty afterwards, whether a block was there or air, gets a cloud of **residue**: up to 9,000 of them, open sky included, but none within 3 blocks of the middle. Half are glitched (4 hearts at every touch, twice a
  second, past armor; half that in a set of Scrantonum Armor), half thaumic (the effect of a random vanilla potion every 2 seconds, for 20 seconds; never another mod's). For any mob or player. Whoever goes straight to the middle without looking meets 5 of them on foot and 7 flying,
  half of them glitched (the self test walks 1,000 ways in and logs it): death for most, 5 hearts in a set.
- A cloud is a full, see-through block that floats and can be walked through; any part of it counts as touched. Nothing gets rid of it: no tool, explosion, piston, water, bucket, block put in its place or Breaking Machine, only creative players. It has no item.
- The clouds stay as long as the mote. After that each goes at random (one in 9 of its random ticks): half are gone in 7 minutes, 99 in 100 in 47, counting only time with a player within 128 blocks or so. `Motes` keeps where each mote is and when its hour ends,
  saved with the world, so that is right even if nobody was there. Clouds of craters from older versions, which nobody broke, fade too if no mote is left. They go without telling their neighbors, as they came.
- An **orange mote** (`OrangeMote`) hangs in the middle for an hour of game time, whether or not its chunk is loaded. Nothing can touch it. It gives T3 Thaumaturgy, and looking at it gives Blind Spot by the rules for class E glyphs.

## Micro-Factory

An underground room with an iron door, old but whole (`world/MicroFactoryLayout`, a pure function; only the contents vary with the seed). Along one wall is the stock: barrels, a Slot Container and a
Catalog Container. Along the other runs the line: a Crafting Machine that makes iron nuggets into ingots, one that makes ingots into iron cogs, and a Processing Experiment. Tubes overhead feed the first machine from a
barrel of nuggets and the second from the catalog; a tube takes what each machine makes to the next step. Behind the line, Electronum Wire joins all three and an Electronum Battery Bank, and ends at a
copper stand under a dead lamp, where a generator is missing. Put any generator there and the line starts.

As rare as a village (spacing 34, separation 8, as vanilla's). It is a `BuiltStructure` of its own kind, in every
overworld biome, with its floor between 8 blocks above the bottom of the world and y 40, and 12 or more blocks of ground over the roof. Where there is a cave at the spot, the
door opens onto its floor. Nothing in it holds power, the bank included, and nothing moves when it is found, though tubes need no power: the first machine is already full of nuggets (64 in each cell),
the second waits for ingots, and the catalog never holds iron ingots. The experiment is half done (50 iron and 5 carbon steel cogs in, no scrantonum), so it saves work but
skips no step. One catalog in ten has a single Scrantonum Ingot. No mobs spawn inside. The ends of tubes and wires are worked out in the layout, because worldgen doesn't tell them of their neighbors.
`command/MicroFactoryChecks` runs one at rest, then with a generator on the stand.

## How to get each kind of data (REI)

Looking up the Anomalous Data Tool in REI, or any source, opens the Anomalous Data tab: a page for each kind and tier with the things that hold it and a sentence on how to record it. `data/DataSources` finds the
items by asking `AnomalyData` about every block, and the monster tags; the sentences are `data.paratech.<name>.how`, 140 letters at most. New data gets its page by itself, and the self test fails while it has no sentence.

Two things whose use can't be guessed, Amnesia Worm Essence and the Glyph Experiment, have an information page (`ReiClientPlugin.info`).

## Advancements

A tab of its own (`data/paratech/advancement`, texts under `advancements.paratech.*`). None gives anything.

```
Paratech: break any drone shell or component (no popup or chat message, like the roots of vanilla's tabs)
  Reality Shielded: have a Scrantonum Ingot
    Yeah, Science!: have an Anomalous Data Tool
      Perpetuity: have a Perpetual Motion Generator 1
        Naturally Occurring Gears: a Processing Experiment is complete and has power
        A Cold Reception: use a Gateway Experiment
      Unfriendly Visit: start a Thaumaturgy Experiment
        Accidents Happen (challenge): start a Thaumaturgy Experiment 2
  Death Perception: see a glyph or an orange mote
    Forgetful: clear a cognitohazard with any amnestics or worm essence
    Brain Melt (challenge): have every cognitohazard there is at once
```

- Having an item is vanilla's `inventory_changed`. All else is the criterion `paratech:event` with the name of a `Feat`, which the code calls where it happens. Whoever uses a machine gets it, and nobody beside them.
- Nobody is at hand when a Processing Experiment powers up: everyone within 32 blocks gets it, and whoever opens a powered one later.
- Death Perception takes a look with your own eyes: a curse or a command doesn't count, but a glyph whose hazard you have already does, and one that a Cognitohazard Blocker keeps out.
- Brain Melt goes by the enum, so a new cognitohazard counts from then on; whoever has it keeps it. No hazard keeps another out. Forgetful takes a drink that cleared something; beds and commands don't count.
- Fake players (`Feat.by`) get nothing. To earn one again: `/advancement revoke @s from paratech:root`.

## Text in the game

An item says what it holds (charge, data, filter, link) or costs, and nothing when it holds nothing. A machine's screen says why it stands still, and nothing while it works. How things work belongs here or in REI.
The exceptions are Noah's own descriptions (the Guide and both Thaumaturgy Experiments, Processing Experiment 2, the Iron Sheet Frame) and the Gateway Experiment's warning. The self test lists the items that have a text; a new one is added there on purpose.

## Fastfoot

A big, dark, shaggy walker with long arms and large feet (`mob/Fastfoot`), seen by few. It strolls about on the surface until a player sees it (within 100 blocks, about anywhere on the screen, nothing in between) or
comes within 15 blocks, or something hurts it. From then on it runs at 20 blocks a second, and swims at the same speed, until it is gone: 112 blocks from every player, or at the edge of the chunks that are
running, whichever comes first. The Wither's health, no drops, no experience, no fall damage, no data. It is never saved with its chunk.
- It runs by setting its own velocity. There is no pathfinding: every 4 ticks it looks 8 blocks along a few headings and takes the clearest that leads away. Whether anyone sees it is
  checked every 5 ticks, by the angle first and with a ray only then. None of it loads chunks.
- In water two or more deep it takes the swimming pose: a box one block tall, its back awash and its eyes out, and the model laid flat in a front crawl. In one block of water it wades.
- `mob/FastfootSpawner`: once a minute each player in the Overworld has a chance of 1 in 300, about once in five hours, of one turning up 48 to 96 blocks away on dry ground, out of sight, if there is none
  already. `doMobSpawning` stops it. Vanilla's spawn weights can't make anything this rare.
- `/paratech fastfoot` puts one 40 blocks ahead, `behind` one 25 behind, `still` one without a mind to look at, and `wild` one where the spawner would. The numbers are in `Tuning.java`.

## Thaumaturgy Experiment and the Type Blue Being

```
bookshelf                              bookshelf
blurite ingot  obsidian       blurite ingot
obsidian       diamond jewel  obsidian
blurite ingot  obsidian       blurite ingot
bookshelf                              bookshelf        (T1 Thaumaturgy and T1 Monster data)
```

Use the experiment with 30 levels to activate it (free in creative); use it again to shut it down, which gives nothing back. A click counts only when the button was let go for a second, so that holding
it down can't spend the levels twice. Active, it shines like glowstone (`LIT`) and sends one Type Blue Being at once, 12 to 18 blocks away, and the next a minute after that one is gone, for as long as it is on.
- While it runs it calls every Type Blue Being within 32 blocks, twice a second: from eggs, from before it was last shut down, anyone's. They make for it like its own. Of several running experiments a being goes for the nearest, but one
  that was sent by an experiment, or is in a fight, stays with its own while that runs.
- It sends one only when none is after it: at the start, if none is around, and a minute after the last is gone (dead, despawned, unloaded). So switching it on and off adds no beings. One that was unloaded and replaced in the meantime
  vanishes when it is back, and none is sent while 8 are in range (two experiments side by side). In Peaceful it sends none.
- `mob/TypeBlueBeing`: dark blue, featureless, just under three blocks tall, 100 health. It makes for its experiment and ignores players until it is within 10 blocks of the experiment itself; then it takes on the
  nearest player who is too, and doesn't let go until they are dead, gone, in creative, or 30 blocks from the experiment. With nobody there it shuts the experiment down after 10 seconds within a block of it.
- Within 3 blocks (between the two hitboxes, walls or not) it takes a hit point every half second, past armor and effects, with blue mist around the victim. Within 10 blocks it curses its target at once and then every
  5 seconds: 90% a random harmful effect for 30 seconds, 10% a class F cognitohazard they don't have. Class F ones do nothing to mobs, so those always get an effect.
- It walks wherever a path goes all the way. If none does, or it gets nowhere for two seconds, it phases: no collisions or gravity, straight at its goal at walking pace, until it can stand and there is a
  way on foot. If its goal is gone meanwhile, it makes for the nearest place to stand. It is saved phasing, and never moves into a chunk that isn't loaded.
- Without a running experiment (or from an egg) it wanders, despawns like any monster, and strikes back at whoever hits it. It drops one Blue Energy Mote, always, and holds T2 Thaumaturgy data.
- Its sounds are vanilla's amethyst and allay, put together in `sounds.json`.
- `/paratech being` puts one without an experiment ahead of you, `being still` one to look at. `/paratech ff 60` skips the minute. Numbers in `Tuning.java`; checks in `command/TypeBlueSelftest`.

## Choices made where the design was open

- The Reconstitution Machine's recipe listed itself; it uses a Reconstitution Table there.
- Coils had no recipe: four ingots in the corners and a stick in the middle.
- The bank's capacity, machine buffers and craft times are ours.
- Balance cogs, two of the jewels and the two higher gearboxes have no use yet; they await later tiers.
- The Breaking Machine's tier, pace, drops, facing and redstone, and the Alloy Machine's speed and buffer, are ours.
- Whom the Damage Machine hits, that it waits for a free slot, and its button for the experience, too.
- Of the containment blocks: one a recipe, how hard they are, and that a thaumic blast spares the heavy one.
- Of the Iron Heart: how it is started, either way round, the 96 blocks, which blows count and the 64 ingots, the second between wails, that rain does nothing, the 10 seconds a frame, and whom it doesn't move.
- Of Processing Experiment 2: that the trapdoor can be on any side, that weathered and waxed copper counts, the three seconds, what it leaves alone, and how hard Mekhanite is.
- So are: that a finished Processing Experiment goes on using power; the ingots per sheet, how much the two machines hold, and what counts as cooling water.
- And: the Drug Machine's speed and tank, how much water a drug takes,
  the hazards' strengths, which mobs see glyphs and which don't mind the heat, the glyphs' range and rarity, the Sealed Chamber's size, rarity and bare coffins, the Glyph Experiment's reach and amounts, how many essences three worms make, and what the Micro-Factory holds.

- Of Thaumaturgy Experiment 2: the blast's radius, how much residue there is and what it does, the mote's look, the Blind Spot's size, that breaking it stops the countdown, and that liquids and sand stay put.
- And: that full buckets wait when the Placing Machine's empty-bucket slot is full, and that any pickaxe harvests the five metal blocks (as with the Block of Electronum before them).

## Commands (op)

`/paratech rig <alloy|table|data|power|spawner|crafting|machine|storage|tubes|drones|staircase|obelisk|wire|monsters|gateway|generators|upgrade|creative|alloy_machine|breaking|breaking_full|placing|placing_breaking|placing_buckets|processing|processing_recipes|compression|encoding|glyphs|worms|micro_factory|library|library_poems|fastfoot|fastfoot_swim|fastfoot_pool|glance|glyphs_e|drug|sealed_chamber|glyph_experiment|glyph_machine|glyphs_mobs|quantum_recipes|gearbox_frames|damage|processing_2|processing_2_built|containment|iron_heart|iron_heart_active|iron_heart_calling|iron_heart_rusting|item_bridge|item_bridge_shared|item_bridge_empty|item_bridge_drain|power_bridge|armor|tools|blocker|paintings|thaumaturgy|thaumaturgy_vault|thaumaturgy_2>`, `ff <seconds>`, `energy <rf>`, `data` (a full data tool), `mekhanite` (which block makes it next), `kit`,
`find <large_drone|small_drone|scrap|staircase|obelisk|glyph|micro_factory|quiet_library|fastfoot|class_e_glyph|sealed_chamber>`, `hazard <give|clear> <all|class_f|class_e|name> [who]`, `glyphs` (counts those near you), `worms <seconds>` (ages the worms on you and near you), `fastfoot [behind|still|wild]`, `being [still]`, `walker [ahead|behind|stop]` (a second player on the stairs), `blast [seconds]` (a Thaumaturgy Experiment 2 about to go off, 3 blocks ahead), `residue` (just the mote and both residues), `residue fade [minutes]` (ends the hour of the motes within 64 blocks and ages the clouds there, by 10 minutes if not said; 0 only ends the hour), `selftest`. Rigs live in `command/Rigs` and are shared with the tutorials and the self test.
Textures: `tools/gen_paratech_textures.py`. Sounds: `tools/gen_paratech_sounds.py`.
