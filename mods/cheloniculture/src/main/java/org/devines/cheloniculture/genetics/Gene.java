package org.devines.cheloniculture.genetics;

/** Numeric gene values. Every gene is a level in [0, MAX_LEVEL]; 5 is "vanilla average". */
public enum Gene {
	SPEED, VITALITY, FERTILITY, GROWTH, YIELD;

	public static final float MAX_LEVEL = 10f;
	public static final float WILD_AVERAGE = 4f;

	public String id() { return name().toLowerCase(); }

	public String langKey() { return "gene.cheloniculture." + id(); }

	/** Multiplier curve shared by speed / vitality / growth: level 5 = x1.0, 0 = x0.6, 10 = x1.4. */
	public static double multiplier(float level) { return 0.6 + 0.08 * level; }

	public static Gene byId(String id) {
		for (Gene g : values()) if (g.id().equals(id)) return g;
		return null;
	}
}
