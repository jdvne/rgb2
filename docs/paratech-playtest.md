# Paratech playtest (Noah)

Make a **new normal creative world with cheats on** (not Superflat: the staircase goes 50 blocks down). For each test, stand on open, flat ground, run the commands one by one, and check that the statement is true. Setups are built in front of you and replace what's there. Note the number and what was off.

Also press **H** in game for the Paratech tutorials: are they clear?

## 1. Materials

Every item and block in the Paratech tab has fitting art: scrantonum gray-yellow with a red tinge, electronum bright yellow, blurite a blue upright ingot, balance a white cube.

```
/gamemode creative
/clear @s
/paratech kit
```

## 2. Drones

The large drone reads as a dead jellyfish robot on four claw legs, the small one as a little three-armed version; shell mines slowly, components faster, both only with diamond.

```
/clear @s
/paratech rig drones
/gamemode survival
```

## 3. Alloy

The alloy furnace takes only lava as fuel, glows while working and makes electronum; its screen shows progress and heat.

```
/gamemode creative
/clear @s
/paratech rig alloy
```

## 4. Capture

Holding the data tool outlines the four anomalies in green; capturing one turns its outline gray and names it in the tooltip; the second tool can copy the first.

Sneak and use to capture. Tool to copy from goes in the off hand.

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

```
/gamemode creative
/clear @s
/paratech rig power
```

## 7. Spawner gen

Four of the five spawner generator blocks light up and fill the bank fast; the fifth stays dark and says it isn't in a spawner's space.

```
/gamemode creative
/clear @s
/paratech rig spawner
/paratech ff 10
```

## 8. Crafting

The crafting machine turns planks into sticks by tube; setting a different recipe in its screen is easy to work out and works.

```
/gamemode creative
/clear @s
/paratech rig crafting
```

## 9. Recon machine

The reconstitution machine makes spawner generators while its data tool is in place and stops without it.

```
/gamemode creative
/clear @s
/paratech rig machine
```

## 10. Storage

The containers show right counts; catalog slots are set by hand, stay set when empty (faded) and can be cleared; left, right and shift clicks feel natural.

```
/gamemode creative
/clear @s
/paratech rig storage
```

## 11. Tubes

Tubes connect by themselves, the clicked end switches between putting in and taking out and looks different, and only iron goes down the filtered branch.

```
/gamemode creative
/clear @s
/paratech rig tubes
```

## 12. Staircase

Walking down the staircase never ends and the jump back up can't be seen or felt.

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
