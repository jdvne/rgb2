package org.devines.briars;

/** Every tunable number in Briars, in one place. Ticks are 1/20 s; damage is in half hearts. */
public final class Thorns {
	// ---- briar bushes ----
	/** Damage each tick you move through a grown (age 1+) bush. A sweet berry bush does 1. */
	public static final float WALK_DAMAGE = 1.5f;
	/** Your speed inside a bush (horizontal, vertical). A sweet berry bush is 0.8 / 0.75. */
	public static final double SLOW_XZ = 0.6, SLOW_Y = 0.6;
	/** Picking berries, or breaking a bush with anything but shears, an axe or a sword. */
	public static final float PRICK_DAMAGE = 1f;
	/** On a random tick a bush grows one stage with 1 in this chance (sweet berries: 5). */
	public static final int GROW_CHANCE = 5;

	// ---- thistles ----
	/** Damage each tick you move through a thistle, and your speed inside one. */
	public static final float THISTLE_DAMAGE = 1f;
	public static final double THISTLE_SLOW = 0.75;
	/** On a random tick a thistle grows one stage (rosette, bolting, flowering, gone to seed) with 1 in this chance. */
	public static final int THISTLE_GROW_CHANCE = 8;

	// ---- kudzu ----
	/**
	 * Kudzu tries to grow once on 1 in this many random ticks (a block gets one about every 68 s at the default
	 * randomTickSpeed). Vanilla vines try as often but mostly fail (and stop at 5 per area); kudzu's tries mostly succeed, so it is a bit faster.
	 */
	public static final int KUDZU_SPREAD_CHANCE = 4;
	/** Growth tries per tick when something fast-forwards kudzu by hand (tutorial, /briars spread, self test). */
	public static final int KUDZU_SPREAD_TRIES = 1;
	/** Kudzu lying only on the ground thickens into a kudzu mat with 1 in this chance per random tick (about 9 min). */
	public static final int KUDZU_THICKEN_CHANCE = 8;
	/** A kudzu mat thickens into a dense kudzu mat with 1 in this chance per random tick (about 14 min more). */
	public static final int MAT_THICKEN_CHANCE = 12;
	/** A mat sends a fresh runner of kudzu to a neighboring spot with 1 in this chance per random tick. */
	public static final int MAT_SEED_CHANCE = 8;
	/** Your horizontal speed walking through a kudzu mat, and on top of a dense one (a block's velocity multiplier). */
	public static final double MAT_SLOW = 0.75;
	public static final float DENSE_MAT_SPEED = 0.6f;
	/** Grass under kudzu or a mat dies into rooted dirt with 1 in this chance per random tick (about every 7 min). */
	public static final int KUDZU_ROOT_CHANCE = 6;
	/** Your horizontal speed walking through kudzu that covers the ground. */
	public static final double KUDZU_SLOW = 0.85;
	/** Spread steps a world-generated kudzu patch takes, and how far from its middle it may reach. */
	public static final int KUDZU_PATCH_STEPS = 220, KUDZU_PATCH_RADIUS = 7;

	private Thorns() {}

	// The kudzu bed (KudzuBed): vanilla skips the night once every sleeper has slept 100 ticks, so all of this fits before that.
	/** Sleep ticks before it starts: the camera has dropped to the pillow and the eyes are starting to close. */
	public static final int CONSUME_AFTER = 5;
	/** Ticks from the first tendril to death (must end before sleep tick 100). */
	public static final int CONSUME_TICKS = 70;
	/** How far from either half of the bed kudzu counts as next to it (1: touching, diagonals included). */
	public static final int BED_REACH = 1;
	/** How often (ticks) sleeping villagers' beds are looked at. From then on it takes them {@link #CONSUME_TICKS}, whether or not the night is skipped. */
	public static final int VILLAGER_CHECK = 20;
}
