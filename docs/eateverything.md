# Eat Everything

Every animal drops something to eat. Where it makes sense the drop is raw and cooks (furnace, smoker, campfire) into
something better; a mob killed while burning, or with Fire Aspect, drops it already cooked. On top of that: **coleslaw**,
the best food in the game and the most work to make.

## Animal foods

| Animal | Raw (hunger) | Cooked (hunger) | Notes |
|---|---|---|---|
| Squid | Raw Squid 1 | Calamari 5 | drops 1-3 |
| Glow squid | Raw Glow Squid 1 | Glow Calamari 5 | raw: Glowing; cooked: Night Vision |
| Dolphin | Raw Dolphin Fin 3 | Dolphin Fin 7 | cooked: Dolphin's Grace |
| Turtle | Raw Turtle in Shell 2 | Turtle Shell Soup 6 | cooks in its shell; Water Breathing |
| Axolotl | Raw Axolotl 1 | Cooked Axolotl 4 | cooked: Regeneration |
| Frog | Frog Legs 2 | Cooked Frog Legs 5 | cooked: Jump Boost |
| Parrot | Raw Parrot 3 | Cooked Parrot 6 | raw: 30% Hunger |
| Bat | Raw Bat 1 | Bat Soup 6 | soup is crafted: raw bat + brown mushroom + bowl; raw: 50% Hunger, 20% Poison |
| Bee | Raw Bee 1 | Roasted Bee 2 | raw: 40% Poison |
| Silverfish | Raw Silverfish 1 | Fried Silverfish 3 | raw: 50% Hunger |
| Endermite | Endermite 2 | (none) | eaten raw, teleports you like chorus fruit |
| Spider, cave spider | Spider Leg 2 | Cooked Spider Leg 5 | raw: 40% Poison |
| Fox | Raw Fox Ribs 2 | Fox Ribs 6 | raw: 30% Hunger |
| Cat, ocelot | Raw Cat Drumstick 2 | Cat Drumstick 5 | raw: 30% Hunger |
| Wolf | Raw Wolf Chop 2 | Wolf Chop 6 | raw: 30% Hunger |
| Goat | Raw Goat Shank 2 | Roast Goat Shank 6 | |
| Llama, trader llama | Raw Rack of Llama 2 | Rack of Llama 6 | |
| Horse, donkey, mule | Raw Horse Steak 3 | Horse Steak 8 | |
| Camel | Raw Camel Hump 3 | Roast Camel Hump 9 | |
| Armadillo | Raw Armadillo 2 | Armadillo on the Half Shell 6 | cooked: Resistance |
| Panda | Raw Panda Belly 3 | Panda Belly 8 | |
| Polar bear | Raw Bear Steak 3 | Bear Steak 8 | raw: 30% Hunger |
| Sniffer | Raw Sniffer Roast 3 | Sniffer Roast 10 | drops 2-4 |
| Ravager | Raw Ravager Rib 4 | Ravager Prime Rib 12 | drops 2-4 |
| Villager, wandering trader | Raw Testifibrisket 3 | Testifibrisket 8 | drops 1-2; raw: 30% Hunger |
| Illagers: pillager, vindicator, evoker, illusioner | Raw Brined Testifibrisket 3 | Brined Testifibrisket 8 | drops 1-2; raw: 30% Hunger; salted, so a little more saturation than the plain one |
| Player | Raw Player Chop 3 | Player Chop 8 | drops 1-2, on top of the inventory; raw: 30% Hunger |
| Strider | (none) | Seared Strider Legs 6 | lives in lava, so it drops cooked; Fire Resistance |

Effects from raw food last 3 seconds and from cooked food 10 (`ModFoods.RAW`/`COOKED`). Vanilla already feeds you from cows, mooshrooms, pigs, sheep, chickens, rabbits, hoglins and fish. Babies drop nothing,
as in vanilla. Undead (zombie villagers too), golems, witches, and magical things (allays, vexes, blazes, the Warden) are left out.

## Coleslaw

Shapeless: **cabbage, carrot, mayonnaise, vinegar, sugar, mustard, peppercorns, bowl** → Coleslaw (14 hunger, 1.2
saturation, Regeneration 30 s, Absorption 3 min, Haste 3 min; stacks to 16; the mayonnaise, vinegar and mustard bottles come back).

| Ingredient | How |
|---|---|
| Cabbage | Cabbage crop (from Cabbage Seeds, on farmland; grows slowly, like beetroot). Seeds come from **wild cabbage** on grass (a patch every ~12 chunks) and from harvests. A cabbage also crafts into 2 seeds. |
| Mustard | 3 Mustard Seeds + glass bottle. Seeds come from the mustard crop and from **wild mustard** on grass (rarer: a patch every ~24 chunks). |
| Peppercorns | Use a ripe (red) **peppercorn vine** to pick 1-2 (or break it for 1-3). Vines generate on trees in jungles and swamps, spread exactly like vanilla vines, ripen on random ticks (bone meal ripens them), and are climbable. Shears collect the vine. |
| Bottle of Oil | Shapeless: 3 pumpkin seeds + glass bottle, or 3 melon seeds + glass bottle (stacks to 16). |
| Mayonnaise | Shapeless: oil + egg. |
| Yeast | Shapeless: sugar + brown or red mushroom → 2 yeast. |
| Mead | Brewing stand: honey bottles in the bottle slots, yeast on top. A drink like a honey bottle (stacks to 16): Strength, Speed and Weakness for 30 s. |
| Vinegar | Brewing stand: mead in the bottle slots, yeast on top. Stacks to 16; drinking it stings (1 Thorns damage). |

## With Cheloniculture (`synergies/syn_cheloniculture_eateverything`)

- Every grown turtle drops raw turtle when killed (soup if it was burning), bred or wild, whatever its type. The synergy
  rolls the vanilla turtle loot table and keeps only the meat, so Looting counts.
- Meat turtles can produce every raw meat here (`ModFoods.rawMeats()`) besides vanilla's seven.

## With Rubies (`synergies/syn_eateverything_rubies`)

With the burr mill around, coleslaw's makings must be milled: the mill recipes replace the hand recipes for mustard, oil
and peppercorn coleslaw. Those eateverything recipes carry a `packcore:mods_enabled` load condition, so they exist only
while this synergy is off. Mayonnaise (egg + oil) is unchanged. Every burr mill recipe is in REI (`synergies/syn_rei_rubies`).

| Burr mill | Gives | Then |
|---|---|---|
| Mustard Seeds | 2 Mustard Powder | 2 powder + glass bottle = Mustard (the only mustard recipe) |
| Peppercorns | 2 Black Pepper | coleslaw takes Black Pepper (the only coleslaw recipe) |
| Pumpkin, melon or cabbage seeds | 1 Oil Drops | 2 drops + glass bottle = Bottle of Oil (the only oil recipe) |
| Sunflower | 3 Oil Drops | |

Every recipe names one item per slot, with no tags or either/or lists, so recipe viewers (REI) show each recipe plainly;
a variant gets its own recipe instead (oil from pumpkin or melon seeds, one grinding recipe per seed).

Its self-test checks run inside `/eateverything selftest` (`EatCommand.EXTRA_CHECKS`); its tutorial ("Milling for
coleslaw") registers only when Try It Out is loaded.

## With Briars (`synergies/syn_briars_eateverything`)

Kudzu cooks into **Kudzu Chips** (issue #42) in a furnace, smoker or campfire, with kelp's times and experience. They restore
what dried kelp does (1 hunger, 0.3 saturation modifier) but take as long to eat as any other food (1.6 s). Mats don't cook; shears turn
a mat into 2 kudzu and a dense mat into 4. Checks run inside `/eateverything selftest`.

## Code

- Items in `ModFoods` (its own creative tab plus vanilla's). `ModFoods.DROPS` is the one table of who drops what
  (added to vanilla loot tables, with vanilla's fire-cooking and Looting functions); `ModFoods.COOKS` pairs raw with
  cooked. Cooking recipes are JSON (`data/eateverything/recipe/`), unlocked by `advancement/unlock_recipes.json`.
- `ModBlocks`: `FourStageCropBlock` (mustard, cabbage), `WildPlantBlock`, `PeppercornVineBlock` (a `VineBlock` with a
  `ripe` property). `ModWorld` + `world/PeppercornVineFeature`; patch sizes and rarities are in
  `data/eateverything/worldgen/`.
- Mead and vinegar are items, not potions, so the brewing registry can't make them: the mixins in `mixin/`
  (brewing registry, bottle slot, brewing stand hopper check) ask `ModBrewing` first.
- Textures: `tools/gen_eateverything_textures.py` (pixel maps for the meats and plants, vanilla recolors for bottles,
  seeds, coleslaw and the vine). Edit and re-run; don't hand-edit those PNGs. Raw Squid, Calamari and the parrot meats
  are the original hand-drawn sprites.
- `/eateverything pen` (glass box with one of every animal; hostile ones need Easy or harder), `villagers` (villager, trader, illagers and ravager standing still in a row), `garden` (crops, wild
  plants, vines, brewing stand), `kit` (coleslaw's non-grown ingredients), `grow` (ripen everything nearby),
  `find vines|wild` (teleport above a fresh jungle/swamp or plains), `selftest` (runs in `./dev smoke`, `EAT_SELFTEST`).
- Tutorials: `tutorial/EatEverythingTutorials` ("Eat every animal" and "Coleslaw"); the burr mill one is `syn_eateverything_rubies`'s `tutorial/MillTutorial`.
