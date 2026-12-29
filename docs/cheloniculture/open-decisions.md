# Open decisions

Features that can't be built until the group weighs in. Reply with the answer codes, for example `1B, 2A, 3C`.

"Today" means v0.10.0: genes (with the 5% slot mutation), egg laying, climate machines, nests and ruins, fighters, mining
and the dimension rule are all in. Nothing below reopens those.

**Decided since the last round:** Nether and End rules (old #5) went with B and extended it: nurseries, tanks and
incubators each recreate one dimension, and Nether and End turtles only grow, live and hatch in their own (see
"Dimensions" in [../cheloniculture.md](../cheloniculture.md)). Neutral now fights back when hit and holds a grudge, like a
wolf (old #6, first half).

| # | Decision | Recommended |
|---|---|---|
| 1 | Other ways to get turtle types | B: finding them |
| 2 | Type mutations | B: a few, as shortcuts |
| 3 | Machines and mutation speed | B: a separate mutation item |
| 4 | Harmful turtle types | A: none |
| 5 | Storage turtle placement | (open, Noah's question) |
| 6 | World behavior | B: rideable giant |
| 7 | Size effects | B: bigger takes more tank room |
| 8 | What Tide Pearls buy | B: upgrades and utility |

## 1. Other ways to get turtle types

**Today:** breeding is the main route. Nests and ruins give **nest eggs** with two wild parents (Overworld types only,
capped by generation), so finding is partly in. Spawn eggs have no recipe.

- **A. Breeding only.** The tree stays the whole game. Nothing to build.
- **B. Find them.** A few early or middle types appear in fitting places (a Sand turtle at a desert temple, a Nether type
  in a fortress). Rewards exploring and gives a second starting point.
- **C. Make them.** Feed rare items to change a turtle's type, or use a "gene splicer" machine to move type or genes
  between turtles. Most control, most work, and easiest to skip the tree with.

**Recommendation:** B, limited to types whose drop you could already get at that place. Leave a splicer for later, and
for genes only.

**Question:** Should there be another route to a type: A, B or C? If B or C, which types, and where or with what?

## 2. Type mutations

**Today:** the code supports "parent type X sometimes produces Y", but the list is empty. Every new type needs a specific
pair.

- **A. None.** The diagram is exactly the game.
- **B. A few shortcuts.** Small chances (around 0.5% to 1%) for types that already have a recipe, such as Stone
  sometimes producing Ore. A lucky break, never required.
- **C. Mutation-only types.** New types you can only get by luck. Needs new boxes in your diagram.

**Recommendation:** B. It adds surprise without making progress depend on luck.

**Question:** A, B or C? If B or C, list the "from → to" pairs you want.

## 3. Machine modifiers and mutations

**Today:** Gene Catalyst and Genetic Stabilizer change **inheritance only** (your earlier ruling). The code has a
mutation multiplier, but nothing sets it, and the tank and incubator both run at normal rates.

- **A. Nothing changes mutation odds.** Simplest. Rare crosses stay rare (Pegasus is 1%).
- **B. A separate mutation item or machine part.** Current potions stay as they are. The new one raises odds, capped at
  2×, one use per clutch.
- **C. Environment sets the rate.** The matching biome in a climate machine gives a bonus (for example 1.5×), with no
  new item.

**Recommendation:** B, capped at 2×, with a real cost. It keeps your ruling intact.

Two things to settle with it:

- **What does it speed up?** Suggested: cross chances, type mutations and the gene-slot mutation together.
  A split (types only, or genes only) is also possible.
- **Limits:** a pair whose crosses already total 100% (the Black / White / Rainbow pairs, Chaos × Order) gains nothing.

**Question:** A, B or C? What is the maximum multiplier, and may it affect new types, genes or both?

## 4. Harmful turtle types

**Today:** no type is marked harmful. The scanner can show ☠ on a type, but nothing uses it. Some types already attack
players (Hostile, Monster, Creeper and so on), and your gene notes include bad genes.

- **A. No harmful types.** Behavior and genes provide the risk.
- **B. Mark the attacking types ☠.** A warning label only; no gameplay change.
- **C. Add dud types.** Unwanted results of a cross (a rotten or sickly turtle) that you have to release. Needs names and
  parents from you.

**Recommendation:** A. Bad genes already give breeders something to weed out. B is a cheap add if you want the warning.

**Question:** A, B or C?

## 5. Storage turtle placement

**Today:** the Storage turtle is a walking 54-slot chest (sneak + empty hand opens it), and the Large Storage and
Warehouse turtles work the same way (the Barrel holds 64 stacks of one item). How it should be put down,
picked up and carried around (with its items) is undecided.

**Question:** how should players place and move a Storage turtle?

## 6. Behavior (B): World

**Today:** every other B type has a built behavior, Neutral included (it fights back when hit). The World turtle is 30
times a turtle and otherwise ordinary.

- **A. Leave it passive.** A trophy.
- **B. A rideable giant.** A payoff for finishing the tree.
- **C. A passive aura or producer** (nearby crops or turtles grow faster, or it slowly drops random resources).

**Recommendation:** B.

**Question:** What should World do?

## 7. Size (S) effects

**Today:** size changes the body and hitbox only, not health, speed, damage or drops. Values were picked for you: Small
×0.5, Employed ×1.35, Ancient ×1.8, Large ×2.0, Chaos and Order ×1.6, World ×30. Tanks count
every adult the same, and machines draw big turtles at most ×1.5.

- **A. Cosmetic only.** Keep as is.
- **B. Bigger takes more tank room.** A ×2 turtle uses more of the tank's capacity; Small uses less.
- **C. Size drives stats.** Bigger means more health and drops but slower. Overlaps with your genes and per-type limits.

**Recommendation:** B. Size then matters in farm design without adding a second stat system.

**Question:** A, B or C? Are the sizes right, and should Employed be bigger or smaller than normal?

## 8. What Tide Pearls buy

**Today:** releasing a bred turtle of generation 2 or higher (by hand or tide gate) gives **one** Pearl, whatever its
tier, plus XP that does rise with tier. The only use is the Tide Gate (4 Pearls). The climate upgrades may add Pearls to
their recipes.

- **A. Upgrades and utility.** Only crafting costs: climate upgrades, bigger machines, better tubes. Runs out once you've
  built everything.
- **B. A plus repeatable spending.** Also consumables you keep wanting: the mutation item from #3, biome samples, potion
  or fuel substitutes.
- **C. Trading.** A shop or villager-style trader that sells rare items, including turtle eggs. Most work.

**Recommendation:** B. Pearls stay useful, and releasing unwanted turtles stays worthwhile.

**Question:** A, B or C? Should higher-generation turtles give more than one Pearl?
