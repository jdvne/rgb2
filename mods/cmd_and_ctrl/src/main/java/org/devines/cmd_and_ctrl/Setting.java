package org.devines.cmd_and_ctrl;

import org.jetbrains.annotations.Nullable;

/** One game setting that {@link Preferences} switches, with its value as text. */
public interface Setting {
	/** What its saved value goes by in the file: never change one that has shipped. */
	String id();

	/** The value now, or null if this game has no such setting (its mod isn't there). */
	@Nullable String get();

	/** The value to switch to, or null to leave the setting alone this time. */
	@Nullable String preferred();

	void set(String value);
}
