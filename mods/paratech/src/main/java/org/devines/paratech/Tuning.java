package org.devines.paratech;

/** The tunable numbers of cognitohazards, glyphs, amnesia worms, the micro-factory, the fastfoot and the type blue being. {@link Rf} has the rest. */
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
	/** And what a mob can see. */
	public static final int GLYPH_INTERVAL_MOBS = 20;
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
	/** Of one scrantonum ingot in its catalog. */
	public static final float FACTORY_SCRANTONUM_CHANCE = 0.1f;

	// ---- fastfoot --------------------------------------------------------------------------------------------------
	/** The Wither's. */
	public static final double FASTFOOT_HEALTH = 300;
	/** Blocks a tick when it runs or swims away: 20 blocks a second, where a sprinting player does 5.6. */
	public static final double FASTFOOT_SPEED = 1;
	/** Blocks within which a player scares it unseen; and from which seeing it does. */
	public static final double FASTFOOT_NEAR = 15, FASTFOOT_SIGHT = 100;
	/** Cosine of how far off the middle of a player's view still counts as seen: 53 degrees, about the edge of the screen. */
	public static final double FASTFOOT_VIEW = 0.6;
	/** Ticks between checks whether anyone sees it. */
	public static final int FASTFOOT_LOOK_INTERVAL = 5;
	/** Blocks from every player at which it is gone. */
	public static final double FASTFOOT_GONE = 112;
	/** Every minute, each player's chance of one turning up: once in five hours or so. How far away it does. */
	public static final int FASTFOOT_INTERVAL = 1_200;
	public static final float FASTFOOT_CHANCE = 1 / 300f;
	public static final double FASTFOOT_SPAWN_MIN = 48, FASTFOOT_SPAWN_MAX = 96;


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

	// ---- the thaumaturgy experiment and the type blue being -----------------------------------------------------------
	/** Experience levels it takes. */
	public static final int THAUMATURGY_LEVELS = 30;
	/** Blocks away from it a being turns up, and ticks after one died until the next. */
	public static final double BEING_SPAWN_MIN = 12, BEING_SPAWN_MAX = 18;
	public static final int BEING_RESPAWN = 1_200;
	/** An iron golem's; an enderman's; and blocks a tick when it phases, about as fast as it walks. */
	public static final double BEING_HEALTH = 100, BEING_SPEED = 0.3, BEING_PHASE_SPEED = 0.2;
	/** Blocks from the experiment within which players are attacked, and at which it lets go of one. */
	public static final double BEING_GUARD = 10, BEING_KEEP = 30;
	/** Blocks from itself at which one without an experiment gives up on whoever hit it. */
	public static final double BEING_GIVE_UP = 32;
	/** Blocks between it and its target, or the experiment, that count as being there. */
	public static final double BEING_REACH = 1;
	/** Half hearts it saps, and ticks between them. */
	public static final float BEING_SAP = 1;
	public static final int BEING_SAP_INTERVAL = 10;
	/** Blocks from which it curses its target, ticks between curses, the chance of a cognitohazard, and ticks a status effect lasts. */
	public static final double BEING_CURSE_RANGE = 10;
	public static final int BEING_CURSE_INTERVAL = 200;
	public static final float BEING_HAZARD_CHANCE = 0.1f;
	public static final int BEING_EFFECT = 600;
	/** Ticks beside the experiment until it shuts down. */
	public static final int BEING_SHUTDOWN = 200;

	private Tuning() {}
}
