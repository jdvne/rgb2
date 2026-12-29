# Paratech playtest, round 3 (Noah)

This covers the fixes for your round 2 notes, plus the staircase for several players, which nobody has tested yet. **Play it in the Snapshot instance, on snapshot 64 or later** (the playtest panel shows the number), or none of it will be there. To set that instance up once: Prism, **Add Instance → Import**, `https://raw.githubusercontent.com/jdvne/rgb2/pack-snapshot/Rubies-Guns-Briars-and-Bamboos-Snapshot.zip`. It updates itself every time you press Play.

Make a **new normal creative world with cheats on, on Easy or harder** (not Superflat: the staircase goes 50 blocks down; not Peaceful: the monsters would vanish). An old world keeps the staircases and obelisks it already has. For each test, stand on open, flat ground, run the commands one by one, and check that the statement is true. Setups are built in front of you and replace what's there. `/clear @s` says "No items were found" if your inventory is already empty; that's fine.

Write what is off, or `Good`, after **Note:** under each test, then commit this file.

## 1. Monster data range

What changed:
- Monsters can be recorded from 5 blocks away at most, instead of 32, and are outlined only once they are that close. The distance is from your eyes to the monster's hitbox.

Check: From where you start, no monster is outlined and the tool records none. Walk up: each is outlined, and can be recorded, once you are within 5 blocks of it.

Builds a husk, a blaze and a wither that can't move, about 9 blocks ahead, and gives a data tool. Sneak and use the tool to record.

```
/gamemode creative
/clear @s
/paratech rig monsters
```

**Note:**

## 2. Electronum Wire recipe

What changed:
- One craft makes 8, instead of 1.

Check: An Electronum Ingot, a Carbon Steel Ingot and an Electronum Ingot in a row make 8 Electronum Wire.

Gives the ingots and a crafting table.

```
/gamemode creative
/clear @s
/give @s minecraft:crafting_table
/give @s paratech:electronum_ingot 2
/give @s paratech:carbon_steel_ingot 1
```

**Note:**

## 3. T2 Spatial data

What changed:
- The invisible entity the Gateway Experiment leaves gives T2 Spatial data, from up to 5 blocks away. The tool outlines it from about 12 blocks, like other anomalies.
- It is still invisible, can't be hit or bumped into, and is gone after 10 minutes.

Check: Holding the data tool outlines something just above the gateway, and sneaking and using the tool on it records T2 Spatial. Without the tool in hand there is nothing to see, hit or bump into.

Builds a charged gateway beside a bank, with one of these entities already above it, and gives a data tool.

```
/gamemode creative
/clear @s
/paratech rig gateway
```

**Note:**

## 4. T2 Spatial data where you come out

Check: Use the gateway, then sneak and use the tool right as you arrive: it records T2 Spatial, even inside solid rock.

The same setup with a blank data tool. Use the gateway without sneaking. Creative, so you survive; if you come out in midair you start falling, so be quick or fly back up to the outline.

```
/gamemode creative
/clear @s
/paratech rig gateway
```

**Note:**

## 5. Staircase entrance

What changed:
- The hazard concrete is gone. The copper is now polished andesite, smooth stone and chiseled stone bricks; the walls are gray concrete and deepslate.
- The lightning rod and the copper warning light were copper too, so they are now iron bars and an ordinary lantern, which is brighter.
- Nothing below the entrance changed.

Check: The entrance is all neutral grays, with no hazard stripes and no copper. The stairs still never end.

Builds a staircase with its door facing you.

```
/gamemode creative
/clear @s
/paratech rig staircase
```

**Note:**

## 6. Staircase with two players

What changed:
- Any number of players can be inside. Nobody is put back outside.
- The anomaly still lifts each player on their own, but you see each other as if the stairs really went on.

Check: Walk down together, a few steps apart, for several turns. Neither of you vanishes, jumps or glides through a floor. Skip this if you are alone.

Builds a staircase with its door facing you. Only one of you runs this.

```
/gamemode creative
/clear @s
/paratech rig staircase
```

**Note:**

## 7. Staring at the obelisk

What changed:
- Staring does nothing from more than 48 blocks away, the distance at which you forget it. Before, it appeared and vanished at once.
- The message when you leave its range ends with a period.

Check: Walk up to the obelisk, then more than 48 blocks away from it: it vanishes, and the message ends with a period. Staring at the spot from there does nothing, however long. From about 45 blocks, 3 seconds of staring bring it back, and it stays.

Builds an obelisk ahead. Needs a 25 by 25 area.

```
/gamemode creative
/clear @s
/paratech rig obelisk
```

**Note:**

## 8. Obelisk rarity

What changed:
- Obelisks spawn only in forests, flower forests, birch forests, old growth birch forests, dark forests and pale gardens. No more taigas.
- They are far rarer: about one per 12,000 by 12,000 blocks, in the three worlds we measured. Woodland mansions came out at about one per 9,000 by 9,000.

Check: The nearest obelisk is in a forest, usually thousands of blocks away.

Takes you about 40 blocks from the nearest one, where you haven't noticed it. The game may pause for a few seconds while it makes the land there.

```
/gamemode creative
/paratech find obelisk
```

**Note:**

## 9. Scrantonum tutorial

What changed:
- Tutorials can now put you in survival, and this one does.

Check: You are in survival, and the pieces you mine drop. Leaving gives you back creative and the diamond block.

Starts the tutorial; the last command, for when you are done, leaves it.

```
/gamemode creative
/clear @s
/give @s minecraft:diamond_block
/tryitout run paratech:scrantonum 1
/tryitout leave
```

**Note:**

## 10. Rubies' lithium tutorial

What changed:
- The same, for the lithium ore.

Check: You are in survival, and the ore drops Raw Lithium. Dying in there also gives you back creative and the diamond block, at your spawn point.

Starts the tutorial; the last command, for when you are done, kills you.

```
/gamemode creative
/clear @s
/give @s minecraft:diamond_block
/tryitout run rubies:materials 1
/kill @s
```

**Note:**

## 11. The other tutorials with that problem

What changed:
- Three more asked you to mine or harvest something that creative doesn't drop, so they are in survival too: Paratech's battery bank, the ruby patch, and Eat Everything's coleslaw garden.

Check: In each, you are in survival: the battery bank drops with its charge when mined with the pickaxe, the ruby ore drops Raw Ruby, and the ripe mustard and cabbage drop their harvest.

Starts each in turn. Wait a few seconds between them; the last command leaves.

```
/gamemode creative
/tryitout run paratech:power 1
/tryitout run rubies:rubies 1
/tryitout run eateverything:coleslaw 1
/tryitout leave
```

**Note:**

## Questions for you

1. Is about one obelisk per 12,000 by 12,000 blocks rare enough, or too rare?
2. We left groves (snowy slopes) and windswept forests out of the obelisk's biomes. Should either count as a forest variant?
3. Is an ordinary lantern at the staircase entrance fine, or should the light be dimmer, or gone?
4. The gateway often leaves its entity in midair or inside rock, so the easiest time to record it is as you arrive. Is that what you want?

**Answers:**
