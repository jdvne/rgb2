# Paratech playtest, round 2 (Noah)

This covers everything from your round 1 notes plus the things you sent since. **Update to version 0.19.0 or later first**, or none of it will be there.

Make a **new normal creative world with cheats on, on Easy or harder** (not Superflat: the staircase goes 50 blocks down; not Peaceful: the monsters would vanish). For each test, stand on open, flat ground, run the commands one by one, and check that the statement is true. Setups are built in front of you and replace what's there.

Write what is off, or `Good`, after **Note:** under each test, then commit this file.

## 1. Materials

What changed:
- Blurite is lighter and thicker. Josh also asked for every ingot to look more like vanilla's; blurite is the same shape stood on end.

Check: Ingots look like vanilla ingots in their own colors; blurite is a lighter blue ingot stood on end, no longer thin; drone shell looks like spacecraft heat tiles.

Gives one of each main material.

```
/gamemode creative
/clear @s
/paratech kit
/give @s paratech:blurite_ingot
/give @s paratech:electronum_ingot
/give @s paratech:carbon_steel_ingot
/give @s paratech:balance_ingot
/give @s paratech:gateway_experiment
/give @s paratech:electronum_wire 16
```

**Note:Good**

## 2. Drones

What changed:
- Shell now looks like heat tiles. New variants: Drone Shell Ridge, Vented and Scorched Drone Shell, Drone Component Core and Conduit. All smelt into the same things as before.
- Components are sealed in shell on every side. Only the large drone's four knee joints show, as a hint.
- Shell takes 20 seconds with an unenchanted diamond pickaxe; components still take about one.
- The large drone is a feature now, and sunk to its rim with the dome showing.

Check: The large drone is sunk to its rim with the dome showing, both drones mix several kinds of tile, and the components are sealed inside; one shell takes 20 seconds with the diamond pickaxe.

Survival: builds a large and a small drone ahead and gives a diamond pickaxe.

```
/clear @s
/paratech rig drones
/gamemode survival
```

**Note:Good**

## 3. Alloy Furnace

What changed:
- A lava bucket fuels 16 smelts.
- The recipes are in REI, along with the Reconstitution Table's.

Check: A lava bucket makes 16 alloys in all, and REI shows the Alloy Furnace's recipes (press U over the furnace in your inventory).

Builds a running alloy furnace with ingredients; gives a furnace to look up.

```
/gamemode creative
/clear @s
/paratech rig alloy
/give @s paratech:alloy_furnace
```

**Note:Good**

## 4. Data tiers

What changed:
- A higher tier replaces the lower ones on the tool and works in lower-tier recipes.

Check: Recording the generator's T2 Perpetual Motion replaces T1 in the tooltip, and the flowing water then counts as already recorded.

Builds flowing water, a spawner, an invisible anomaly and a generator; gives two data tools.

```
/gamemode creative
/clear @s
/paratech rig data
```

**Note:Good**

## 5. Monster and Thaumaturgy data

What changed:
- New: T1 to T3 Monster data, from up to 32 blocks away, and T1 Thaumaturgy.

Check: From where you stand, the tool records T1 from the husk, T2 from the blaze and T3 from the wither, each replacing the last, and Thaumaturgy from the enchanting table and the brewing stand.

Builds three monsters that can't move, an enchanting table and a brewing stand.

```
/gamemode creative
/clear @s
/paratech rig monsters
```

**Note: The range at which anomalous data can be captured from mobs should only be 5 blocks. Mobs such as ghasts and wardens are meant to be difficult to capture.**

## 6. Perpetual Motion Generator

What changed:
- The generator's sides and top are animated.

Check: The Perpetual Motion Generator's wheel turns and its water moves.

Builds a generator beside a battery bank.

```
/gamemode creative
/clear @s
/paratech rig power
```

**Note:Good**

## 7. Electronum Wire

What changed:
- New: Electronum Wire, up to 500,000 RF a tick with no loss. The recipe makes 1.

Check: Wire joins up over and around the machines, and both machines fill from the bank at once.

Builds a full bank wired to two machines.

```
/gamemode creative
/clear @s
/paratech rig wire
```

**Note: The recipe should instead make 8.**

## 8. Spawner Generator

What changed:
- Touching blocks connect into one machine.

Check: Touching spawner generator blocks look like one machine, framed only around the outside; adding blocks in any direction keeps that true.

Builds a row of five beside a pig spawner.

```
/gamemode creative
/clear @s
/paratech rig spawner
```

**Note:Good**

## 9. Crafting Machine

What changed:
- Both machine screens are taller, so nothing overlaps. Unusable stock slots are gray; filtered ones show a faded item.

Check: No slots overlap; stock slots without a recipe cell are gray, and empty ones with a cell show their item faded.

Builds a running crafting machine.

```
/gamemode creative
/clear @s
/paratech rig crafting
```

**Note:Good**

## 10. Reconstitution Machine

What changed:
- The data tool slot is on its own on the left, away from the stock.

Check: The same on the Reconstitution Machine, and its data slot stands apart on the left.

Builds a running reconstitution machine.

```
/gamemode creative
/clear @s
/paratech rig machine
```

**Note:Good**

## 11. Containers

What changed:
- Containers show their item on all four sides, and the catalog changes once a second.

Check: Each container shows its item on its sides; the catalog changes item once a second.

Builds one of each container, with items in them.

```
/gamemode creative
/clear @s
/paratech rig storage
```

**Note:Good**

## 12. Item tubes

What changed:
- Items are drawn moving through the tubes. The Opaque Item Tube crafts 1:1 both ways.

Check: Items can be seen moving through the tubes to where they end up; opaque tubes in the line hide them, and one tube crafts into the other.

Builds a sorting line and gives opaque tubes.

```
/gamemode creative
/clear @s
/paratech rig tubes
/give @s paratech:opaque_item_tube 16
```

**Note:Good**

## 13. Gateway Experiment

What changed:
- New: the Gateway Experiment. Use it to teleport; it stores exactly one teleport's power. Any wood works, as long as the logs and the sapling match.

Check: The gateway looks like a wooden druid's sigil with wires, its description is red, and using it drops you somewhere random in the same chunk.

Builds a charged gateway beside a bank; gives one to read. Creative, so you survive.

```
/gamemode creative
/clear @s
/paratech rig gateway
/give @s paratech:gateway_experiment
```

**Note: The invisible output entity is supposed to give T2 Spatial data when the Anomalous Data Tool is used on it.**

## 14. Paraspatial Staircase

What changed:
- The entrance is rebuilt as an industrial shed.

Check: The entrance looks like an industrial shed: hazard stripes, copper, vents and a dim warning light. The stairs still never end.

Builds a staircase with its door facing you.

```
/gamemode creative
/clear @s
/paratech rig staircase
```

**Note: Remove the hazard concrete and replace the copper blocks with a more gray and neutral material.**

## 15. Staircase with two players

What changed:
- Only one player at a time can be inside the structure's bounds while the anomaly is intact.

Check: With two players: while one is inside, the other is put back outside; once the first leaves, or breaks a wall beside the anomaly, the other can go in. Skip this if you are alone.

**Note:**

## 16. Basalt obelisk

What changed:
- New: a basalt obelisk with walkways, after SCP-9429. You can't see it until you are within 10 blocks or have stared at it for 3 seconds, and you forget it past 48 blocks.

Check: Walk 50 blocks away and look back: the obelisk is gone, with only its shadow left. Staring at the spot for 3 seconds, or walking up, brings it back; the walkway leads to the roof.

Builds an obelisk ahead. Needs a 25 by 25 area.

```
/gamemode creative
/clear @s
/paratech rig obelisk
```

**Note: The structure has a problem where you can stare at it for 3 seconds while it's out of range causing it to appear and then disappear immediately. The 3 second staring mechanic should be disabled when outside the range of the structure. Additionally, the message produced when leaving the range of the structure needs to have a period at the end.**

## 17. A large drone in the wild

Check: A naturally generated large drone is sunk into the ground with its dome showing, and fits the terrain.

Takes you to the nearest one (it can take a few seconds).

```
/gamemode creative
/paratech find large_drone
```

**Note:Good**

## 18. Drone scrap in the wild

What changed:
- Scrap is made of Deepslate Embedded Drone Shell and Component.

Check: Drone scrap is made of Deepslate Embedded blocks and blends into the deepslate.

Takes you to the nearest scrap, at the bottom of the world.

```
/gamemode creative
/paratech find scrap
```

**Note:Good**

## 19. An obelisk in the wild

Check: A naturally generated obelisk leaves a square clearing you would walk past, and its walkway can be reached from the ground.

Takes you about 40 blocks from the nearest one, where you haven't noticed it.

```
/gamemode creative
/paratech find obelisk
```

**Note: The basalt obelisk should be an extremely rare structure and should only spawn within forest variants.**

## 20. End Gateway data

What changed:
- New: End Gateways as a second source of T1 Spatial.

Check: An End Gateway records T1 Spatial.

Puts an End Gateway ahead of you; don't walk into it.

```
/gamemode creative
/clear @s
/give @s paratech:anomalous_data_tool
/execute rotated ~ 0 run setblock ^ ^1 ^3 minecraft:end_gateway
```

**Note:Good**

## 21. Null data

What changed:
- New: T1 Null, from the void.

Check: Sneaking and using the tool while looking straight down into the void records T1 Null.

Takes you to a block at the edge of the void in the End, looking down, with a data tool. This leaves you in the End, so it comes last.

```
/gamemode creative
/clear @s
/give @s paratech:anomalous_data_tool
/execute in minecraft:the_end run setblock 300 79 0 minecraft:barrier
/execute in minecraft:the_end run tp @s 301.2 80 0.5 0 90
```

**Note:Good**

## Tutorials

Press **H** in game. New or changed for Paratech: Scrantonum, Anomalous data (monsters), Power (wire), Containers and tubes, The Gateway Experiment, The endless staircase, Something in the woods. Are they clear?

**Note: The tutorial for Scrantonum should put the player in survival so that they can actually mine the pieces. I've noticed this issue is also present in Rubies' lithium tutorial. Otherwise, the tutorials are fine.**

## Questions for you

1. The Gateway Experiment's description says it is useful for data collection. Should the invisible entity it leaves behind hold data? If so, which kind and tier? Right now it only sits there for 10 minutes.
2. Electronum Wire makes 1 per craft, as drawn. Is that intended? A 10-block run costs 20 electronum and 10 carbon steel.
3. Is the obelisk what you had in mind? It has no loot and no data yet.
4. Monster data can be recorded from up to 32 blocks away, so ghasts and wardens are practical. Too far?

**Answers: #1 was addressed in an earlier note. #2 was addressed in an earlier note. #3: Yes. Loot/data will be implemented later when it will have a use. For now, it's just a mysterious structure. #4 was addressed in an earlier note.**
