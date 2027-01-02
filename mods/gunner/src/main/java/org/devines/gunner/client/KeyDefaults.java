package org.devines.gunner.client;

import java.util.Map;

/**
 * R reloads, so the keys of other mods in the pack that start out on R start out elsewhere: reloading shaders (Iris) on F9, the emote wheel (Essential) on V.
 * Only the default: a key a player has chosen, or that is in their options already, stays. {@code mixin/client/KeyDefaultsMixin} asks for every key as it is made.
 */
public final class KeyDefaults {
	/** GLFW's numbers. */
	private static final int R = 82, V = 86, F9 = 298;
	private static final Map<String, Integer> MOVED = Map.of("iris.keybind.reload", F9, "keybind.name.EMOTE_WHEEL", V);

	/** Where a key starts out that its mod puts on {@code code}. */
	public static int of(String name, int code) { return code == R ? MOVED.getOrDefault(name, code) : code; }

	private KeyDefaults() {}
}
