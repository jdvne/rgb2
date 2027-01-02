# Cheloniculture – design & roadmap

*Turtle farming as a long progression: breed turtles through an expansive tree to unlock the useful ones.*

Status legend: ✅ in the code now · 🔜 next · 💭 later

## Core model

Every turtle (vanilla `TurtleEntity`, no custom entity) carries a **genome**, stored as a Fabric data attachment (persistent + synced to clients):

| Part | What it is |
|---|---|
| **Type** | One of the registered turtle types (`TurtleTypes`): green → red/yellow/blue → … → block turtles; Each type has its own texture (`tools/gen_turtle_textures.py` makes them), optional raw-resource drop, and **limits** on gene values. |
| **Gene values** | Levels 0–10: `health`, `damage`, `armor`, `fertility`, `growth`, `speed`, plus `yield`. Lows and highs per type. |
| **Gene slots** | Up to 5 of the 18 slot genes (`Trait`). Wild turtles have none. |
| **Bred flag** | Set on turtles that hatched from our egg pipeline. With the type it decides who is "ours": bred turtles and any non-green type. |
| **Tagged** | Separate attachment (which flipper). **Releasing**: an untagged, unnamed *adult* that is ours swims off (bubbles, despawn, no harm) once it is in water, so unwanted turtles are let go instead of killed. Plain wild/vanilla green turtles and all babies never leave; tagged, named, leashed or ridden turtles stay. Sneak + pliers cuts a tag off = release. |

## Breeding pipeline ✅

1. Vanilla `MateGoal.breed()` → we stash both parents' genomes on the mother (`PENDING_PARENTS`).
2. Mother lays an egg (`LayEggGoal`) → we record a **clutch** (position + parents) in a persistent world attachment and set clutch size from the mother's `fertility` value.
   - **Where:** turtles that are ours (bred, or any non-green type) lay near where they are: they skip vanilla's walk home and its "within 9 blocks of home" rule (`GoHomeGoalMixin`, `LayEggGoalMixin`). Plain wild green turtles stay vanilla.
   - **Surface:** sand, red sand or suspicious sand (the `#minecraft:sand` tag) with air above, as in vanilla. The turtle looks about 16 blocks out and only about one block up or down. With no such spot it keeps the egg until there is one; holding seagrass leads it to sand. Eggs only hatch on the same blocks.
3. Egg hatches → vanilla spawns baby turtles at the egg position with `homePos` = egg position. On entity load we match the clutch and **roll each hatchling independently** via `Genetics.breed(a, b)`.
4. Rolling: type (cross recipes + mutations, scaled by a `mutationMultiplier` that machines will set), values (parent mean + noise + rare big mutation, clamped to the type's limits), gene slots (below).

Tuning lives in `genetics/TurtleTypes.java` (types, `CROSSES`, `MUTATIONS`) and `genetics/Genetics.java` (rates). `/cheloniculture simulate a b n` prints the offspring distribution so you can balance without breeding for real.

## Genes ✅ (from the friend group's notes)

### Slot genes

| Gene | Effect | Gene | Effect |
|---|---|---|---|
| Fast | +100% movement speed | Slow | −50% speed |
| Healthy | +100% max health | Sickly | −50% max health |
| Armored | +4 armor | Regenerative | permanent Regeneration I |
| Productive | double grow-up drops (scute and resource) | Unproductive | no grow-up drops, not even the scute |
| Fertile | −50% breeding cooldown | Infertile | cannot breed |
| Boosted | −50% hatching and growth time | Sluggish | +100% hatching and growth time |
| Hostile | attacks everything but turtles | Neutral | only fights back |
| Passive | cannot attack | Lethal | +100% attack damage |
| Safe | hits for half a heart | Thorny | pricks (1 heart) whoever strikes it |

**Inheritance** (`Genetics.inheritSlots`). Each parent has five slots, empty ones included. The hatchling draws five at random
from that pool of ten; a gene it already holds is skipped, so there are no duplicates, and empty may fill all five. Then, 5% of the
time, one slot mutates into any gene the hatchling lacks, or into empty. The notes say the pool is "all 10" from both parents; we
read that as the two parents' five slots each.

**How overlaps resolve** (our calls, the notes do not say):
- Opposites can sit together and multiply out (Fast + Slow = normal speed). Unproductive beats Productive; Safe beats Lethal.
- One of Hostile, Neutral or Passive overrides the type's temper. With two or three of them on a turtle none counts and it behaves
  as its type does (`Genome.temper`, issue #13). They can share a turtle freely; there is no ranking.
- Hostile means players (not creative, not on Peaceful), mobs, even its owner, but never other turtles. A sitting tamed turtle stays put.
- The type still decides *how* a turtle attacks (bite, arrows, explosion). Basic turtles bite for 1 heart. A Safe creeper or missile
  turtle never explodes; it bites. Explosions ignore Lethal and the damage value.
- Egg blocks and incubator clutches have no genome yet, so they hatch at the parents' average pace. Plain eggs put in by hand take the base time.

### Gene values

Level 5 is ×1.0 and each level is ±8% (`0.6 + 0.08 × level`). Wild turtles average 4, except damage (exactly 5) and armor (exactly 0).

| Value | Drives | At the default |
|---|---|---|
| Health | max health × the multiplier | vanilla 30 at level 5 |
| Damage | attack damage × the multiplier; the type sets the base | 2 hit points |
| Armor | +0.4 armor per level, on top of the type's own | 0 |
| Fertility | breeding cooldown ÷ the multiplier (also clutch size, and the tank's pair timer) | 5 min at level 5 |
| Growth | hatching and growth time ÷ the multiplier | 20 min to grow at level 5 |
| Speed | movement speed × the multiplier | vanilla at level 5 |
| Yield | resource count on grow-up (**not in the notes**, kept from before) | |

Slot genes apply after the limits, so a Fast obsidian turtle is faster than its speed cap alone allows.

**Per-type limits** (`genetics/Limits.java`; anything not listed is 0–10):

| Type | Limits | Type | Limits |
|---|---|---|---|
| Soft | health ≤6, armor ≤1 | Brittle | health ≤3, armor ≤2 |
| Hard | health ≥4, armor ≥3, speed ≤7 | Stone | armor ≥2, speed ≤6 |
| Iron | armor ≥3, speed ≤6 | Diamond | health ≥4, armor ≥4 |
| Obsidian | health ≥5, armor ≥5, speed ≤3 | Ancient Debris | armor ≥5, speed ≤4 |
| Small | health ≤5, damage ≤4, speed ≥4 | Large | health ≥5, speed ≤7 |
| Ancient | health ≥6, speed ≤5 | World | health ≥7, speed ≤4 |
| Barbarian | damage ≥4 | Warrior | damage ≥4, health ≥3 |
| Knight | armor ≥3, speed ≤7 | Mount, Pegasus | speed ≥4 |
| Missile | speed ≥6, health ≤5 | | |

### Old saves

The 8 earlier traits load as: Brisk → Fast, Sturdy → Healthy, Prolific → Fertile, Quick Grower → Boosted, Bountiful → Productive,
old Sluggish (a speed penalty) → Slow, Frail → Sickly. Barren does **not** become Infertile; it stays a −3 fertility value. The
`vitality` value is now `health`; damage and armor start at their defaults.

## Current type tree ✅ (v2 from the friend group)

88 types and 93 crosses, listed with their parents, drops, sizes and open questions in
[cheloniculture/breeding-tree-v2.md](cheloniculture/breeding-tree-v2.md) (diagram next to it). Vanilla → three colors →
blends and the soft / brittle / hard families → block, ore, Nether, End, fighter and mob lines → World Turtle.

Each type carries the diagram's **markers** (`Marker`): **P** drops a resource on grow-up, **S** has its own body size (the
`scale` attribute, so hitbox included). **B** marks a type with its own behavior (below). **N** (Nether) and **E** (End) set the type's home dimension (see Dimensions). There are no single-parent mutations. Types removed in earlier trees load as vanilla.

## Type behaviors ✅
Code: `behavior/` (roles, goals, taming, miner). Damage is in hearts, before the damage value and slot genes (which can also override temper).
- **Hostile** (attack survival players within 12 blocks, not on Peaceful): Hostile, Monster, Undead, Guardian, Wither (adds
  wither), Blazing (sets alight), Crying, Arthropod (in the dark), and Creeper (hisses, swells, explodes). Unprovoked, turtles never target
  turtles; the one deliberate exception is the Goading Rod.
  They are neutral to everything they don't hunt (issue #20): whatever hits one, by bite or projectile, another turtle included,
  is its target for the next 30 s (`Combat.anger`, `TurtleBrain.provoker`), ahead of its usual prey and on Peaceful too. Only the one
  that was hit fights back. A duel leaves no grudge. The same goes for any turtle with the Hostile gene; a Passive one never fights.
  Guardian turtles fire a vanilla-looking guardian beam (`client/GuardianBeam`, target synced via `ModAttachments.BEAM`) that
  charges for 3 s before it hits. Undead turtles turn villagers they kill into zombie villagers like zombies do (`Combat.infect`:
  always on Hard, half the time on Normal, never on Easy).
- **Fighters** (Barbarian 1, Warrior 2, Knight 3, Ranger arrows 2; winged versions fly): feed kelp to tame (1 in 12 per kelp, `Loyalty.KELP_TO_TAME`; hearts when it is yours),
  empty hand to sit or follow. Like dogs they attack what you attack and what attacks you; they hit another turtle only
  when you do (never a tagged one). Warriors and Knights have armor.
- **Missile**: tamed the same way; flies at its owner's target and explodes, dying.
- **Ender**: harmless until hit; then it fights back. It teleports whenever it takes damage, and out of the way of
  every projectile, like an enderman.
- **World**: 10× the health its genes would give (`Roles.health`).
- **Storage, Barrel, Large Storage, Warehouse** (`behavior/Storage`; sizes in `Storage.slots`): a built-in chest of 54, 108 and 324 slots,
  or for the Barrel 64 stacks of one item; sneak + empty hand opens it, for anyone. Past 54 slots the screen has pages (`screen/StorageScreenHandler`,
  `client/StorageScreen`). The items spill on death or into a carrier, and such a turtle holding items is never released. Nothing but a player's screen reaches in: hoppers and tubes don't see turtles.
- **Barrel** (`behavior/Barrel`, `screen/BarrelScreenHandler`, `client/BarrelScreen`): one item and a count, 64 stacks of whatever that
  item stacks to, with the clicks of Paratech's Barrel Container. It takes a new item once empty. Up to 0.20.0 it was a 54-slot chest,
  so an old one may hold a mix: it keeps everything until a player opens it, then keeps what it has most of and drops the rest
  beside it with a message (`Barrel.sort`).
- **Wool / Stained Terracotta / Stained Glass**: multicolor producers like the Rainbow: one look each, and each grow-up drops one of the 16 colors at
  random (colored light narrows it, `climate/Production`).
- **Storage** is a chest: its shell is hidden (`TurtleEntityModelMixin`) and a turtle-sized vanilla chest takes its place, lid opening while anyone has it open (`client/StorageLid`). Barrel is the vanilla barrel block and Large Storage a double chest, done the same way (`TurtleGearFeature.container`); Warehouse carries a building on its shell.
- **Arthropod** (Noah's "Spider Turtle", issue #14) drops string or spider eyes, is neutral in light and hostile in the dark, and climbs like a spider: any wall it is pushed
  against is a ladder (`TurtleEntityMixin.isClimbing`), and when there is no path to its target it goes straight at it and up
  whatever is in between (`Attack.crawl`), so its pen needs a roof. Light is a spider's rule: at brightness 0.5 or more at its eyes
  (`TurtleBrain.calmedByLight`) it starts no fight, and gives up one it started in the dark at 1 in 100 per check. It still fights back when hit, and a
  temper gene overrides all this (Hostile: attacks in daylight too). Its flippers are
  hidden and eight jointed legs drawn instead (`client/SpiderLegs`, skinned with the flippers' part of its texture; the ear tag
  hangs on a front leg).
- **World**: 30 times a turtle. The scale attribute stops at 16, so `TurtleEntityMixin.clampScale` adds the rest.
- **Mount / Pegasus**: tame by riding until it stops throwing you (as with horses), then saddle, ride, horse-style saddle screen. Pegasus flies (look up to climb) and takes off on its own.
- **Mining**: give it a pickaxe and a chest (kelp is optional and makes it faster). Its screen has an **On/Off** switch. On (the default), it never walks or turns on
  its own; its screen moves and turns it a block at a time. Off, it is an ordinary turtle: AI and gravity back, it wanders, follows
  seagrass and **breeds** (feeding a switched-on miner only tells you to switch it off); its job waits. Switched on again it settles
  into the block it is in and carries on; a quarry or tunnel it was walked away from is found again (it travels back to the start,
  unloads and resumes). Tabs down the left of the screen pick its task (switchable only while it is stopped; `MinerTask`, saved in
  `MinerState`, old saves default to Quarry, switched on and unfueled):
  - **Quarry**: digs a box starting at its own block (up to 16x16; depth unlimited by default), unloading into any container touching the start block.
  - **Tunnel**: width x height x length (default 1x2x32; up to 9x9x128), centered on it, floor at its level, forward. Unloads like the quarry.
  - **Block breaker**: stays put and breaks whatever block appears in front of it (looks every 2 ticks when idle, so cobblestone generators and
    pistons work), at the same pickaxe speed and wear. Drops go into a container directly behind it, else its cargo, else the ground; cargo
    collected without a container moves into one placed behind it later.
  - **Move**: type X Y Z, **Abs** (world coordinates) or **Rel** (offsets from where it stands: X east, Y up, Z south), press Go. It plans a
    route (A* within loaded chunks, digging costs extra so it prefers open space) and digs through what is in the way. Up to 256 blocks per axis.
  - **Fuel** (optional): without kelp it digs 1.5 times slower (`Miner.FUELED_RATE`/`UNFUELED_RATE`). Kelp from the fuel slot burns
    like furnace fuel while it digs, per tick of digging (kelp 200 ticks, dried kelp 400, dried kelp block 4000, as in a furnace; a
    diamond pickaxe digs stone in ~12 ticks, so a dried kelp is ~33 stone) and makes it dig at full speed. Only while kelp burns does a
    worn Mending pickaxe get repaired (2 durability per block, burning fuel twice as fast). Moving through open space is free.
  - **Resupply**: when the pickaxe breaks, a quarry/tunnel goes home and takes a pickaxe from the containers touching its start
    (waiting there until one appears), topping up an empty fuel slot with kelp at the same time; a breaker takes both from the
    container behind it. Running out of kelp is no reason to go home.
  All of them leave containers, machines, unbreakable blocks and anything the pickaxe cannot harvest in place (the quarry goes around them). It is fireproof. It only works while its chunk is loaded.
  Test helpers: `/cheloniculture miner [worn|mending|nofuel]` (a fueled miner facing a stone wall, chest with a spare pickaxe behind it),
  `miner pair` (two switched-off miners and seagrass), `miner ff <ticks>` (runs the nearest miner's job now).
- **Farmer** (Small × Nature 5%; straw hat; overalls on its hind end: denim over the back half of the shell and the hind legs, straps over the front shoulders): the miner's cousin (`behavior/Farmer`, sharing
  `MinerState`, the screen, On/Off, chest and fuel slots). It never digs. It stands *in* the crop's block and harvests it if and only
  if it is fully grown (`behavior/Harvest`): crops (any `CropBlock`, so Eat Everything's mustard and cabbage too; torchflower crops are
  left alone) and nether wart are broken, one seed is kept out of the drops (else its cargo) and planted straight back; blocks in the
  `cheloniculture:farmer_picks` tag (sweet berry bushes, glow berry vines, Eat Everything's peppercorn vines as an optional entry) are
  picked the way a player does with an empty hand, so the plant stays. Ripe = a `ripe`/`berries` property, else `age` at its top.
  Berry thorns don't hurt it. A hoe in its tool slot is optional and only tills (harvests never use or wear it). It needs no fuel:
  kelp burns 4 points a step and halves its step time (8 ticks to 4). Empty ground it stands on gets sown (`Harvest.sow`): air or
  short grass over farmland gets a seed picked at random from the kinds it carries (any item that plants a crop it replants); bare
  dirt, grass or path is tilled to farmland first if it holds a hoe (a point of wear). A field farmer takes a stack each of up to 3
  kinds of seed from the chest behind its start when it carries none; a stationary one sows from its cargo, then that chest.
  A right-click on the block a farmer stands in goes to the farmer (`UseBlockCallback` in `TurtleHooks`; sneak to use the block),
  since the crop's outline catches the crosshair first. Tasks (`FarmerTask`):
  - **Stationary**: stays in its crop; whenever it is ripe, harvests into the container right behind it (else its cargo).
  - **Field**: W x L x H (default 9x9x1, up to 32x32x8; H stacks layers upward, for vine walls), ahead and to its right from its own
    block, snaking like the quarry. It walks anything without a collision box (crops, vines, water; not lava), climbs one layer to get
    over anything else, and skips solid cells. After a pass (or when full) it unloads into the container behind its start, then waits
    **Wait** minutes (default 5, 0-60; changeable while it runs) and goes again. Stop sends it home to unload first.
  Test helpers: `/cheloniculture farmer [nofuel]` (a 9x9 field, half ripe, farmer and chest), `farmer stationary`, `farmer vines`
  (peppercorn vine wall and berry bushes), `farmer sow` (bare farmland/dirt/grass, seeds in the chest, a hoe), `farmer pass`
  (the field after one pass, waiting a minute), `farmer ripen` (ripens everything within 16), `farmer ff <ticks>`.
- Explosions follow `mobGriefing`. Tamed, saddled and equipped turtles never swim off. A turtle carrier forgets loyalty.

## Turtle chests ✅
Right-click your own tamed adult mount or pegasus turtle with a chest: 27 slots on its back. Sneak + empty hand opens
it (owner only); sneak + shears takes it off. Code: `behavior/Pack`.
- On a mount or pegasus the sneak-click now opens the chest; the saddle screen is still on the inventory key while riding.
- The chest and everything in it **drop on the ground** when the turtle dies, is scooped into a carrier or is sheared. Carriers,
  tubes and machines never hold turtle cargo, which is why nothing can be lost or copied inside them.
- A chested turtle never swims off. No other type takes a chest. Mining turtles keep their own chest.
- Not a turtle type: the group's tree has no pack turtle.

## Fighting (selective breeding) ✅
The **Goading Rod** (two sticks and red dye): right-click one turtle, then a second within 12 blocks, and they fight to the death
with their type's damage and armor and their `vitality` health, so culling keeps the sturdier line. Code: `behavior/Duel`.
- Refused: tagged or named turtles, babies, someone else's, saddled, chested, equipped, leashed, ridden or sitting turtles,
  and turtles with a miner's or farmer's gear.
- Every type can fight. Creeper and Missile turtles explode on their opponent (the blast spares every other turtle). A
  Passive turtle can be the target but never hits back; two Passive turtles are refused.
- Distances run from shell to shell, so giants can be goaded too.
- Ends when one dies, on sneak + rod, when either is tagged, when they get 24 blocks apart, after 90 s (longer for
  turtles with over 90 max health), or on reload.
- Fighting turtles cannot hurt other turtles, so stray arrows are harmless. The loser drops no loot or XP (only raw turtle, with Eat Everything).
- An owner's attack no longer sends their fighters after a **tagged** turtle.

## Structures ✅
Built by code, not templates (`world/RuinStructure`, `world/RuinPiece`); where and how often is data in `data/cheloniculture/worldgen`.
- **Turtle Nest** (beaches, above the waterline): a small sand mound with 1-2 suspicious sand blocks. Brushing one gives 1-2
  **nest eggs**: turtle eggs carrying two wild parents. Placed on sand they record their clutch like a laid egg; put in an
  incubator they hatch as a real clutch. The parents are a mystery: the tooltip, the scanner (on egg blocks) and the
  incubator show "Parents: ???" (bred clutches still name theirs).
- **Gravel Nest** (stony shores): a gravel heap ringed with loose stones; suspicious gravel in the middle holds 1-2 clutches
  from the gravel pool (the stone line), and 1-2 in the rim hold flint, nuggets, coal, scutes, now and then an egg.
- **Nest egg parents** (`world/NestEggs`): each pool weighs every reachable overworld type by `decay^generation` plus a
  bonus for its favorites, capped by generation (beach nests and tide gate ruins: gen <= 4; labs: no greens, gen <= 5;
  gravel nests: gen <= 4 except the stone line up to ore, gen 7). Nether and End types come only from the two pools of their own nests (next). Half the
  time the father is picked to make a real cross with the mother. Parents get `Genetics.wildNest` genomes: 0-3 random slot
  genes and values scattered wider than a wild turtle's. The selftest logs each pool's odds (`CHELO nest pool`).
- **Soul Turtle Nest** (`soul_nest`; the Nether, soul sand valleys): the sand nest in soul sand, soul sand layers and 1-2 **suspicious soul sand**, on
  a level cavern floor with 5 blocks of air over it, above the lava sea. The spot is chosen from noise, before caves are carved and basalt pillars
  grow, so about one in four finds something in its way and isn't built. Spacing 8 / separation 3.
- **End Turtle Nest** (`end_nest`; the End's highlands, midlands and barrens, never the main island): the same upside down, hanging under an
  island from its lowest rock, with at least 6 blocks of island over it. The 1-2 **suspicious crushed end stone** sit in the rock behind the mound:
  break the mound from below and brush upward, or dig down from above. What is brushed out hangs in the air where it came out (`mixin/BrushableBlockEntityMixin`)
  instead of dropping into the void. Spacing 6 / separation 2.
- **Their eggs**: both parents are types of that dimension, so every hatchling is. Odds are the pools' usual `decay^generation`, counted from the
  dimension's shallowest type, plus a bonus. `soul`: fire 41%, soul sand 23%, netherrack and Nether wood 10% each, lava 9%, nether 3%, wither and blazing 2% each; not
  quartz, crying, ancient debris or resourceful. `end`: ender and end stone 38% each, chorus 23%; not ancient (one cross from Chaos). They hatch like any clutch of those types: on
  sand, or in an incubator in that dimension or with a sample of it. On sand in the Nether or the End, where there is no night, an egg takes about 28 hours, as in vanilla.
- **Blocks of those nests**: none falls. `block/StillBrushableBlock` is vanilla's suspicious block without the fall (broken, it drops nothing);
  `block/HangingLayerBlock` is the sand layer with `hanging`, set by putting it against a ceiling. End stone -> 1 crushed end stone; layers as for
  sand (3 -> 6, 2 -> 1). Textures: `tools/gen_nest_textures.py`.
- **Ruined Cheloniculture Lab** (oceans, sea floor): crumbled copper walls around a broken tank, a broken nursery and an
  incubator (sometimes) joined by snapped tubes, a chest and 1-4 suspicious sand/gravel finds (pearls, tools, climate kits,
  catalyst/stabilizer potions, lab-pool nest eggs). The machines never form on their own. Spacing 28 / separation 6 chunks:
  rarer than shipwrecks (24/4, the second-rarest vanilla ocean structure), more common than monuments (32/5).
- **Tide Gate Ruins** (oceans): a wrecked **tide gate portal** between two stone pillars under a fallen arch. Each of the
  ring's 8 frames (standing on the floor, dark prismarine in most corners) survives 70% of the time (at least one is always gone) and about a third of those still hold a pearl, so
  it never opens by itself; restore it (missing frames, pearls, water) and it works. The chest and the suspicious gravel
  hold spare frames and pearls; a broken large tube leads up from behind. **Buried Tide Gate** (beaches): the same, silted
  up so only the pillar tops show; the ring and the opening are full of sand. The machine Tide Gate is not placed in ruins.
- **Sand Layer**: sand in 1-8 layers like snow (stack by right-clicking; never melts). 3 sand -> 6 layers, 2 layers -> 1 sand.
  Nest mounds slope off in them.
- Test with `/cheloniculture visit <turtle_nest|gravel_nest|ruined_lab|tide_gate_ruins|buried_tide_gate|soul_nest|end_nest>` (teleports to the
  nearest one, in its own dimension, with a platform under an End nest), `nesthere <turtle_nest|gravel_nest|soul_nest|end_nest>` (builds one beside you, and a brush),
  `/cheloniculture nesteggs [a b | pool <nest|lab|gravel|soul|end>]`, `wildclutch <pool>` (a secret clutch into the
  incubator next to you), `eggkit` (wild and bred egg items to compare), `/cheloniculture hatch` (egg blocks within 8 hatch now).

## Items ✅

- **Genome Scanner** – right-click a turtle: genetics screen (type, values vs caps, slots, tag status, and what it produces when grown up; E closes it).
  Used on anything else, or in the air, it opens its **catalog** (`client/CatalogScreen`): every type by generation (`TurtleTypes.byGeneration`), a "?" that says nothing and can't be clicked for each not scanned yet, and two percentages.
  *Turtle Types* is the share of types scanned; *Complete Genome* the share of all slot genes on all types (gene values don't count; both round down). A type's page
  (`client/CatalogPage`, also behind the sheet's Catalog button) has its slot genes as a grid and a number line for each gene value: whole levels 0 to 10, a value counting as the
  nearest, with only a thin line where the type's limits keep it from ever going. What a player has scanned is `genetics/Catalog`, an attachment the server writes when a turtle
  (any: wild, baby, someone else's) is scanned; `Catalog.PACKET_CODEC` keeps it small, since Fabric won't sync more than 32 KB. `/cheloniculture catalog fill [type]|some|almost|clear` sets it.
  It looks like its recipe: an iron handset with a screen at the top (a helix turns on it), copper in the middle with a tiny turtle, and a redstone button (`tools/handhelds.py`, saved by `tools/gen_tool_textures.py`).
- **Tagging Pliers** – reusable. Right-click a turtle to clip a **name tag from your inventory** onto the flipper on the side you're standing (it uses up the name tag; a renamed one also names the turtle). An ear tag in the vanilla name tag's colors (parchment tan, brown outline, silver loop; `tools/gen_tag_textures.py`) is drawn on that flipper. Sneak + right-click cuts the tag off (and clears the name). A turtle named some other way with a vanilla name tag also counts as tagged.
- **Net** (id `egg_net`) – 64 uses, 5 string around a stick. Right-click a turtle egg block: all its eggs come back as items, unbroken, carrying the clutch's parents (like nest eggs), so they hatch the same babies on sand or in an incubator. Plain wild eggs come back plain. That is all it does (`item/EggNetItem`; texture from `tools/gen_tool_textures.py`).
- **Gene Editor** – creative tab only, no recipe. Right-click a turtle: the genome sheet, but drag a bar to set a gene value, click a slot to clear it, and click a gene on the right to add it. Edits go to the server (`item/GeneEdit`), which applies them only for creative players with op (cheats on); type and bred/wild stay as they were, and the type's limits still apply.
- **Leads** – every turtle takes a lead, all types (vanilla turtles don't). A switched-on miner refuses a lead; switch it off to lead it somewhere.
- **Names** – an unnamed turtle is called by its type ("Creeper Turtle"), so death messages say which turtle it was. The baseline type (id `green`) is plain "Turtle", spawned by the vanilla Turtle Spawn Egg.
- **Raw Obsidian** – raw drop (texture recolored from vanilla raw iron by `tools/gen_item_textures.py`); smelting or blasting turns it into obsidian. Raw Ruby and Ruby moved to the Rubies mod (`docs/rubies.md`); with both mods on, `syn_cheloniculture_rubies` keeps raw ruby in the gravel nest and ruined lab brushing loot.
- **Incubator** – a machine with its own GUI. Turtles that lay within 4 blocks of it have the whole clutch absorbed (genetics kept) instead of leaving an egg block; it holds up to 3 clutches (you can see 0-3 egg clusters inside the glass dome) and hatches each after 2:00 at average growth (the parents' growth genes change it; half that while fuel burns). The GUI shows every clutch (egg count, parent types, progress bar, time left), two slots with ghost icons, a fuel gauge, and short status lines. Slots: **name tag** (every hatchling gets auto-tagged, and named if the tag was renamed; the tag is never used up), **fuel** (coal / charcoal / blaze rod). Hoppers, like a furnace: name tags (and a climate incubator's sample and dye, one each) in from the top, fuel from the sides; nothing is ever pulled out. Breaking it gives each clutch back as turtle eggs that keep their parents (and tank potion); plain eggs come back plain. A clutch bred with a tank potion shows its egg count in the potion's color, with a tooltip. Turtle egg items can be put in by hand (up to 4 per clutch); they hatch as plain wild green turtles. Nether and End clutches follow the dimension rule (see Dimensions).
- **Gene Catalyst** (gene values scatter 2.5x further from the parents) and **Genetic Stabilizer** (values stay close to the parents' mean, and a parent's filled gene slot is drawn 4x as readily as an empty one) – they act on **gene inheritance only, never on mutation odds** (new types, slot mutations and big value jumps are unaffected). They go in the **Turtle Tank's modifier slot** (they were the incubator's until issue #44): the next pair to breed uses one up, for that clutch. Genes are rolled when eggs hatch, not when they are laid, so the clutch carries the choice (`Genetics.Inheritance` on `IncubatorClutch`, `Clutch` and egg items) through tubes, incubators, broken machines, the Net and egg blocks. Turtles bred by hand outside a tank can't use them. A potion left in an incubator from before goes back to the next player who right-clicks it (its slot number, 1, stays reserved). Potions brewed in a brewing stand: Awkward Potion + Fermented Spider Eye, and Awkward Potion + Amethyst Shard.
- **Recipes** – tagging pliers (iron, copper, red dye), genome scanner (iron, glass pane, copper, redstone), incubator (glass, scutes, hay bale, iron, furnace), plus smelting/blasting for raw obsidian. All unlock on first join.
- **Creative tab** – everything above lives in its own *Cheloniculture* tab.

## Automation ✅

Turtles inside machines, tubes and carriers are **data** (`automation/StoredTurtle`: genome, tag, name, age), never entities.

Chain: **tank → incubator → nursery → tank, else tide gate**.

- **Turtle Carrier** – holds one turtle, unstackable, stats in the tooltip. Use on a turtle / block / machine.
- **Tubes** – small ones carry eggs and babies, large ones adults, one block per 20 ticks. They connect to machines and to any block of a tank. Cargo always takes the **shortest** way to a machine that will take it; for turtles an **open tube end** also counts, and the turtle comes out of it (eggs never do). At equal distance: machine over open end, tank over gate. A broken tube lets its turtle out. A turtle with nowhere to go yet waits only in a line that reaches a machine meant for it, so a hatchling never backs into the egg line.
- **Turtle Tank** – 4 tall multiblock: **Tank Frames** on all twelve edges, **Tank Glass** for floor, walls and roof, a **bed** layer, a layer of air. The bed sets the tank's dimension: half sand / half water (Overworld), half soul sand / half lava (Nether) or all end stone (End); fluids must be source blocks and two dimensions' blocks don't form. Nether and End turtles only go into a tank of their own dimension (tubes skip it, a carrier is refused with a message); Overworld turtles go into any. The GUI shows the dimension right of the title. Inside 2–16 blocks wide and deep, rectangles allowed. Holds one adult per whole 2×2 square (3×3 holds 1; 16×16 holds 64). A **Tank Controller** (a pane of tank glass with an access panel in it) replaces one wall pane; tubes connect to any part of the finished tank. Once complete, the blocks switch to a connected look and using any of them opens the tank GUI. Pairs are matched by hand in the GUI (click two turtles); only matched pairs breed, each on its own timer (5 min at average fertility; Infertile pairs never), eating 2 seagrass. A second slot takes one modifier potion (Gene Catalyst or Genetic Stabilizer), used up by the next pair to breed. Right-click any part of the tank with seagrass or a potion to load it.
- **Incubator** – also takes clutches from small tubes; with a small tube that leads to a nursery, a gate or an open end, hatchlings leave as data; if the only tube brings eggs in, they come out on top. Turtle egg items can be put in by hand (up to 4 per clutch); they hatch as plain wild green turtles. Nether and End clutches follow the dimension rule (see Dimensions).
- **Nursery** – a 2×2×2 multiblock: 4 filled **Nursery Floors** below, 3 **Nursery Frames** and a **Nursery Controller** (a frame with an access panel) on top. What its floors are filled with sets its **realm** (`automation/NurseryRealm`), never the ground: 2 sand + 2 water is an Overworld nursery, 2 soul sand + 2 lava a Nether one (lava pool, glows), 4 end stone an End one (no pool); empty floors, or fillings from two realms, don't form (see Nursery floors). The screen shows the realm right of the title. Turtles from that dimension grow normally; Overworld turtles elsewhere grow at a quarter speed, and Nether and End turtles don't grow at all outside their own (and get no seagrass). Raises 8 babies at 2× vanilla speed; while stocked, one seagrass every 5 s goes to the youngest and adds a tenth of its growth. Scutes and resources go into its inventory (hoppers through any of its blocks: seagrass in from the top and sides, a climate nursery's sample and dye from the top, the drops out of the bottom); grown turtles leave at once: into a large tube if one is attached, otherwise out on top as live turtles. Breaking any block empties it.
- **Nursery floors** (`automation/FloorFilling`) – one floor to craft (copper, hay bale, copper: 2 floors), an empty tray. Right-click it in the world with sand, a water bucket, soul sand, a lava bucket or end stone to fill it.
  - Survival uses the item up and a bucket comes back empty; creative uses nothing. Spawn protection and adventure mode's `can_place_on` count, as for any bucket.
  - **Swap**: click with another filling and the old one comes back (a fluid only if a bucket went in; else it is gone). **Empty**: an empty bucket for water and lava, a shovel (one use) for the rest.
  - **Formed nursery**: its own dimension's fillings, buckets and shovels still open the screen. Another dimension's filling changes the floor, which takes the nursery apart until all four match; with turtles or items inside it refuses.
  - **Breaking** drops the plain floor and its sand, soul sand or end stone; water and lava are gone, with no block of them left. The loot tables have no explosion condition, so nothing is lost.
  - A loose nursery block says what is missing (`NurseryBlock.Problem`) when clicked with an empty hand; blocks and buckets are used as usual on it, so you can build without sneaking.
  - The filled floors are the five blocks from before (`nursery_dry_floor`, `wet`, `soul`, `lava`, `end`), so old worlds need no conversion. Their items (`OldFloorItem`) can't be made any more; in a player's inventory they turn into plain floors plus the solid filling.
  - Test: `/cheloniculture floors row|empty|full|old`.
- **Why only the nursery**: the other machines have no variants to craft. A tank's bed is already real sand, water and so on, placed in the world; tide gate frames take their pearl by clicking; incubator and nursery become climate machines by clicking with a kit, and a sample decides the substrate. Frames, glass and controllers are different parts, not versions of one. Sand and gravel layers are building blocks, not machine parts.
- **Tubes** can be waterlogged (water around them, as any waterloggable block) and, separately, **water-filled** (a water bucket
  fills the inside, an empty bucket drains it; sneak to waterlog instead). Turtles cross filled tubes twice as fast.
  `/cheloniculture tuberace` shows it. Ruins under the sea have both. Nursery parts are waterloggable too.
- **Tide Gate** – touching water, releases one adult every 10 s (queue of 8). Refuses tagged/named turtles. Furnace-like GUI: carrier slot in, Pearl slot out, XP stored until you take Pearls or press Collect XP. Hoppers feed full carriers in from the top and sides and pull Pearls and empty carriers out of the bottom. The **Tank** controller takes seagrass and modifier potions from hoppers on any face (or on any frame or glass of the finished tank), each into its own slot, and gives nothing back. Costs 4 Pearls to craft.

- **Tide gate portal** (player-built, `automation/TidePortal`) – a standing 4×4 ring of **Tide Gate Frames** (4 per craft from a turtle scute, prismarine bricks and shards) around a 2×2 opening. The corners are not part of the ring (anything goes; gates built by the mod's commands, tutorial and ruins use dark prismarine there, which breaks like any block). Each frame has a socket cut into the faces toward the placer; right-click it with a Pearl to set a bead in it (like eyes in an end portal frame). Once all eight hold a pearl **and** the opening is full of water, the water turns into **Tide Gate Portal** blocks: a blue nether-portal-style swirl of still water that never flows and never feeds water outside it (its no-entity collision shape is a full cube). **Emptying a water bucket onto any frame of a ring fills the whole opening** (frames are never waterlogged by buckets or dispensers, only when placed in water; a bucket on a lone frame puts the water in front of the clicked face). Turtles and players can step in; players only get nausea. Releasable turtles within 16 blocks (found through a POI) walk or swim in and are released for the normal reward, the Pearl and XP dropping out on the side they came from; such turtles also stop swimming off for nothing while a gate is in reach. Breaking a frame drains the opening; that frame's pearl is lost. The bottom row stands **on** the ground: turtles step up a full block (vanilla turtle step height is 1), and `/cheloniculture tidegate` and the tutorial put prismarine brick slabs in front and behind as a gentler step. The machine Tide Gate above is unchanged for now; what to do with it is open.

**Rewards** (`automation/Release`, same for gate and hand release): a bred adult of generation 2+ gives 1 **Pearl** and 2×generation XP; other bred turtles give 1 XP; unbred nothing. Hand release is sneak + pliers on an untagged adult, anywhere; the pearl goes to the inventory. Turtles that swim off on their own give nothing. Killing a bred or non-green turtle drops nothing (no XP either), except raw turtle with Eat Everything (`TurtleHooks.DEATH_DROPS`). What pearls buy beyond the gate is not designed yet.

## Recipe browser (REI) ✅

The pack ships **Roughly Enough Items**; `synergies/syn_cheloniculture_rei` adds the turtle pages. (EMI was the first choice but has no 1.21.4 build, and JEI's 1.21.4 builds are NeoForge only.)

- Every turtle type is its own REI entry (searchable, textured portrait). **R** = how to get it, **U** = what it leads to.
- **Turtle Genome**: generation, markers, comes-from / leads-to routes (paged), gene caps, drops. **Turtle Breeding Tree**: the whole tree on one pannable page (drag, wheel, shift-wheel, jump buttons, zoom; hover boxes parents and children, click opens the genome page, R / U work). **Path to Turtle** (R on a type): only the crosses needed to get from vanilla turtles to it, both parents drawn; where a type has several recipes, the one needing the fewest turtles. **Turtle Breeding**: parents → offspring with chance (the tank's potions never change it). **Turtle Production**: drops on grow-up and count by yield.
- All numbers come from `TurtleTypes`, `Genetics`, `TurtleHooks` and the incubator constants, so tuning the tree updates the pages. The tree layout is automatic (`TreeLayout`): column = generation, one trunk parent per type.

## Climate machines ✅

A second tier of the incubator and the nursery where you pick the **biome** inside and the **color of the interior light**.

| Machine | Upgrade item | Recipe (shaped 3×3) |
|---|---|---|
| **Climate Incubator** | Incubator Climate Kit | gold ingots in the corners, Pearls on the four edges, glowstone in the middle |
| **Climate Nursery** | Nursery Climate Kit | glowstone dust in the corners, Pearls on the four edges, glowstone in the middle |

- **In-place upgrade**: right-click the placed incubator, or any block of a formed nursery, with its kit. Clutches, babies and items stay. One kit covers the whole cube. Breaking the machine gives the kit back.
- **Biome Sample** (compass over a glass bottle): use an empty one to record the biome you stand in; sneak-use wipes it. It records any biome, modded ones too. Put it in the machine's sample slot; it is never used up.
- **Lamp**: any dye in the lamp slot colors the lamp, glass and drifting motes; empty is warm white. Not used up. It also picks the color multicolor turtles drop. The machine also gives off light (level 10), which vanilla cannot color.
- Right-clicking a climate machine with a recorded sample or a dye swaps it in and hands the old one back. Both slots are in the GUI too. Hoppers do not take them out.
- The sample changes only the machine: substrate (incubator floor, nursery sand floor), nursery water color and ambient particles. **The world's real biome is never changed.** Biomes are grouped into looks by `climate/ClimateFamily`.
- **Climates** (`climate/Habitat`, `Conditions`, `Production`): each type has an ideal and a disliked `ClimateFamily`. Ideal: hatching (an average of both parents), growth and grow-up drops x1.5; disliked x0.5 (fractions are rolled). Wild turtles use the real biome; a climate incubator or nursery uses its sample, a basic one (or no sample) the biome it stands in. The genome scanner shows it. No fluid needs: that was tried and dropped as too complicated for now. `Climate.allows(genome, biome)` stays a hook for other hard rules; the dimension rule lives in `NurseryRealm`.
- **Biome and light pick the drop**: the wooden turtle's log follows the biome (birch forest birch, jungle jungle, taiga spruce, Nether forests stems...). Colored light (the first block overhead being stained glass, or a climate machine's lamp dye) picks a multicolor type's color: any drop named `<color>_...` is matched, so wool and terracotta types work without a table.

### Choices made on the open questions (change if the group disagrees)

| Question | Choice |
|---|---|
| One biome per machine or per clutch? | Per machine (a nursery cube counts as one) |
| Should the tank get the same upgrade? | Not now |
| Fuel or Pearl upkeep? | None: Pearls are paid once, in the kit. Incubator fuel works as before |
| Sample reusable or consumed? | Reusable, and can be wiped and recorded again |

## Dimensions ✅

Every Nether (**N**) and End (**E**) type has a home dimension; the rest are Overworld turtles (`NurseryRealm.home`).
A machine recreates one dimension, from what it is built from or given, never from where it stands:

| Machine | Overworld | Nether | End |
|---|---|---|---|
| Nursery floors filled with | 2 sand, 2 water | 2 soul sand, 2 lava | 4 end stone |
| Tank bed | half sand, half water | half soul sand, half lava | all end stone |
| Incubator climate | any other sample (or biome) | a Nether sample (or standing in a Nether biome) | an End sample (or biome) |

- At home a turtle grows (and its clutch hatches) at full speed; Overworld turtles away from home at a quarter speed
  (`NurseryRealm.STUNTED`); Nether and End turtles not at all, and they get no seagrass. Nothing dies: it waits.
- A clutch belongs to the stranger of its parents' homes (End over Nether over Overworld), so a Fire × Red clutch needs a
  Nether incubator. Parents breed anywhere, so the tree stays reachable: the first Nether types need a Nether sample, which the
  netherrack trip provides.
- Nether and End turtles only live in a tank of their own dimension (Overworld turtles live in any).
- Screens: the nursery and tank show the dimension next to the title; a baby or clutch away from home shows ▼ (stunted) or a
  light blue ✕ ("Not growing"), with a tooltip. Wild eggs never hatch Nether or End types; of the nests, only those in the Nether and the End do.
- Test: `/cheloniculture nursery [nether|end]`, `/cheloniculture tank <w> <d> [nether|end]`; the Try It Out tutorial
  "Nether and End turtles" builds all three nurseries, a Nether tank and two incubators.

## Roadmap

Open questions for the group are in [cheloniculture/open-decisions.md](cheloniculture/open-decisions.md).

- 🔜 Things to spend pearls on (and what the machine Tide Gate becomes next to the player-built portal).
- 🔜 Trading. (Rubies themselves now belong to the Rubies mod.)
- 🔜 Storage turtle placement (how it is put down and carried).
- 🔜 Tank: more modifier types (fertility, growth). Incubator: redstone output.
- 🔜 Tag visuals (collar/particle).
- 💭 Making types directly: feed items to mutate, a "gene splicer".
- 💭 Datapack-driven types (move `TurtleTypes` to JSON) once the shape settles.

## Tutorials ✅

Fifteen Try It Out tutorials (genetics, breeding, incubator, nests, tank, automated farm, tide gate, fighters, hostile turtles, specialty turtles, mining (quarry, tunnel, breaker), farmer (field, berries and vines), climate, habitats, Nether and End turtles) live in
`tutorial/ChelonicultureTutorials` (the `tryitout` entrypoint); see [tryitout.md](tryitout.md).

## Testing

`./dev smoke` ([testing.md](testing.md)) boots a server and runs `/cheloniculture selftest` (genome invariants, inheritance bounds, codec roundtrip, and the egg → hatchling path). Debug commands (op only): `spawn <type>`, `genes <ids…>` (sets the nearest turtle's slots), `info`, `simulate <a> <b> <n>`, `rig llama|climb|oldbarrel|tankpotion|oldincubator` (`command/TurtleRigs`: situations that take long to set up by hand), `selftest`.
