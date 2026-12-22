# Paratech playtest (Noah)

Make a **new normal creative world with cheats on** (not Superflat: the staircase goes 50 blocks down). For each test, stand on open, flat ground, run the commands one by one, and check that the statement is true. Setups are built in front of you and replace what's there. Note the number and what was off.

Also press **H** in game for the Paratech tutorials: are they clear?

## 1. Materials

Every item and block in the Paratech tab has fitting art: scrantonum gray-yellow with a red tinge, electronum bright yellow, blurite a blue upright ingot, balance a white cube.

Note: Blurite texture should be a little bit lighter of a blue and not be as thin of a bar.
```
/gamemode creative
/clear @s
/paratech kit
```

## 2. Drones

The large drone reads as a dead jellyfish robot on four claw legs, the small one as a little three-armed version; shell mines slowly, components faster, both only with diamond.

Note: The drone shell and drone component blocks should have different variants in order to make the drone features themselves look better. The base shell textures should like like heat-resistant tiles on spacecraft. Every variant should have the same conversions into ingots/nuggets. The variants of drone shell and drone component blocks which compose the Drone Scrap feature should be called "Deepslate Embedded..." and should have deepslate edges in their textures.
Note: For both the Dead Large Drone and the Dead Small Drone, the bulk of drone component blocks should be fully encased by the shell blocks, such that a player will need to spend time to crack them open. The shell blocks need to take longer to mine, they should take 20 seconds to mine with a diamond pickaxe.
Note: The Dead Large Drone should be a feature and not a structure.
Note: The Dead Large Drone should be sunken into the ground a bit more. The main dome of the feature should still be visible.
```
/clear @s
/paratech rig drones
/gamemode survival
```

## 3. Alloy

The alloy furnace takes only lava as fuel, glows while working and makes electronum; its screen shows progress and heat.

Note: Lava buckets should only fuel a total of 16 alloy smelts.
Note: The alloy furnace recipes need to be put in REI.
```
/gamemode creative
/clear @s
/paratech rig alloy
```

## 4. Capture

Holding the data tool outlines the four anomalies in green; capturing one turns its outline gray and names it in the tooltip; the second tool can copy the first.

Sneak and use to capture. Tool to copy from goes in the off hand.

Note: Higher tiers of data should trump lower tiers of data and the tool should not display the lower tiers in addition to the higher ones. Higher tiers of data can be used for lower tiers of crafting.

```
/gamemode creative
/clear @s
/paratech rig data
```

## 5. Table

The table's 5x5-looking layout (3x3 grid, four outer corners, data slot on the left) is clear; taking the generator uses the ingredients, returns empty buckets and keeps the data tool.

```
/gamemode creative
/clear @s
/paratech rig table
```

## 6. Motion

The generator fills the bank at 10 RF a tick; the bank drains one battery and charges the other; breaking the bank keeps its charge.

Note: All perpetual motion generators should have basic animated textures.
```
/gamemode creative
/clear @s
/paratech rig power
```

## 7. Spawner gen

Four of the five spawner generator blocks light up and fill the bank fast; the fifth stays dark and says it isn't in a spawner's space.

Note: The textures of the spawner generator blocks should connect to imply that it is a multiblock.
```
/gamemode creative
/clear @s
/paratech rig spawner
/paratech ff 10
```

## 8. Crafting

The crafting machine turns planks into sticks by tube; setting a different recipe in its screen is easy to work out and works.

Note: The UI for both the crafting machine and reconstitution machine needs to be vertically longer so that all slots can be seen properly.
Note: The UI for the stock of both the crafting machine and reconstitution machine should display what filters it's currently using. Unusable slots should be greyed out while filtered slots should have a faded version of the item in the slot to designate what goes in the slot.
```
/gamemode creative
/clear @s
/paratech rig crafting
```

## 9. Recon machine

The reconstitution machine makes spawner generators while its data tool is in place and stops without it.

Note: The reconstitution machine's data tool slot should be separate from the stock since the slot doesn't use up the item within it.
```
/gamemode creative
/clear @s
/paratech rig machine
```

## 10. Storage

The containers show right counts; catalog slots are set by hand, stay set when empty (faded) and can be cleared; left, right and shift clicks feel natural.

Note: Each container should visibly display the item which it carries. For the catalog container, it should scroll through each of the items it contains on a one second timer per item.
```
/gamemode creative
/clear @s
/paratech rig storage
```

## 11. Tubes

Tubes connect by themselves, the clicked end switches between putting in and taking out and looks different, and only iron goes down the filtered branch.

Note: Item tubes should have a visual animation for the items that they move. There should also be an opaque version which can be crafted 1:1 with a regular item tube, which can also be crafted back into the standard version.
```
/gamemode creative
/clear @s
/paratech rig tubes
```

## 12. Staircase

Walking down the staircase never ends and the jump back up can't be seen or felt.

Note: The entrance should look more industrial.
Note: While the anomaly is intact, (the invisible teleporting blocks are there) if a player enters the bounding box of the paraspatial stairs structure, other players should not be able to enter it.

```
/clear @s
/paratech rig staircase
/difficulty peaceful
/gamemode survival
```

## 13. Staircase end

Breaking a wall beside the anomaly (outlined while you hold the data tool) makes it vanish, and the stairs end at an empty landing.

```
/give @s iron_pickaxe
/give @s paratech:anomalous_data_tool
```

## 14. Find large

A naturally generated large drone sits well on its ground.

```
/gamemode creative
/paratech find large_drone
```

## 15. Find small

A small drone is found underground, buried or on a cave floor.

```
/gamemode spectator
/paratech find small_drone
```

## 16. Find staircase

A naturally generated staircase hut looks right in its surroundings, its door can be reached, and the inside is completely dark.

```
/gamemode creative
/paratech find staircase
```

Note: There should be a new structure that is a basalt obelisk with walkways that has anti-memetic properties similar to SCP-9429.
