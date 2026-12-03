package org.devines.cheloniculture.genetics;

import org.jetbrains.annotations.Nullable;

/** The slot genes. A turtle holds at most {@link #MAX_SLOTS}, never the same one twice; wild turtles hold none. */
public enum Trait {
	FAST(false), SLOW(true),
	HEALTHY(false), SICKLY(true),
	ARMORED(false), REGENERATIVE(false),
	PRODUCTIVE(false), UNPRODUCTIVE(true),
	FERTILE(false), INFERTILE(true),
	BOOSTED(false), SLUGGISH(true),
	HOSTILE(true), NEUTRAL(false), PASSIVE(false),
	LETHAL(false), SAFE(false),
	THORNY(false);

	public static final int MAX_SLOTS = 5;

	public final boolean harmful;

	Trait(boolean harmful) { this.harmful = harmful; }

	public String id() { return name().toLowerCase(); }

	public String langKey() { return "trait.cheloniculture." + id(); }

	public String descKey() { return langKey() + ".desc"; }

	@Nullable
	public static Trait byId(String id) {
		for (Trait t : values()) if (t.id().equals(id)) return t;
		return null;
	}
}
