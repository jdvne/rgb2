package org.devines.paratech.tube;

import net.minecraft.util.StringIdentifiable;

/** What a tube does on one side. */
public enum TubeEnd implements StringIdentifiable {
	NONE, TUBE,
	/** Touches a container and puts items into it. */
	INSERT,
	/** Touches a container and pulls items out of it. */
	EXTRACT;

	@Override public String asString() { return name().toLowerCase(java.util.Locale.ROOT); }
	public boolean container() { return this == INSERT || this == EXTRACT; }
}
