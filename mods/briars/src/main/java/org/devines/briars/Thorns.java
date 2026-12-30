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

	// ---- harvesting thorns, and what they make ----
	/** Briars an axe cuts off a briar bush, a thistle or a cactus. */
	public static final int HARVEST_MIN = 1, HARVEST_MAX = 3;
	/** Damage each tick you move over a briar patch: more than any plant ({@link #WALK_DAMAGE}). */
	public static final float PATCH_DAMAGE = 3f;
	/** The crown of thorns pricks its wearer with 1 in this chance per tick (about once a minute), for this much. */
	public static final int CROWN_PRICK_CHANCE = 1200;
	public static final float CROWN_PRICK_DAMAGE = 1f;
	/** The level of Thorns the crown strikes back with by itself: 2 is a 30% chance of 1 to 5 damage. */
	public static final int CROWN_THORNS_LEVEL = 2;
	/** The crown's durability (times 11, as every helmet; leather is 5), armor and enchantability: a leather cap's. */
	public static final int CROWN_DURABILITY = 5, CROWN_ARMOR = 1, CROWN_ENCHANTABILITY = 15;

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
	/** Kudzu under water (from before it stopped growing there) dies with 1 in this chance per random tick (about 5 min). */
	public static final int KUDZU_DROWN_CHANCE = 4;
	/** Your horizontal speed walking through kudzu that covers the ground. */
	public static final double KUDZU_SLOW = 0.85;
	/** Spread steps a world-generated kudzu patch takes, and how far from its middle it may reach. */
	public static final int KUDZU_PATCH_STEPS = 220, KUDZU_PATCH_RADIUS = 7;

	// ---- quicksand (blocks per tick unless it says otherwise) ----
	/** How fast you sink while wading: your eyes (1.62 up) go under after about 16 s. */
	public static final double QUICKSAND_SINK = 0.005;
	/** Times that: keeping still (about 40 s), and sprinting or jumping with nothing to hold (about 5 s). */
	public static final double QUICKSAND_STILL = 0.4, QUICKSAND_STRUGGLE = 3;
	/** Hauling yourself up, holding jump against the edge (a mob: just pushing against it). */
	public static final double QUICKSAND_CLIMB = 0.02;
	/** Share of your push that moves you sideways: 0.9 comes to about a block every 3 s. */
	public static final double QUICKSAND_WADE = 0.9;
	/** The same for boats, items and other things. */
	public static final double QUICKSAND_THING_SLOW = 0.2;
	/** Vertical slowing. For things without legs this times gravity (0.04) is how fast they sink. */
	public static final double QUICKSAND_SLOW_Y = 0.1;
	/** How far one catch with a fishing rod pulls you: toward the angler, and up (blocks). */
	public static final double QUICKSAND_HAUL = 0.6, QUICKSAND_HAUL_UP = 0.4;
	/** Air (of 300) used each tick with your eyes under: 5 s. Then this much damage once a second. */
	public static final int QUICKSAND_AIR = 3;
	public static final float QUICKSAND_DAMAGE = 2f;
	/** A pool's depth in the middle (the rim is one less; 2 is enough to cover your eyes) and its size across the middle, in blocks from it. */
	public static final int POOL_DEPTH = 3;
	public static final double POOL_RADIUS_MIN = 2.6, POOL_RADIUS_MAX = 4.2;
	/** Smallest pool worth making (blocks of surface), and how many blocks of level bank it needs. */
	public static final int POOL_MIN_COLUMNS = 14, POOL_MIN_EXITS = 5;
	/** Spots tried for each pool, and how far around (at most 8: a feature may only touch the chunks next to its own). */
	public static final int POOL_TRIES = 6, POOL_SEARCH = 7;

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
