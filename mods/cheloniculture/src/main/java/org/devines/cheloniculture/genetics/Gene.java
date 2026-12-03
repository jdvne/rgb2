package org.devines.cheloniculture.genetics;

/**
 * The gene values every turtle has: levels in [0, MAX_LEVEL], limited per type ({@link Limits}). For the multiplier genes
 * level 5 is x1.0. Slot genes ({@link Trait}) do not change levels; they apply on top (see the stat methods on {@link Genome}).
 */
public enum Gene {
	HEALTH(Gene.WILD_AVERAGE, 1), DAMAGE(5f, 0), ARMOR(0f, 0), FERTILITY(Gene.WILD_AVERAGE, 1), GROWTH(Gene.WILD_AVERAGE, 1),
	SPEED(Gene.WILD_AVERAGE, 1),
	/** Not in the friend group's notes: how much resource a productive type drops. */
	YIELD(Gene.WILD_AVERAGE, 1);

	public static final float MAX_LEVEL = 10f;
	public static final float WILD_AVERAGE = 4f;

	/** Where a wild turtle's value is centered, and how far wild turtles scatter around it (damage and armor: not at all). */
	public final float wildLevel, wildSpread;

	Gene(float wildLevel, float wildSpread) {
		this.wildLevel = wildLevel;
		this.wildSpread = wildSpread;
	}

	public String id() { return name().toLowerCase(); }

	public String langKey() { return "gene.cheloniculture." + id(); }

	/** Multiplier curve shared by health / damage / speed / fertility / growth: level 5 = x1.0, 0 = x0.6, 10 = x1.4. */
	public static double multiplier(float level) { return 0.6 + 0.08 * level; }

	public static Gene byId(String id) {
		for (Gene g : values()) if (g.id().equals(id)) return g;
		return null;
	}
}
