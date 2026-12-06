# Eat Everything

Meat from mobs that never fed anyone. Started with the foods split out of Rubies (then called DevineMod).

| Food | Hunger | From |
|---|---|---|
| Raw Squid | 1 | Squid drop 1 to 3 |
| Calamari | 5 | Cook raw squid (furnace, smoker, campfire) |
| Raw Parrot | 3, 30% chance of Hunger | Parrots drop 1 |
| Cooked Parrot | 6 | Cook raw parrot |

- Items: `ModFoods` (its own creative tab, plus the vanilla Food & Drinks tab). Mob drops are added to the vanilla loot
  tables in `ModFoods.register`.
- `/eateverything pen`: squid, parrots, a smoker and a campfire in front of you. `/eateverything selftest` runs in
  `./dev smoke` (`EAT_SELFTEST`).
- Tutorial: `synergies/syn_eateverything_tryitout`.
