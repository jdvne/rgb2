# Gunner

Lead, guns and what they fire (issue #85). It is built of Rubies' machines and Paratech's carbon steel, so it needs both mods: a pack without one of them
builds without Gunner (the root `build.gradle` says so), and when one is soft-disabled Gunner turns itself off (`Gunner.enabled()`).

Every tunable number is in `mods/gunner/src/main/java/org/devines/gunner/Tuning.java`. Damage here is in half hearts, before armor.

## Lead

Lead ore is in stone and deepslate all over the Overworld below y 80: veins of up to 8, six tries a chunk. It needs a stone pickaxe and drops raw lead
(fortune applies). Raw lead, the ore and lead dust smelt or blast into ingots; the burr mill makes one dust of an ingot and two of raw lead. Nuggets
and blocks craft as iron's do.

## Making guns

Parts are machined from Paratech's **carbon steel** in Rubies' machining table, and a crafting table puts them together.

| Part | Machined from |
|---|---|
| Gun Stock | 5 sticks, 1 carbon steel |
| Short Barrel, Long Barrel | 2 or 4 carbon steel in a row |
| Trigger | 1 carbon steel, 2 iron nuggets |
| Receiver | 6 carbon steel |
| Magazine | 4 carbon steel, 2 copper ingots |
| Cylinder | 6 carbon steel |
| Scope | 2 carbon steel, a spyglass between them |
| Silencer | 5 carbon steel, a netherite ingot |
| Lead Bullets, Copper Casings | 2 from a lead or a copper ingot |

A gun is mended on an anvil with carbon steel (`#gunner:repairs_guns`) or with Mending. Combining two worn guns in a crafting grid is vanilla's own recipe:
the new one is empty, plain and has no silencer.

## Guns

| Gun | Fires | Damage | Shots a second | Rounds | Reload | Whole damage to, then | Heard |
|---|---|---|---|---|---|---|---|
| Pistol | pistol rounds | 4.5 | 5 | 12 | 1.4 s | 16 blocks, half at 48 | 64 |
| Revolver | pistol rounds | 8.5 | 2.2 | 6 | 2.2 s | 20, half at 64 | 88 |
| Submachine Gun | pistol rounds | 2.5 | 13.3 | 30 | 2 s | 10, 40% at 32 | 80 |
| Assault Rifle | rifle rounds | 4 | 8 | 30 | 2.2 s | 28, 60% at 80 | 112 |
| AK Rifle | rifle rounds | 5 | 6.7 | 30 | 2.4 s | 24, 60% at 72 | 112 |
| Light Machine Gun | rifle rounds | 4 | 10 | 100 | 5.5 s | 28, 60% at 80 | 128 |
| Hunting Rifle | heavy rounds | 13 | 0.8 | 5 | 0.7 s a round | 48, 70% at 128 | 144 |
| Sniper Rifle | heavy rounds | 8 (up to 72) | 0.7 | 5 | 3.2 s | all of its 200 | 176 |
| Shotgun | shells | 9 × 2.5 | 1.1 | 6 | 0.55 s a shell | 6, 20% at 28 | 112 |
| Clip Shotgun | shells | 9 × 1.8 | 2.9 | 8 | 2.5 s | 5, 20% at 22 | 112 |
| Judge Shotgun | shells | 6 × 2 | 2.2 | 5 | 2.2 s | 4, 20% at 18 | 96 |

- **Keys** (Options, Controls, Gunner): Fire (left click), Scope (right click), Reload (R). Held, Fire goes on firing. With a gun in hand the attack key neither
  digs nor hits, whatever Fire is bound to. Right click is always the scope's with a sniper rifle in hand. With other guns it aims only when there is nothing else for it to do: it opens doors and chests, and throws the grenade or
  raises the shield in the other hand, as ever. Bound to a button of its own, Scope always aims.
- **R**: Iris (reload shaders) and Essential (emote wheel) also start out on R. `client/KeyDefaults` gives them F9 and V as defaults instead, which nothing else in the pack uses. Only defaults: whoever
  has run the pack before has the old keys in `options.txt`, and gets the new ones with Reset in Options, Controls.
- **Aiming** (Scope, on and off; every gun but the sniper rifle): the gun comes up to the eye and its sights take the crosshair's place, with a zoom of a quarter and 30% slower walking. After 0.2 seconds the spread is 40% of the usual,
  what holding the trigger adds included; a shotgun's pattern is 70% as wide. No headshots. Reloading lowers it. A pair can't be aimed. Where each gun goes is worked out from its sights by the model generator (`aim.json`).
- **Hits are worked out at once** on the server, by where the shooter looks. Bullets go through what has no collision (grass, cobwebs, water) and stop at
  anything else, glass too. They break nothing. PvP rules hold, and to everything they hit they are arrows (below). The moment of safety after a hit doesn't apply, so fast fire counts.
- **Shotguns** have a pattern: one pellet in the middle, the rest in rings. All that hit one target are one blow, against armor too.
- **The view climbs** with each shot and comes half of the way back: 9 degrees with a shotgun, 6.5 with a judge shotgun, 5.5 with a clip shotgun, and 0.7 to 4 with the others.
- **Holding the trigger** opens the spread of automatic guns, by more the longer.
- **Sniper rifle**, after Team Fortress 2's: unscoped it does 8 and hits no heads. Scoped it charges (starting after a second, full 2.2 seconds later) to 3 times that, and
  a hit to the head does 3 times more: 24 at once, 72 charged. A shot within 0.2 seconds of raising the scope is no headshot. Walking is 70% slower. Any shot starts the charge over, and the scope stays up.
- **Light machine gun** in hand: 15% slower walking.
- **A pair**: a pistol, revolver or judge shotgun in each hand (the same or not; F moves one to the other hand) take turns, so twice as fast, with twice the spread; reloading both takes 1.6 times as long.
- **Hit sound**, for the shooter alone: the harder the hit, the deeper, from 1.6 times its pitch at 1 damage to 0.6 at 24. A headshot has a sound of its own, a crack and a bell. A mark
  at the crosshair: white, red for a headshot, larger and red for a kill.
- **A silencer** goes on any gun but the revolver and the judge shotgun in a crafting grid, and comes off when the gun is crafted by itself. Silenced, a gun is heard 12 blocks off, has no flash, and doesn't
  wake sculk. A revolver that got one in an older world is as loud as any, and still gives it back. Otherwise a gun is heard as far as the table says, beyond 45% of that as a dull thud.
- **Fairness**: a target is where the shooter saw it, 3 ticks ago plus their ping, at most 8 (`shoot/Rewind`).

## Moving

For every player at any time, gun or not, but for leaning.

| | How | What it does |
|---|---|---|
| **Lean** | aim and crouch, then hold left or right | The eye goes 0.6 blocks out to that side in 0.2 seconds, and the view tilts 7 degrees. Left and right don't step meanwhile; forward and back do. Letting go, standing up or lowering the gun straightens. |
| **Slide** | crouch while sprinting | Some 5 blocks in 0.9 seconds, slowing from 10 blocks a second to 1.2, 0.6 high; a tap is enough. Then crouching if the key is still down. |
| **Crawl** | the Crawl key (`` ` ``, left of 1) | Lies down, and up again; a jump or a sprint also gets up. At vanilla's crawling speed, 0.6 high, and only up where there is room. |
| **Dash** | tap left or right twice within a quarter second | 3 blocks to that side in 0.3 seconds, on the ground only, then not again for 1.5 seconds. |

- **Leaning**: shots come from where the eye is, and a bullet, an arrow, a thrown thing, a blow and a blast reach the player there **as well as** where the feet are, so it neither hides nor dodges anything. The box that collides stays. A head needs 0.4 blocks of room, so nobody
  sees or shoots through a block. With hitboxes shown (F3 and B) the second box is orange. The sniper rifle's scope counts as aiming.
- **Sliding** takes half a second of sprinting before it and gets no further than the sprint would have, so it is no faster way to travel. A wall, a hit or a jump ends it. Speed makes it up to 1.4 times as long; slowing armor, soul sand and the like shorten it.
- **Ledges** stop a slide and a crawl as they stop crouching, at any speed. To go down, stand up. A dash goes over, like a jump.
- **Lying down** a bullet's spread is 25% less and the view climbs 40% less, for want of room to stand too, but not in a slide. A shotgun's pattern stays.
- **Dashes** don't start while crouching, leaning, lying, in water, riding, gliding or flying. What slows walking, aiming too, shortens them.
- **Options, Controls** has Crawl (Toggle or Hold) and Double-Tap Dash (on or off). Both are kept in `config/gunner-client.json`.

`move/Motion` is all a player's own game does, with no client in it; `client/MoveControl` feeds it the keys, last of all mods. `move/Moves` is the server's side: a client tells it only of crawling and sliding (`Net.Low`), which it checks; the lean it works out itself from
the keys vanilla sends, and it never moves its copy of a player. `move/Lean` says how far out somebody is, by the same rule on both sides. `client/MovePoses` has the bodies.

## As projectiles

A bullet never flies, but for everything it hits it is an arrow: damage type `gunner:bullet` is in `#minecraft:is_projectile`, and what vanilla asks of the entity that hit is answered by a `shoot/Bullet`, which is never spawned. Mobs' shots
follow the same rules. Nothing hurt means no hit sound, no mark, no number and nothing on the target, only what vanilla does for an arrow (an enderman's teleport, a breeze's or a shield's sound).

| What is hit | What happens |
|---|---|
| Projectile Protection | Works: 8% a level. |
| Shield, raised | Stops it from the front; not with Piercing, as crossbows. |
| Wither from half health down, or still forming | Bounces off. |
| Ender dragon, perched | Bounces off. In flight it is hurt. Its own bullets: see [its miniguns](#the-ender-dragons-miniguns). |
| Shulker, closed | Bounces off. Open, it is hurt. |
| Breeze (`#deflects_projectiles`) | Deflects it, harmlessly. |
| Enderman | Teleports away unhurt, and the bullet hits whoever is behind. An ender turtle dodges too, but the bullet ends there. |
| Guardian | Hurt, and its thorns don't reach the shooter. |
| Creaking with a heart | Unhurt; its heart reacts. |
| Armadillo, rolled up | Takes less than half. |
| Ghast's fireball, wind charge | Flies back where the shooter looks. |
| Shulker's bullet, end crystal, boat, minecart | Destroyed, blown up or damaged, as by an arrow. |
| Armor stand | Stops it, unharmed. |
| Item frame, painting | It goes through to the wall. |
| Target block | Gives power, as for an arrow, and counts for Bullseye. |
| Bell, amethyst, big dripleaf | Rings, chimes, tilts. |
| Decorated pot, chorus flower, TNT, candle | Nothing: bullets neither break nor light anything. |
| Button, pressure plate, tripwire | Nothing: a bullet doesn't stay. |
| Advancements | Sniper Duel and Not Today, Thank You count; Take Aim is for arrows. |

Piercing doesn't get past what it bounces off. A grenade is thrown like a snowball, so a breeze throws it back; its blast is an explosion to armor and mobs, which hurts an enderman or a perched dragon.

## Ammunition and grenades

All crafted, shapeless: **pistol rounds** (12) of lead bullets, gunpowder and casings; **rifle rounds** (12) with a second casing; **heavy rounds** (6) with a second of bullets and casings;
**shotgun shells** (8) of 3 lead nuggets, gunpowder, paper and casings.

A **frag grenade** bounces and goes off after 2.5 seconds: 22 damage in the middle, none from 6 blocks. An **impact grenade** goes off where it lands: 14, and 4 blocks.
Walls shelter from both. They harm only the living: no block, frame, armor stand or item.

## Ammunition Satchel

A bag of 12 slots for whole stacks of `#gunner:ammo` (the four rounds and shells; grenades are thrown, not loaded, so they stay out). Crafted of 4 leather, 3 Ballistic Fabric and a carbon steel ingot.

- Carry it anywhere in the inventory or **wear it on the chest**, where it protects from nothing and stands in the way of other armor. It opens with a use in the hand, or with a right click on it in the inventory, worn or not.
  In the off hand it stays shut while a gun is in the main hand, which needs that button.
- **Guns load from it** as from the inventory, Bottomless Clip's too, and the number beside the crosshair counts what is in it. Loose rounds go first, then the worn satchel's, then those of satchels carried, from the first slot on.
  Several all count. What is picked up off the ground doesn't go into it by itself.
- Burned or blown up, it spills what it held, as a shulker box does. Mobs don't wear it; armor stands can.

The rounds are in the item's own `minecraft:container`. `screen/SatchelScreenHandler` writes them at every change and reads them again when something else changed them (reloading with it open), its own slot is locked while it is open, and it shuts
when that very stack is no longer there. `item/SatchelItem` has the rules, `client/SatchelRenderer` the strap and bag on the body.

## Armor

Made in a crafting table of **Ballistic Fabric** (8 string round a carbon steel ingot make 2), which also mends it on an anvil.

| | Armor, toughness | Against bullets | Against blasts | Lasts | Besides fabric |
|---|---|---|---|---|---|
| Bulletproof Vest (chest) | 4, 0 | -40% | -4% | 352 | 1 carbon steel |
| SWAT Gear (helmet, vest, leggings, boots) | 15, 4 | -52% (12, 24, 12, 4) | -40% (8, 16, 8, 8) | 26 × vanilla's | carbon steel, black glass, durable plating, leather |
| Bomb Suit (helmet, jacket, trousers, boots) | 20, 12 | | -80% (20, 28, 20, 12) | 36 × | lead, durable plating, wool, tinted glass, 1 netherite scrap |

- The percentages come after armor points, and **add to Protection, Projectile Protection and Blast Protection** in the same points (4% each, `Armor.protection`). Vanilla's limit of 80% is for all of it together, so nobody is immune and enchanted diamond
  is never worse for being worn with them. Blast Protection does nothing more for a whole Bomb Suit. A grenade's blast is a blast.
- The **Bomb Suit** slows by 30% (helmet and boots 5% each, jacket and trousers 10%) and no blast moves who wears all of it.
- All take armor's enchantments, and no trims, which would not fit their shapes: so they are in the `enchantable` tags and not in `#minecraft:head_armor` and the like, which make armor trimmable.
- Mobs that pick things up wear them, by vanilla's rule (more armor points first). Doglins don't: their vests are painted on.
- Outposts' Weapon Crates have a Bulletproof Vest now and then, and more rarely a piece of SWAT Gear, up to half worn.

What is left of a blow, in half hearts, in a full set (and from the vest alone). The self-test logs these:

| | AK 5 | Hunting Rifle 13 | Shotgun 22.5 | Sniper, head 72 | Frag grenade 22 | Creeper, close 43 | A blow of 7 |
|---|---|---|---|---|---|---|---|
| Bulletproof Vest alone | 2.8 | 7.6 | 13.1 | 41.8 | 20.4 | 40.0 | 6.8 |
| SWAT Gear | 1.1 | 3.6 | 7.6 | 30.4 | 9.2 | 22.7 | 3.5 |
| SWAT Gear with the Bulletproof Vest | 0.9 | 2.8 | 5.8 | 20.6 | 12.7 | 27.7 | 4.1 |
| Bomb Suit | 1.2 | 4.0 | 8.5 | 55.9 | 1.7 | 4.7 | 1.8 |
| Iron | 2.5 | 8.6 | 19.1 | 63.4 | 18.5 | 37.8 | 3.8 |
| Carbon Steel | 1.9 | 6.4 | 14.0 | 62.2 | 13.5 | 37.2 | 2.9 |
| Diamond, and Scrantonum | 1.3 | 4.3 | 9.6 | 60.5 | 9.2 | 27.1 | 1.9 |
| Netherite | 1.2 | 4.0 | 8.5 | 55.9 | 8.3 | 23.4 | 1.8 |
| Diamond, Projectile Protection IV | 0.3 | 0.9 | 1.9 | 12.1 | 9.2 | 27.1 | 1.9 |
| Diamond, Blast Protection IV | 1.3 | 4.3 | 9.6 | 60.5 | 1.8 | 5.4 | 1.9 |
| SWAT Gear, Protection IV | 0.5 | 1.5 | 3.2 | 12.7 | 3.1 | 7.6 | 1.2 |

`client/BombSuitRenderer` draws the Bomb Suit, thicker than armor can be; the others are ordinary equipment assets.

## Enchantments

From the table, books and villagers. Vanilla's **Power** (8% damage a level), **Piercing** (one more target a level, each taking 80% of the one before), **Unbreaking** and **Mending**, and:

| Enchantment | Levels | |
|---|---|---|
| Bottomless Clip | 1 | No reloading: each shot takes its round from the inventory. Not with Mending. |
| Shattering | 4 | Ignores 15% of armor a level. |
| Heavy Recoil | 3 | A shot pushes the shooter back. Fast guns fired downward lift you; no push goes past 0.7 blocks a tick, and a fall it stops doesn't hurt. |

## Mobs with guns

Once the **nearest player** has had a gun, 1 in 100 of these spawns with one. They need no ammunition, and babies never have one.

| Mob | Guns |
|---|---|
| Skeleton, Stray, Bogged | Sniper Rifle, Hunting Rifle |
| Wither Skeleton | AK Rifle, Shotgun |
| Zombie, Husk, Zombie Villager | Pistol, Revolver, Shotgun |
| Drowned | Pistol, Judge Shotgun |
| Piglin | AK Rifle, Submachine Gun, Clip Shotgun |
| Zombified Piglin | AK Rifle, Revolver, Shotgun |
| Pillager | Assault Rifle, Hunting Rifle, Clip Shotgun |
| Vex | Pistol, Revolver |

- **Drops**: killed by a player, 1 time in 100, whatever Looting says, with less than a tenth of its durability. A gun a mob *picked up* always drops, as it was (vanilla's rule).
- **Picking up**: a mob that can pick things up takes any gun over any other weapon, and never gives a gun up for one. `mobGriefing` off stops that, as in vanilla.
- **How they fight** (`mob/GunGoal`, numbers in `Tuning.Use`): they keep their distance, take aim, fire a burst and wait. Aiming makes a click; a sniper's is loud and shows a red beam for over two
  seconds. Breaking the line of sight makes them start over, and their aim lags behind whoever runs across it. On Hard they aim faster and straighter.
- **Damage**: half a player's to players and at most 10 a shot, before difficulty and armor; no headshots. Other mobs take all of it, and a stray bullet starts a fight as an arrow does.
- Neutral mobs stay neutral: a gun changes how they fight, not whom.
- **Pillagers** have one wherever they come from: Pillager Outposts, patrols and raids, whose later waves don't swap it for a crossbow. They aim it as they do a crossbow and never pick one up.
- **Vexes** have one when an evoker calls them too. They fly about their target instead of charging through it, 6 to 10 blocks off, and come out of the walls to shoot. Farming them for guns is no use: 1 in 100 has one, of which 1 in 100 drops it.
- Illagers, witches, ravagers and vexes shoot past each other.

### Given by players

A right click hands over one gun from the stack (a creative player keeps theirs). None of them needs ammunition or wears the gun, which always drops as it was given when they die.

| Who | Takes | Shoots | Give it back |
|---|---|---|---|
| Allay | any gun | monsters that are after the player who gave it, or that this player hit in the last 5 seconds, within 24 blocks | empty hand, as ever |
| Iron Golem, a village's too | Shotgun, Clip Shotgun, Judge Shotgun | whom it would punch; it still punches whoever is nearer than 3 blocks | sneak, empty hand |
| Snow Golem | Submachine Gun | whom it would throw snowballs at, and throws none meanwhile | sneak, empty hand |

- An allay follows its player and fetches as before: with a gun in its hand, guns of that kind. It rests twice as long between bursts as other mobs (`Tuning.ALLAY_REST`). It leaves endermen and the Ender Dragon alone.
- Their bullets go past villagers, players, pets, golems, crystals and boats, unless that is their target (`MobGuns.spares`).
- Iron ingots still mend an iron golem and shears still take a snow golem's pumpkin. Copper Golems aren't in Minecraft 1.21.4.

## Doglins

To a dog what a piglin is to a pig: a grunt in one of three outfits, with 20 health and always a gun, any of the eleven. They hunt players, skeletons and wither skeletons (strays and bogged too), by day and night, and
shoot past each other. They always drop some of what their gun fires, and the gun 1 time in 10 if a player killed them, a quarter to three quarters worn. They never spawn in the wild: only at Outposts and in Grunt Waves. Spawn egg in the creative tab.

Model and texture: `client/DoglinModel` and `tools/gen_gunner_doglin.py` (the same boxes in both; `--preview doglin.png` draws all three). Sounds are vanilla's wolf, deeper, in `sounds.json`.

## The Ender Dragon's miniguns

The moment a player in its fight has a gun in either hand, the Ender Dragon grows two miniguns on its shoulders, with a growl and smoke. It keeps them until it dies, whatever anybody puts away, and through a restart; the next dragon starts
without. In the fight is whoever is in the End, alive, in neither Creative nor Spectator and within 192 blocks of the middle of the island, as far as its boss bar is shown (`DragonGuns.called`, the one rule). A dragon without a fight, from `/summon`, never gets any.

- **When**: while it circles, strafes, approaches its perch and takes off. Not while it charges, lands, perches or dies, so the time to hit it stays.
- **How**: the barrels whirl for 1.5 seconds, then 40 bullets come in 2 seconds, and 5.5 to 7.5 seconds of rest follow. It aims at the nearest player in the fight, with a gun or without, whom a gun can turn to and sees within 72 blocks. Each turns
  110 degrees out to its side but only 40 across its back, so from the side one fires, which halves it. They follow slowly: running across their aim helps, and any block is cover.
- **Damage**: 3.5 a bullet, 4 degrees of spread. Players take all of it, not half as from mobs. A whole burst at somebody who stands still in the open, on Normal (Hard half as much again), with both guns; for damage a second over time, divide by 10:

| From | No armor | Iron | Netherite |
|---|---|---|---|
| 23 blocks | 37 | 16 | 8 |
| 42 blocks | 10.5 | 4 | 2.6 |
| 61 blocks | 4.5 | 2.7 | 1.2 |

- Its bullets go past endermen, who don't mind, and can't hurt the dragon. End crystals stop them unharmed. Anything else is hit as by any bullet.

`dragon/DragonGuns` has all of it for both sides: `back` is where the dragon's renderer puts its back, so bullets leave from the barrels you see. `client/DragonGunView` has the model; `tools/gen_gunner_dragon.py` reads its boxes, paints the
texture and draws it on a dragon (`--preview dragon.png`).

## Outposts

In every land biome of the Overworld, as far apart and as often as Pillager Outposts (the same placement with a salt of its own, and away from villages too), but no part within 2,000 blocks of x 0, z 0. Sites mostly in water or
on ground that rises more than 14 blocks are passed over. `/locate structure gunner:outpost` finds them. Three kinds: a **radio** mast, a **checkpoint** across a road, and a supply **depot**.

Eight Doglins live there, one of them up a watchtower, and never despawn. By day more turn up, while fewer than 10 are within 40 blocks; those despawn as usual. Nothing else hostile spawns inside. What is in the crates:

| Crate | How many | Each has |
|---|---|---|
| Weapon Crate | 2 | a gun (`supplies/fine_gun`: mostly rifles and better shotguns, at least 60% left, 35% enchanted), 2 or 3 lots of ammunition, 2 to 4 of grenades, parts, carbon steel, lead, golden apples, armor, books of Gunner's enchantments, rarely netherite scrap |
| Sniper Crate, up the tower | 1 | 6 to 14 heavy rounds; a sniper rifle (15%), a hunting rifle (15%) or a part for one; 1 to 3 of spyglasses, more rounds, golden carrots, night vision, books |
| Ammunition Crate | 3 to 5 | 2 to 4 lots of ammunition, food, lead |

So an Outpost has 2.3 guns on average. Those already in a world keep what they have.

`world/OutpostLayout` is a pure function of kind and seed; `world/OutpostPiece` builds it, fills the ground under it and puts the garrison in, chunk by chunk.

## Grunt Waves

From a player's first gun on, a band of Doglins comes for them every 20 days of their own time in the Overworld. The clock stands still in the Nether and the End, offline, dead, in Creative, Spectator and Peaceful; a night slept through
counts as the time it skips. It is saved with the player, through death.

- **Warning**: 2 minutes before, a howl and a message, then barking from the side they will come from, closer and more often, with messages at 1 minute and 20 seconds. Sleep can't skip it.
- **How many**: 2, then one more each wave, at most 12. The first three waves have only pistols, revolvers, submachine guns and shotguns.
- **Together**: players within 64 blocks share one wave, the size of the furthest along plus 2 for each other player, and all their clocks start over.
- **Where from** (`wave/WaveSpots`): 28 to 52 blocks off on natural ground (`#gunner:wave_ground`), out of sight if nearer than 40. A player deep underground is attacked through dark caves, 16 to 40 blocks off, sooner ones that lead to
  them. Never in an unloaded chunk or on a built floor. With nowhere to come from (at sea, say) they look for a minute, then that wave passes by, and the next is no bigger.
- They track the player for 3 minutes, then stay where they are and don't despawn, until three more waves have come; so at most 36 are left over for each player.

## For other code

- `Shooting.fire(shooter, stack, hand, aim, spread, charge)` and `Shooting.fireAt(shooter, stack, target, inaccuracy)` fire one shot by any `LivingEntity`. They use no rounds, don't
  wear the gun and keep no time: the caller spaces shots by `gun.stats.interval()`. Players go through `shoot/Trigger`, which counts all of that.
- `GunItem.loaded(gun)` is a gun with a full magazine.
- `Arsenal.hasHadGun(player)`, `since(player)` and `anyoneHasHadGun(server)`: whether a gun was ever in that player's inventory, by any route. Saved, kept through death.
- Loot tables `gunner:supplies/gun` (a worn gun, empty), `gunner:supplies/fine_gun` (a better one) and `gunner:supplies/ammo` (some rounds) can be named in other loot tables. Tags: `#gunner:guns`, `#gunner:ammo`.
- `client/GunPoses`: every biped holding a gun in its main hand aims it. A model that moves its arms after `BipedEntityModel.setAngles` (zombies, illagers) has to call `GunPoses.apply` again at the end. `client/Holders` has the poses of those who are no bipeds: vex, allay and golems.
- `#gunner:headless` mobs can't be shot in the head.

## Looks and sounds

`tools/gen_gunner_models.py` makes the gun models (boxes, with the grip always in the same place, which the display transforms are worked out from) and their materials;
`--preview build/guns` draws each as the inventory, your own hands (aimed too, `<gun>_aimed.png`), other players and the ground show it. `tools/gunner_holders_sheet.py <dir>` draws pillager, vex, allay and golems with theirs, by the numbers in `client/Holders`. `tools/gen_gunner_textures.py` makes all flat textures,
and `tools/gen_gunner_armor.py` the armor's (`--preview armor.png` draws it worn).
`tools/gen_gunner_sounds.py` synthesizes every sound but the Doglins' and writes `sounds.json`; it needs GStreamer or oggenc, and the `.ogg` files are committed.

## Commands (op)

`/gunner rig range|sniper|shotgun|akimbo|silencer|enchants|recoil|grenades|aim|projectiles|endermen|armor|satchel|movement|makers|models|doglins|golems|allay|dragon|armed_<mob>` builds a place to try that ahead of you (it clears the way) and gives you what it takes; targets have 200 health and no armor.
`projectiles` has withers with and without their armor, an enderman, a breeze, shulkers, Projectile Protection and a perched dragon.
`armor` has four targets in nothing, a vest, SWAT Gear and a Bomb Suit, gives you all of it with guns, grenades and creepers, and puts a wither skeleton with an AK Rifle at the far end to shoot at you in Survival.
`movement` has a wall to lean out from behind with two targets hiding, on the left a tunnel to crawl into with one far beyond it, and on the right a pit to slide up to.
`golems` has an iron and a snow golem with empty hands and a villager to keep safe, `allay` an allay; both give you guns for them and husk eggs for them to shoot at.
`dragon` has one with its miniguns held still in the air, 30 blocks off: it shoots at a player in Survival, otherwise at the husk. `/kill @e[type=ender_dragon]` ends it.
`satchel` gives you three empty guns, a full satchel, an empty one and a few loose rounds.
`kit` gives every gun and ammunition. `numbers` prints what each of your shots did, and how far off. `hear <gun> <distance> [silenced]` has somebody that far ahead fire past you. `ore` takes you to lead.
`dragon` (without `rig`) takes you to the End in Survival, near the fountain, with a rifle put away in your inventory, and four end crystals if the dragon is dead: take the rifle in hand and the dragon gets its guns.
`doglin` puts one ahead of you, `outpost radio|checkpoint|depot` builds one ahead, `find outpost` takes you beside the nearest. `wave` says when your next is due;
`wave in <seconds>` sets that (150 or more for the whole warning), `wave now` and `wave size <n>` skip the warning.
`armed [forget]` shows whether you, and anyone, had a gun. `selftest`, `worldgen`.
