# Briars

Annoyances: things that sting, slow you down and get in the way, but never change how you play or the inside of what you
build. A briar is a thorny bush that snags you as you go by. You can cut its thorns off and make them somebody else's problem.

**Ground rules** (from the group chat: ragebait is fine, but opt-in, and the game itself shouldn't change):

- **Avoidable.** World features stay in their own biomes and you can walk around them. Nothing is forced on you.
- **Roofs keep it out.** Kudzu climbs walls, builds included, but only spreads under open sky, so the inside of anything
  roofed stays clear. Briars only grow where planted or generated.
- **Next to no upside.** The plants reward nobody for walking into them: no hunger, no loot worth having, no shortcuts. Since issue #61
  their thorns can be harvested, but everything made of them is thorny too: it hurts its owner as well, and nothing you need takes a briar.
- **Small stakes.** Half hearts, a few seconds of slowness, a lost minute. Nothing that kills a hardcore run by itself
  (quicksand is the exception, by design: see below).
- **Off switch.** Anything that spreads or acts by itself has a gamerule (`doKudzuSpread`, `doQuicksand`), and the whole mod can be
  soft-disabled in `config/packcore.json` like any other. So that the game still starts then, its worldgen files have a
  load condition and its entries in vanilla's tags are `"required": false`: do the same with new ones.

Every item is in the *Briars* creative tab, and in the vanilla tabs where it fits.

Every tunable number is in `Thorns.java`. Debug: `/briars patch|kudzu|spread [rounds]|grow|find <bush>|kudzu|quicksand|quicksand [survey]|cactus|regrow [ticks]|strewn|crown [fight|prick]|thornproof [leggings|without]|hedge|pond|selftest`.

## Thistles

The commonest briar: patches on grass, coarse dirt and podzol in every overworld biome (about one patch every 3 chunks).
No berries. It grows through four looks (a spiny rosette, bolting with green buds, flowering purple, gone to seed in
white fluff; patches generate mixed) but hurts the same at each. Walking through slows you (× 0.75) and scratches (1 damage per tick you move); breaking one
without shears, an axe or a sword pricks you; only shears get it as an item (plant it somewhere annoying).

## Briars

Four thorny bushes, one per climate. Each grows like a sweet berry bush (stages 0-3, berries from stage 2, bone meal
works) and generates in thick patches (a `random_patch` of mixed stages, about one patch every 10-12 chunks of its biomes).

| Briar | Biomes | Ground | Berry | Eating it |
|---|---|---|---|---|
| Bramble | plains, meadows, forests (oak, birch, dark, flower, windswept), cherry groves | dirt, grass | Brambleberries | prick + Hunger 15 s |
| Greenbrier | swamps, mangroves, jungles | dirt, grass, mud | Greenbrier Berries | prick + Poison 4 s |
| Prickly Pear Cactus | deserts, badlands, savannas | dirt, grass, sand, red sand, terracotta | Prickly Pear | 3 damage (a heart and a half), no curse |
| Gooseberry Thorn | taigas, groves, snowy plains, windswept hills | dirt, grass, podzol | Gooseberries | prick + Nausea 8 s |

- **Walking through** a grown briar (stage 1+): speed × 0.6 (a sweet berry bush is 0.8), 1.5 damage each tick you move.
- **Mobs** treat briars and thistles, at any stage, exactly as sweet berry bushes (issue #65): they never path through one, would rather not
  pass right beside one, and don't spawn in one. Foxes and bees, who ignore sweet berry bushes, go through unharmed. One that is
  pushed or knocked in still gets hurt.
- **Picking** (use at stage 2-3): 1-2 berries (+1 at stage 3), back to stage 1, and it **pricks** you (1 damage).
- **Breaking** with anything but shears, an axe or a sword pricks you. Grown bushes drop 2-3 berries (stage 3) or 1-2 (stage 2).
- **Berries** are 0 hunger, 0 saturation, always edible, and hurt (`briars:briar_berry` damage: "ate something thorny").
  They plant their bush, so you *can* hedge a friend's front door with brambles. That's on you.
- **Prepared, some are fine** (the ones people really do eat): 3 brambleberries or 3 gooseberries + sugar + a glass bottle
  craft **Bramble Jam** / **Gooseberry Jam** (4 hunger, bottle back when eaten); a prickly pear cooked in a furnace, smoker
  or campfire singes its spines off into a **Singed Prickly Pear** (3 hunger). Greenbrier berries are seedy and bland: no recipe.
- Damage is its own type, `briars:briar` ("was torn apart by briars"), no knockback.

## Harvested briars

Issue #61. **Use an axe** on something thorny and you get 1 to 3 **Briars** (the item), for one use of the axe and no prick (`Harvest`).

- **Briar bushes and thistles**, at any stage, are cut down for it. Ripe berries still drop.
- **The vanilla cactus** only loses its thorns, block by block: it turns into a **Dethorned Cactus** (`block/DethornedCactusBlock`), a block and
  item of its own that hurts nothing and destroys no items. An axe does nothing to it.
  - **Its thorns come back** when a cactus would have grown a block: 16 random ticks, about 18 minutes, wherever it is in the column. It is
    a vanilla cactus again then, at age 0. On that tick it also grows a block if a cactus there would have, so growing isn't lost, only
    set back to the start by the cut (at most those 18 minutes).
  - **However it breaks** (by hand, a piston, no support, a block beside it) it drops the dethorned item, and placed again that starts from zero:
    waiting is the only way to more briars. The self-test plays through it.
  - **Otherwise it's a cactus**: same shape, sounds, hardness and tags (camels eat it), smelts into green dye, composts as well. The two stand on each
    other in any mix and count as one column up to three high (`mixin/CactusBlockMixin`, all that is changed about vanilla's).
  - Mobs don't fear it: to them it's a plain obstacle. There is no potted one.
  - With the mod soft-disabled it isn't registered, like every other Briars block: it is gone from the chunks loaded meanwhile.

What briars make:

- **Briar Patch** (3 briars in a row make 4): dry, twisted briars strewn on the ground, 1 to 4 pieces to a block, as pink petals, on
  any solid top. Moving over one does 3 damage (a heart and a half; twice a briar bush), at most twice a second. Only where the pieces lie: you can
  jump over them, or step past a lone piece. They don't slow you. Mobs keep off them as off the plants; foxes and bees are spared.
  Breaking them by hand pricks. Water washes them away, and kudzu smothers them.
- **Crown of Thorns** (5 briars, as a helmet): a leather cap's armor and durability, repaired with briars. Strikes back at attackers
  as Thorns II does, by itself, wearing the crown as Thorns wears armor; enchanted with Thorns II or better, that counts instead. About once a minute, at random, it pricks its
  wearer for half a heart, through any armor (`briars:crown_of_thorns`). `CrownOfThorns`; mobs can wear it too. Worn, it is a model of its own
  (`client/CrownRenderer`): two crossed canes around the head above the eyes, thorns standing up from them, the face clear.

`/briars cactus`, `regrow [ticks]`, `strewn`, `crown`, `crown fight`, `crown prick` set each of these up at once.

## Bushwhacker

An enchantment for boots or leggings (issue #62; one piece is enough, a second adds nothing), one level, from enchanting tables, books,
loot and librarians like any common one. You cut through all the brush. It was called Thornproof at first, and its id still is
`briars:thornproof`, so gear from then has it.

- **Nothing that pricks does any harm**, sound and flinch included: walking through, picking or breaking
  briars and thistles, briar patches, the crown of thorns' own pricks, the vanilla cactus and sweet berry bush. That list is the damage
  type tag `#briars:pricks`, and this half is all data: `data/briars/enchantment/thornproof.json`. Eating a thorny berry still hurts.
- **No brush slows you**: briars, thistles, sweet berry bushes, kudzu and both its mats. That list is the block tag `#briars:brush`; the one test is
  `Bushwhacker.cutsThrough`, asked by `mixin/EntityMixin` where vanilla slows an entity and by the kudzu blocks themselves. A bush still breaks
  your fall. Quicksand and cobwebs are not brush.

`/briars thornproof [leggings|without]` builds a path through all of them and dresses you for it.

## Kudzu

A leafy cover from warm, wet forests (jungles, swamps, mangroves, dark forests: a patch every ~5 chunks) that grows on
any side of a block, like glow lichen, tinted with the biome's foliage color.

- **Spreads, a bit faster than vines:** a kudzu block tries to grow on 1 in 4 random ticks, as often as a vine, but its
  tries mostly succeed (vines mostly fail, and stop at 5 per area). A block gets a random tick about every 68 s at the
  default `randomTickSpeed`. The self-test logs the pace from one block (`kudzu pace` in `runner/run-smoke/smoke.log`); a typical run:
  ~15 kudzu blocks and mats after 30 ticks each (~35 min of play), ~100 after 60 (~70 min), ~250 after 80 (~90 min).
- **Builds up:** kudzu lying only on the ground thickens into a **Kudzu Mat** (1 in 8 per random tick: a 3-pixel tangle
  with leaves sticking up, no collision, slows you to × 0.75), then a **Dense Kudzu Mat** (1 in 12 more: looks half a
  block thick, but you sink into it and stand a quarter block up, wading at × 0.6). Mats send a fresh runner of kudzu to a neighboring spot (1 in 8,
  under open sky only) and go with their ground. Kudzu that also climbs a wall stays a cover. A mat against a wall that
  kudzu has climbed (kudzu on it above the mat, or kudzu or a mat on top) covers its side of the wall too, so the green runs
  on unbroken; a dense mat beside a bare wall sends kudzu up it (in place of a runner, 1 in 8). Mats are lit like snow
  layers (smooth lighting, sides culled by their neighbors), the leaves on them like plants.
- **Climbs anything** with a solid face: ground, stone, trees, and your walls, roofs and floors too (not ice, magma
  and the like: `#briars:kudzu_never_grows_on`). Only a roof keeps it out, since it only spreads under open sky.
- **Smothers** short grass, ferns and other plants you could place a block over.
- **Only under open sky** (nothing above but air, plants and leaves: `MOTION_BLOCKING_NO_LEAVES` heightmap). Caves,
  overhangs and roofed areas stay clear.
- **Not into water** (issue #63): it grows along the bank and stops there, and you can't plant it under water either. One rule covers
  every way it grows (`KudzuBlock.canGrowWithDirection`): spreading, runners, climbing and generated patches. Water that flows into
  kudzu washes it away, as it does vines. Kudzu already under water in an older world does nothing but die (1 in 4 per random tick,
  leaving the water; `doKudzuSpread false` keeps it).
- **Kills grass:** each random tick, kudzu or a mat lying on a grass block roots it into vanilla **rooted dirt** with 1 in 6.
  You see it when you clear the kudzu; grass doesn't spread back onto rooted dirt on its own.
- **Model:** the flat cover, a second layer a little out from it, and a few small leaves leaning out of it.
- **Walking** over ground kudzu slows you a little (velocity × 0.85 per tick). It does *not* cancel fall damage the way
  cobwebs and berry bushes do.
- **Clearing:** kudzu breaks instantly, mats fast (hoes and swords are quicker); none of it drops anything without shears (a mat
  gives 2 kudzu, a dense mat 4), and any piece you miss grows back. Burns fast.
- `/gamerule doKudzuSpread false` stops it everywhere.

### Easter egg: the kudzu bed (keep it out of tutorials and the README)

Fall asleep in a bed with kudzu (or a mat) growing in any block touching it, diagonals included, and, once enough
players are asleep for the night to be skipped, the kudzu takes you while your eyes close: vines creep in from the
edges of the screen (the kudzu cover and leaf textures, foliage-tinted and a third of the screen or more each, springing open as
the growth reaches them), with rustling
and a quickening heartbeat (the view and the kudzu darkening as it closes), lunge over the last of your view in leaves bigger than your face, go dark, and you die ("was
consumed by kudzu in their sleep"). It starts 5 sleep ticks in and kills you 70 ticks later, before vanilla's 100-tick
skip, so the night isn't skipped. Getting out of bed while it creeps saves you. Survival and adventure only;
`doKudzuSpread false` turns it off. The bed is left under a **kudzu shroud** (`KudzuBed.shroud`; the only way kudzu ever
covers a bed: beds are in `#briars:kudzu_never_grows_on`), which counts as kudzu beside the bed, so that bed keeps
killing you until you shear it clean (2 kudzu). Server: `KudzuBed` (timings in `Thorns`); client: `client/ConsumeOverlay`
(draws the block textures `kudzu` and `kudzu_leaf`). `/briars bed [clean]` builds a test bed.

**Villagers** too (issue #43): one asleep in such a bed is noticed within a second (`Thorns.VILLAGER_CHECK`) and killed 70 ticks
later, with rustling anyone nearby can hear, and its bed is left under a shroud. They never make the night skip, so
it doesn't wait for that. Waking up (a bell, a hit) saves them, `doKudzuSpread false` turns it off, and an ordinary
wall between bed and kudzu keeps them safe. `/briars bed villager` puts one to bed (at night).

## Quicksand

Pools in all three jungles (jungle, sparse jungle, bamboo jungle), asked for in issue #48: hard to get out of, and deadly
if you're careless. The one thing in Briars that can kill you by itself, so it is slow, visible and has a way out.

- **Telling it from sand:** darker and wetter, with slow ripples and now and then a bubble. Jungle floors have no other
  sand. Mobs walk around it, and nothing spawns on it.
- **Sinking:** wading, your eyes go under after about 16 seconds. Keeping still makes it about 40; sprinting, or jumping with
  nothing to hold, about 5.
- **Getting out:** wade to the edge (a block every 3 seconds) and hold jump against it (or against a block somebody put there): you
  haul yourself up, 0.4 blocks a second, from any depth. Or a friend hooks you with a **fishing rod**: each catch pulls you 0.6
  blocks toward them and 0.4 up. From the middle of a pool, a calm player is out in about 15 seconds.
- **Going under:** with your eyes covered your air lasts 5 seconds, then it's a heart a second (`briars:quicksand`, "was swallowed by
  quicksand"; armor, Water Breathing and Respiration don't help). The undead, golems and water animals don't mind.
- **Everything sinks:** mobs (they climb out if they bump into the edge), boats and minecarts, with or without riders, and items, which lie at the
  bottom until dug out or despawned. Flying mobs and projectiles don't.
- **The block** digs like sand but slower (a shovel helps), and gives nothing without Silk Touch. No bucket, no
  recipe. It doesn't flow or fall, and kudzu and trees don't grow on it. Like water, it breaks a fall.
- **Pools** (`world/QuicksandPoolFeature`, about one pool per 10 chunks of sparse jungle and per 20 of the hillier jungle): 5 to 9 blocks across, 3 deep in the middle, 2 at the rim, level with
  the ground, only in natural earth, with solid blocks at every side and below and a level bank to climb out on. They
  generate before trees and plants, so those grow around them. A spot that is too steep, wet or hollow gets none.
- **Off switch:** `/gamerule doQuicksand false`: no new pools, and quicksand still holds you but never hurts.
- **Code:** `Quicksand` has the rules. Movement runs only on the side that moves the entity (a player's own client, the
  server for mobs); the server must not slow a player too, or it disagrees with their moves and pulls them back.
- `/briars quicksand` builds a pool, `/briars find quicksand [biome]` takes you to a real one, and `/briars quicksand
  survey [chunks]` generates chunks of each jungle and counts pools (slow; also logged).

Ground rules it bends: small stakes (it can kill). It keeps the rest: avoidable, no upside, off switch.

## Ideas (not built yet)

Grouped by how they stay opt-in. A personal **curses** toggle (`/briars curses`, a per-player list you switch on for
bragging rights) would be the opt-in for the "it happens to you" ideas, and the same list could include
**prankable**: prank items only work on players who switched it on.

**In the world, avoidable (like briars and kudzu):**
- **Burdock patches:** brushing past sticks **burrs** in a random empty inventory slot. Worthless, unstackable past 4, and you have to throw them out.
- **Stinging nettle** along rivers: walking through gives a few seconds of **Itchy** (a faint red vignette and the occasional camera twitch).
- **Poison ivy** ground cover in forests: Itchy for a minute; milk cures it.
- **Ticks** in tall grass: a small chance one latches on and slowly drains hunger until you shear it off or stand by a fire.
- **Mosquitoes** in swamps at night: a tiny mob that buzzes in your ear and nips for half a heart. Easy to swat, hard to see.
- **Seagulls** on beaches that snatch the food you're holding if you stand still too long, then fly off with it (drop it later, somewhere).
- **Crows** that pick up shiny things (nuggets, rubies) left on the ground and fly a few blocks away with them.
- **Loose gravel:** a rare "pebble in your boot" after walking on gravel; slightly slower until you sneak for two seconds to shake it out.
- **Thistle down:** breaking a thistle bursts into fluff particles that blind you for a second.

**Prank items (only on players who opted in to prankable):**
- **Squeaky Planks:** look like ordinary planks, creak loudly when walked on.
- **Whoopee Cushion:** place it on stairs or slabs; whoever sits or steps on it makes the noise, with chat attribution.
- **Caltrop Pebble:** nearly invisible on the floor; stepping on it without boots stings and makes you yelp.
- **Fake ore** (synergy with Rubies): **Fool's Ruby** ore looks like ruby ore and drops gravel.
- **Glued item:** a crafted "glue" that makes one item stick to a friend's hotbar slot for a minute (can't drop or move it).

**Personal curses (self-imposed challenges):**
- **Wet socks:** after stepping in water, squelch sounds on every step for 30 seconds.
- **Stubbed toe:** sprinting into a block corner has a small chance of a yelp and a second of slowness.
- **Butterfingers:** a tiny chance to fumble the item you're switching to onto the ground (pick it right back up).
- **Hiccups:** every so often you hop for no reason.

**Synergies** (Eat Everything's Kudzu Chips are built: `synergies/syn_briars_eateverything`, see `docs/eateverything.md`):
- **Cheloniculture:** turtles eat kudzu, so a turtle pen keeps it trimmed.
- **Rubies:** the burr mill grinds briar canes into "thorn dust", for a prank caltrop recipe.
