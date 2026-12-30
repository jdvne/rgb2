# Try It Out

In-game tutorials for the pack, for any player, no cheats needed. Press **H** for the menu (Controls > Try It Out) or run
`/tryitout`; **J** goes to the next step.

- The menu lists every installed tutorial, grouped by the mod(s) it covers. Each has a summary and a few **steps**:
  - **text**: explanation only.
  - **scene** (*Build it*): wipes your own plot in the **sandbox** dimension, takes you there and builds a working example
    (machines placed and stocked, turtles spawned) plus a kit of items.
  - **action** (*Do it*): changes the scene that is up (fast-forward, add turtles, upgrade for me). Grayed out until its scene is built.
- The sandbox (`tryitout:sandbox`) is a flat, always-noon dimension. Nothing is pre-generated or shipped as a world: each
  plot is built on demand. Every player has a plot 512 blocks from the next.
- Inside, everyone is in creative, except in scenes marked `.survival()`, where the point is to mine or harvest something. Going in saves your position, game mode, inventory, ender chest, XP, health, hunger and
  effects; **Leave sandbox** (or `/tryitout leave`, a portal, dying, any way out) puts all of it back, so nothing made in the
  sandbox can be carried out. Anything pushed through a portal out of the sandbox is deleted.
- Survival players can't step in while falling, burning or just hurt (it would reset the danger). Builds and actions have a
  2 second cooldown, since scenes rebuild a big box and some actions fast-forward minutes.
- Not sealed: advancements and recipe unlocks earned inside stay earned.
- The top-right guide shows the current step and what **J** does next (read, build or do).
- Steps have check boxes in the menu (click to tick or untick; a tutorial's box in the list does all its steps). **J** ticks
  the step it moves past. Ticks are kept per computer in `config/tryitout/progress.json`.
- Writing step text: a short title saying what to do, one line on what was built, then numbered actions (`\n1. ...`),
  most useful information first. Prefer a few steps that each do something over long explanation-only ones.

## Adding tutorials for a mod

Each mod carries its own tutorials in a `tutorial/` package and hands them to Try It Out through a Fabric custom
entrypoint, so the mod still runs without Try It Out:

1. `build.gradle`: `dependencies { compileOnly project(path: ':tryitout', configuration: 'namedElements') }`.
2. `fabric.mod.json`: `"entrypoints": { "tryitout": ["org.devines.mymod.tutorial.MyModTutorials"] }` and
   `"suggests": { "tryitout": "*" }` (not `depends`).
3. `MyModTutorials implements TutorialProvider`. Try It Out calls every `"tryitout"` entrypoint once, on both sides, after
   all mods have initialized, and only if Try It Out and the declaring mod are both enabled. Nothing outside `tutorial/`
   may reference a Try It Out class.

```java
@Override
public void registerTutorials() {
	Tutorial.builder(Identifier.of("mymod", "widgets"))
		.icon(() -> MyItems.WIDGET)
		.scene("build", s -> { s.set(0, 0, 3, MyBlocks.WIDGET); s.give(MyItems.WRENCH, 1); })
		.expect("the widget is there", s -> s.blockEntity(0, 0, 3, WidgetBlockEntity.class) != null)
		.action("finish", s -> s.blockEntity(0, 0, 3, WidgetBlockEntity.class).finish())
		.text("why")
		.register();
}
```

- `Scene` coordinates are relative to the plot's middle at ground level; the player stands at (0, 0, -8) looking south (+z),
  so +x is on their left. Stay within 24 blocks sideways and 28 up. Helpers: `set`, `fill`, `blockEntity`, `spawn` / `adopt`,
  `entities`, `give`, `view` (where the player stands and looks), `say`.
- `.survival()` right after a `scene` puts the player in survival (healed and fed) until the next scene. Use it whenever a step asks the player to
  mine, harvest or break something for its drops: creative drops nothing. Give the tools it takes.
- A tutorial that needs two mods (a synergy's, declared by the synergy module the same way) lists them with
  `.mods("a", "b")`; it is hidden unless all are enabled.
- Text goes in the declaring mod's own lang file: `tutorial.<ns>.<path>` (title), `.summary`, `.<step>` and `.<step>.text`.
- `%s` in a summary or step text is filled by `.with(...)`, called after that step (before the first step for the summary). Never write an
  amount of power out: pass `Power.asText(rf)`, which reads in the player's own unit.
- `./dev smoke` runs `/tryitout selftest`: every scene and action runs with a fake player (on a scratch plot above
  overworld spawn), each `expect` is checked, and missing text fails it.

Tutorials live in `mods/<mod>/src/main/java/org/devines/<mod>/tutorial/` (Cheloniculture, Rubies, Eat Everything). When you
add or change a mechanic, add or update its tutorial.
