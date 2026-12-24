# Breeding tree v2: transcription

Source of truth: [breeding-tree-v2.webp](breeding-tree-v2.webp) (the friend group's diagram). Parent pairs were read from the
icons in the orange boxes, not from the arrows. 75 types, 80 crosses.

Later types come from [breeding-tree-additions.png](breeding-tree-additions.png) (issue #14: clay to stained glass, arthropod, wool and
the storage line) and issue #15 (slime); with the farmer that makes 88 types and 93 crosses. See "Additions" below.

Key: **P** production, **S** size difference, **B** behavior difference, **N** Nether turtle, **E** End turtle.

## Types

| Turtle | Id | Markers | Parents (chance per hatchling) | Drops on grow-up | Size |
|---|---|---|---|---|---|
| Vanilla | `green` |  | wild / vanilla |  |  |
| Red | `red` |  | Vanilla × Vanilla 8.3% |  |  |
| Yellow | `yellow` |  | Vanilla × Vanilla 8.3% |  |  |
| Blue | `blue` |  | Vanilla × Vanilla 8.3% |  |  |
| Purple | `purple` |  | Blue × Red 10% |  |  |
| Green | `dark_green` |  | Blue × Yellow 10% |  |  |
| Orange | `orange` |  | Red × Yellow 10% |  |  |
| Black | `black` |  | Red × Green 85%; Yellow × Purple 85%; Blue × Orange 85% |  |  |
| White | `white` |  | Red × Green 10%; Yellow × Purple 10%; Blue × Orange 10% |  |  |
| Rainbow | `rainbow` | P | Red × Green 5%; Yellow × Purple 5%; Blue × Orange 5% | a random dye |  |
| Soft | `soft` |  | Red × Yellow 50% |  |  |
| Brittle | `brittle` |  | Blue × Yellow 50% |  |  |
| Hard | `hard` |  | Blue × Red 30% |  |  |
| Nature | `nature` |  | Soft × Blue 40% |  |  |
| Magic | `magic` |  | Brittle × Yellow 40% |  |  |
| Industrial | `industrial` |  | Hard × Red 40% |  |  |
| Dirt | `dirt` | P | Nature × Soft 25% | dirt |  |
| Moss | `moss` | P | Nature × Dirt 25% | moss_block |  |
| Gravel | `gravel` | P | Dirt × Hard 25% | gravel |  |
| Sand | `sand` | P | Gravel × Industrial 25% | sand |  |
| Stone | `stone` | P | Gravel × Hard 25% | cobblestone |  |
| Wooden | `wooden` | P | Moss × Nature 10% | any overworld log |  |
| Ore | `ore` |  | Stone × Industrial 25% |  |  |
| Lapis | `lapis` | P | Ore × Magic 10% | lapis_lazuli |  |
| Redstone | `redstone` | P | Ore × Red 5% | redstone |  |
| Copper | `copper` | P | Ore × Industrial 10% | raw_copper |  |
| Coal | `coal` | P | Ore × Wooden 10% | coal |  |
| Gold | `gold` | P | Copper × Soft 5% | raw_gold |  |
| Iron | `iron` | P | Copper × Hard 5% | raw_iron |  |
| Emerald | `emerald` | P | Coal × Magic 5% | emerald |  |
| Diamond | `diamond` | P | Coal × Hard 2% | diamond |  |
| Lava | `lava` | P N | Stone × Fire 5% | raw_lava |  |
| Obsidian | `obsidian` | P | Lava × Water 50% | raw_obsidian |  |
| Nether | `nether` | N | Obsidian × Magic 10% |  |  |
| Nether Wood | `nether_wood` | P N | Nether × Wooden 10% | warped_stem, crimson_stem |  |
| Soul Sand | `soul_sand` | P N | Nether × Sand 25% | soul_sand |  |
| Netherrack | `netherrack` | P N | Nether × Stone 25% | netherrack |  |
| Ancient Debris | `ancient_debris` | P N | Netherrack × Diamond 0.5% | ancient_debris |  |
| Quartz | `quartz` | P N | Netherrack × Ore 10% | quartz |  |
| Hostile | `hostile` | B | Magic × Hard 30% |  |  |
| Neutral | `neutral` | B | Nature × Industrial 30% |  |  |
| Fire | `fire` | N | Magic × Red 25% |  |  |
| Water | `water` | P | Magic × Blue 25% | raw_water |  |
| Ice | `ice` | P | Water × Blue 25% | ice |  |
| Barbarian | `barbarian` | B | Hostile × Industrial 15% |  |  |
| Warrior | `warrior` | B | Barbarian × Industrial 10% |  |  |
| Mount | `mount` | B | Neutral × Industrial 20% |  |  |
| Large | `large` | S | Neutral × Magic 10% |  | ×2.0 |
| Small | `small` | S | Neutral × Magic 10% |  | ×0.5 |
| Pegasus | `pegasus` | B | Mount × Magic 1% |  |  |
| Mining | `mining` |  | Small × Industrial 5% |  |  |
| Knight | `knight` | B | Warrior × Iron 5% |  |  |
| Ranger | `ranger` | B | Warrior × Gold 5% |  |  |
| Winged Knight | `winged_knight` | B | Knight × Pegasus 1% |  |  |
| Winged Ranger | `winged_ranger` | B | Ranger × Pegasus 1% |  |  |
| Mob | `mob` |  | Hostile × Neutral 20% |  |  |
| Monster | `monster` | B | Mob × Magic 10% |  |  |
| Fur | `fur` | P | Mob × Soft 10% | a random one of leather, white wool, rabbit hide, string, phantom membrane |  |
| Meat | `meat` | P | Mob × Red 10% | a random raw meat (vanilla's seven; Eat Everything's too) |  |
| Undead | `undead` | B P | Monster × Brittle 5% | rotten_flesh |  |
| Guardian | `guardian` | B P | Monster × Water 5% | prismarine_shard |  |
| Wither | `wither` | B P N | Undead × Nether 0.5% | wither_bone_fragment |  |
| Blazing | `blazing` | B P N | Monster × Nether 1% | blaze_splinter |  |
| Crying | `crying` | B P N | Blazing × White 5% | ghast_tear |  |
| Ender | `ender` | B P E | Blazing × Magic 1% | ender_pearl |  |
| Creeper | `creeper` | B P | Blazing × Coal 5% | gunpowder |  |
| Chorus | `chorus` | P E | Ender × Nature 25% | chorus_fruit |  |
| End Stone | `end_stone` | P E | Ender × Stone 25% | end_stone |  |
| Resourceful | `resourceful` | N | Ancient Debris × Ender 1% |  |  |
| Missile | `missile` | B | Winged Knight × Creeper 1% |  |  |
| Employed | `employed` | S | Mining × Pegasus 1% |  | ×0.7 |
| Ancient | `ancient` | S E | Large × Wither 1% |  | ×1.8 |
| Chaos | `chaos` | S | Missile × Ancient 50% |  | ×1.6 |
| Order | `order` | S | Employed × Resourceful 50% |  | ×0.8 |
| World | `world` | S B | Chaos × Order 100% |  | ×30.0 |
| Clay | `clay` | P | Water × Dirt 25% | clay_ball |  |
| Terracotta | `terracotta` | P | Clay × Hard 25% | terracotta |  |
| Stained Terracotta | `stained_terracotta` | P | Terracotta × Rainbow 5% | terracotta in a random color (colored light picks) |  |
| Glass | `glass` | P | Sand × Fire 25% | glass |  |
| Stained Glass | `stained_glass` | P | Glass × Rainbow 5% | stained glass in a random color (colored light picks) |  |
| Wool | `wool` | P | Fur × Rainbow 5% | wool in a random color (colored light picks) |  |
| Arthropod | `arthropod` | P | Monster × Fur 5% | string or spider_eye |  |
| Slime | `slime` | P | Monster × Green 5% | slime_ball |  |
| Storage | `storage` |  | Neutral × Wooden 20% |  | 54 slots, sneak + empty hand |
| Barrel | `barrel` |  | Storage × Industrial 20% |  | 54 slots |
| Large Storage | `large_storage` |  | Storage × Large 10% |  | 108 slots (2 pages) |
| Warehouse | `warehouse` |  | Large Storage × Large 1% |  | 324 slots (6 pages) |
| Farmer | `farmer` |  | Small × Nature 5% |  | harvests and replants ripe crops |

Crosses that share a parent pair are exclusive slices of one roll; whatever is left over gives one of the parents (50/50).

| Pair | Children | Left for the parents |
|---|---|---|
| Vanilla × Vanilla | Red, Yellow, Blue 8.3% each | 75.1% |
| Red × Yellow | Soft 50%, Orange 10% | 40% |
| Blue × Yellow | Brittle 50%, Green 10% | 40% |
| Blue × Red | Hard 30%, Purple 10% | 60% |
| Neutral × Magic | Large 10%, Small 10% | 80% |
| Red × Green, Yellow × Purple, Blue × Orange | Black 85%, White 10%, Rainbow 5% | **0%** |
| Chaos × Order | World 100% | **0%** |

No pair is over 100%. Every type is reachable from vanilla turtles (checked by the selftest).

## Additions: what the picture leaves open

The additions picture gives names, parents and chances, but no key letters and no sizes. Chosen here, change if the group disagrees:

1. **Recipes it changes.** Terracotta was Dirt × Fire 15% and dropped every color; Wool was 15%; Storage had a placeholder
   (Wooden × Mount 10%). All three now follow the picture. A plain terracotta turtle drops plain terracotta; the colors moved to Stained Terracotta.
2. **Arthropod's first parent** is the smiling face with horns, which is Monster in the main diagram (Hostile is the frown). It
   drops string or spider eyes and does not attack.
3. **Slots:** Barrel holds what Storage does (as a barrel and a chest do in vanilla), Large Storage twice that, Warehouse six times.
4. **Slime's "Green Turtle"** is read as the diagram's Green (`dark_green`), not the plain turtle.

## Things in the diagram to confirm

1. **Two "green" turtles.** The diagram's Green Turtle (Blue × Yellow) is new, id `dark_green`. The id `green` stays the vanilla
   turtle so existing worlds keep working. It is displayed as plain "Turtle" and its spawn egg is the vanilla Turtle Spawn
   Egg (old `green_turtle_spawn_egg` stacks turn into it when they sit in an inventory).
2. **A line from Monster Turtle ends in empty space** at the right edge (behind the Guardian box). Is a turtle missing there?
3. **Large and Small have identical boxes** (Neutral + Magic, 10% each). Implemented as 20% in total, split evenly. Intended?
4. **Resourceful's first parent icon** is a small brown cube. It was read as Ancient Debris (the line agrees); it could be mistaken for Soul Sand.
5. **Mount Turtle** has a black "=" glyph next to its B. Ignored; does it mean something?
6. **Arrows disagree with boxes** around Magic / Neutral / Fire / Water (lines run between boxes). The box icons were followed.
7. **Dead ends:** Winged Ranger (unlike Winged Knight) leads nowhere. So do several others (Meat, Fur, Guardian, Creeper, ...).
8. **Ore Turtle has no P** although every ore-like turtle around it does. It drops nothing.
9. **Black, White and Rainbow pairs add up to exactly 100%**, so those pairs never give a parent type back.

## Drops chosen here (the diagram only says "P")
Revised after the first playtest: Lava → raw lava and Water → raw water (8 + a bucket craft a full bucket), Wooden → a
random overworld log, Nether Stem (id `nether_wood`) → warped or crimson stem, Ice → ice, Wither → wither bone fragment
(9 make a skull), Blazing → blaze splinter (3 on a diagonal make a rod; vanilla also accepts the mirrored diagonal),
World → nothing. Unchanged guesses: Rainbow → a random dye, Fur → a random hide or fiber, Meat → a random raw meat, Undead → rotten
flesh, Guardian → prismarine shard, Crying → ghast tear, Creeper → gunpowder.

## Sizes chosen here (the diagram only says "S")

Small ×0.5, Large ×2.0, Employed ×0.7, Ancient ×1.8, Chaos ×1.6, Order ×0.8, World ×30.0 (playtest 2026-12: employed and order are smaller than a regular turtle; Chaos from Missile × Ancient and Order from Employed × Resourceful, per Blu).

## B, N and E
Many B behaviors are now built (see `docs/cheloniculture.md`, Type behaviors). Still undefined: Neutral, Ender, World,
and everything N and E.
