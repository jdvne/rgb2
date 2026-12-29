package org.devines.paratech;

/** The tunable numbers of cognitohazards, glyphs, amnesia worms, the micro-factory and the fastfoot. {@link Rf} has the rest. */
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

	// ---- glyphs ----------------------------------------------------------------------------------------------------
	/** From this many blocks away a glyph works on whoever looks at it. */
	public static final double GLYPH_RANGE = 8;
	/** Ticks between looks at what a player is looking at. */
	public static final int GLYPH_INTERVAL = 5;
	/** Spots tried in each chunk, anywhere between the bottom of the world and {@link #GLYPH_TOP}; most are solid rock or open air. */
	public static final int GLYPH_TRIES = 60;
	/** Chance that a good spot gets one: at the bottom of the world, and from this height up. */
	public static final double GLYPH_CHANCE_LOW = 1, GLYPH_CHANCE_HIGH = 0.1;
	public static final int GLYPH_THIN = 128, GLYPH_TOP = 256;
	/** Never nearer the surface than this. */
	public static final int GLYPH_COVER = 6;

	// ---- amnesia worms ---------------------------------------------------------------------------------------------
	public static final float WORM_CHANCE = 0.1f;
	/** Seconds a worm lasts when carried, and on the ground. One clock: each uses up its share of the worm's life. */
	public static final int WORM_CARRIED = 30, WORM_DROPPED = 10;
	public static final float ESSENCE_CURE = 0.5f;
	/** Half hearts. */
	public static final float ESSENCE_DAMAGE = 2;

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

	private Tuning() {}
}
