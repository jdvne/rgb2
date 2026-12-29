package org.devines.paratech;

/** The tunable numbers of cognitohazards, glyphs, amnesia worms and the micro-factory. {@link Rf} has the rest. */
public final class Tuning {
	// ---- cognitohazards --------------------------------------------------------------------------------------------
	/** Speed Reduction, as Slowness I. */
	public static final double HAZARD_SPEED = -0.15;
	/** Hunger, as Hunger I: exhaustion a tick. */
	public static final float HAZARD_EXHAUSTION = 0.005f;
	/** Blindness: how far you still see, in blocks. The vanilla effect's is 5. */
	public static final float HAZARD_SIGHT = 20;
	/** And how much of the fog's color is left. */
	public static final float HAZARD_FOG_LIGHT = 0.15f;
	/** Speed Increase, as Speed I. */
	public static final double HAZARD_FASTER = 0.2;
	/** Overheating: half hearts, and ticks between them. */
	public static final float HAZARD_HEAT = 1;
	public static final int HAZARD_HEAT_INTERVAL = 80;

	// ---- glyphs ----------------------------------------------------------------------------------------------------
	/** From this many blocks away a glyph works on whoever has it in view. */
	public static final double GLYPH_RANGE = 32;
	/** How far from the crosshair it may be, in degrees: about the top and bottom of the screen, so a glance is enough. */
	public static final double GLYPH_VIEW = 35;
	/** Ticks between looks at what a player can see. */
	public static final int GLYPH_INTERVAL = 3;
	/** Spots tried in each chunk, anywhere between the bottom of the world and {@link #GLYPH_TOP}; most are solid rock or open air. */
	public static final int GLYPH_TRIES = 60;
	/** Chance that a good spot gets one: at the bottom of the world, and from this height up. */
	public static final double GLYPH_CHANCE_LOW = 1, GLYPH_CHANCE_HIGH = 0.1;
	public static final int GLYPH_THIN = 128, GLYPH_TOP = 256;
	/** Never nearer the surface than this. */
	public static final int GLYPH_COVER = 6;

	// ---- amnesia worms ---------------------------------------------------------------------------------------------
	public static final float WORM_CHANCE = 0.1f;
	/** Seconds a worm lasts in one place on a player, and on the ground. */
	public static final int WORM_CARRIED = 30, WORM_DROPPED = 10;
	/** Its chances of clearing a class F and a class E cognitohazard. */
	public static final float ESSENCE_CURE = 0.5f, ESSENCE_CURE_E = 0.2f;
	/** Half hearts. */
	public static final float ESSENCE_DAMAGE = 2;

	// ---- amnestics -------------------------------------------------------------------------------------------------
	/** Experience levels each takes. */
	public static final int CLASS_F_LEVELS = 1, CLASS_E_LEVELS = 3;

	// ---- the micro-factory -----------------------------------------------------------------------------------------
	/** Blocks of ground over its roof, at least; the highest its floor may be; and how far above the bottom of the world. */
	public static final int FACTORY_COVER = 12, FACTORY_TOP = 40, FACTORY_BOTTOM = 8;
	/** Cogs its experiment has already taken in: iron, carbon steel, scrantonum. */
	public static final int FACTORY_IRON = 50, FACTORY_STEEL = 5, FACTORY_SCRANTONUM = 0;


	// ---- the sealed chamber (how far apart they are is data: worldgen/structure_set/sealed_chambers.json) ----------
	/** Glyphs on its walls. */
	public static final int CHAMBER_GLYPHS = 14;
	/** Lowest it goes above the bottom of the world, and least ground over it. */
	public static final int CHAMBER_BOTTOM = 6, CHAMBER_COVER = 8;
	/** Ticks its warning stays on screen. */
	public static final int CHAMBER_WARNING = 120;

	// ---- the glyph experiment --------------------------------------------------------------------------------------
	/** Experience levels it takes, and how many chunks away it reaches. */
	public static final int EXPERIMENT_LEVELS = 10, EXPERIMENT_RADIUS = 8;
	/** Spots tried in each chunk, all below this height; about five times what worldgen does down there. */
	public static final int EXPERIMENT_TRIES = 160, EXPERIMENT_TOP = 63;
	/** The share of its glyphs that is class E. */
	public static final float EXPERIMENT_CLASS_E = 0.08f;
	/** Ticks without a loaded chunk after which it leaves the rest. */
	public static final int EXPERIMENT_PATIENCE = 1_200;

	private Tuning() {}
}
