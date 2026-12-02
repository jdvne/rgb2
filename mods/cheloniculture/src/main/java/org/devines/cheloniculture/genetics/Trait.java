package org.devines.cheloniculture.genetics;

/** Gene slot contents. Each trait adds a flat bonus (or penalty) to one gene's level. */
public enum Trait {
	BRISK(Gene.SPEED, 2, false),
	STURDY(Gene.VITALITY, 2, false),
	PROLIFIC(Gene.FERTILITY, 2, false),
	QUICK_GROWER(Gene.GROWTH, 2, false),
	BOUNTIFUL(Gene.YIELD, 2, false),
	SLUGGISH(Gene.SPEED, -3, true),
	FRAIL(Gene.VITALITY, -3, true),
	BARREN(Gene.FERTILITY, -3, true);

	public static final int MAX_SLOTS = 5;

	public final Gene gene;
	public final float bonus;
	public final boolean harmful;

	Trait(Gene gene, float bonus, boolean harmful) {
		this.gene = gene;
		this.bonus = bonus;
		this.harmful = harmful;
	}

	public String id() { return name().toLowerCase(); }

	public String langKey() { return "trait.cheloniculture." + id(); }

	public static Trait byId(String id) {
		for (Trait t : values()) if (t.id().equals(id)) return t;
		return null;
	}
}
