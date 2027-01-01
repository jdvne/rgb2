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
  digs nor hits, whatever Fire is bound to. Right click is the scope's only with a sniper rifle in hand; otherwise it opens doors and raises shields as ever.
- **Hits are worked out at once** on the server, by where the shooter looks. Bullets go through what has no collision (grass, cobwebs, water) and stop at
  anything else, glass too. They break nothing. A shield stops them, PvP rules hold, and the moment of safety after a hit doesn't apply, so fast fire counts.
- **Shotguns** have a pattern: one pellet in the middle, the rest in rings. All that hit one target are one blow, against armor too.
- **Holding the trigger** opens the spread of automatic guns, by more the longer.
- **Sniper rifle**, after Team Fortress 2's: unscoped it does 8 and hits no heads. Scoped it charges (starting after a second, full 2.2 seconds later) to 3 times that, and
  a hit to the head does 3 times more: 24 at once, 72 charged. A shot within 0.2 seconds of raising the scope is no headshot. Walking is 70% slower. Any shot starts the charge over, and the scope stays up.
- **Light machine gun** in hand: 15% slower walking.
- **A pair**: a pistol, revolver or judge shotgun in each hand (the same or not; F moves one to the other hand) take turns, so twice as fast, with twice the spread; reloading both takes 1.6 times as long.
- **Hit sound**, for the shooter alone: the harder the hit, the deeper, from 1.6 times its pitch at 1 damage to 0.6 at 24. A headshot has a sound of its own, a crack and a bell. A mark
  at the crosshair: white, red for a headshot, larger and red for a kill.
- **A silencer** goes on any gun in a crafting grid, and comes off when the gun is crafted by itself. Silenced, a gun is heard 12 blocks off, has no flash, and doesn't
  wake sculk. Otherwise a gun is heard as far as the table says, beyond 45% of that as a dull thud.
- **Fairness**: a target is where the shooter saw it, 3 ticks ago plus their ping, at most 8 (`shoot/Rewind`).

## Ammunition and grenades

All crafted, shapeless: **pistol rounds** (12) of lead bullets, gunpowder and casings; **rifle rounds** (12) with a second casing; **heavy rounds** (6) with a second of bullets and casings;
**shotgun shells** (8) of 3 lead nuggets, gunpowder, paper and casings.

A **frag grenade** bounces and goes off after 2.5 seconds: 22 damage in the middle, none from 6 blocks. An **impact grenade** goes off where it lands: 14, and 4 blocks.
Walls shelter from both. They harm only the living: no block, frame, armor stand or item.

## Enchantments

From the table, books and villagers. Vanilla's **Power** (8% damage a level), **Piercing** (one more target a level, each taking 80% of the one before), **Unbreaking** and **Mending**, and:

| Enchantment | Levels | |
|---|---|---|
| Bottomless Clip | 1 | No reloading: each shot takes its round from the inventory. Not with Mending. |
| Shattering | 4 | Ignores 15% of armor a level. |
| Heavy Recoil | 3 | A shot pushes the shooter back. Fast guns fired downward lift you; no push goes past 0.7 blocks a tick, and a fall it stops doesn't hurt. |

## For other code

- `Shooting.fire(shooter, stack, hand, aim, spread, charge)` and `Shooting.fireAt(shooter, stack, target, inaccuracy)` fire one shot by any `LivingEntity`. They use no rounds, don't
  wear the gun and keep no time: the caller spaces shots by `gun.stats.interval()`. Players go through `shoot/Trigger`, which counts all of that.
- `GunItem.loaded(gun)` is a gun with a full magazine.
- `Arsenal.hasHadGun(player)`, `since(player)` and `anyoneHasHadGun(server)`: whether a gun was ever in that player's inventory, by any route. Saved, kept through death.
- Loot tables `gunner:supplies/gun` (a worn gun, empty) and `gunner:supplies/ammo` (some rounds) can be named in other loot tables. Tags: `#gunner:guns`, `#gunner:ammo`.
- `client/GunPoses`: every biped holding a gun in its main hand aims it. A model that moves its arms after `BipedEntityModel.setAngles` (zombies, illagers) has to call `GunPoses.apply` again at the end.
- `#gunner:headless` mobs can't be shot in the head.

## Looks and sounds

`tools/gen_gunner_models.py` makes the gun models (boxes, with the grip always in the same place, which the display transforms are worked out from) and their materials;
`--preview build/guns` draws each as the inventory, your own hands, other players and the ground show it. `tools/gen_gunner_textures.py` makes all flat textures.
`tools/gen_gunner_sounds.py` synthesizes every sound and writes `sounds.json`; it needs GStreamer or oggenc, and the `.ogg` files are committed.

## Commands (op)

`/gunner rig range|sniper|shotgun|akimbo|silencer|enchants|recoil|grenades|makers|models` builds a place to try that ahead of you (it clears the way) and gives you what it takes; targets have 200 health and no armor.
`kit` gives every gun and ammunition. `numbers` prints what each of your shots did, and how far off. `hear <gun> <distance> [silenced]` has somebody that far ahead fire past you. `ore` takes you to lead.
`armed [forget]` shows whether you, and anyone, had a gun. `selftest`, `worldgen`.
