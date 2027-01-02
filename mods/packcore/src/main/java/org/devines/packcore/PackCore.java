package org.devines.packcore;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tiny shared API for every mod in the pack.
 *
 * <p>Every mod of ours is always there: none can be switched off, so nothing asks whether another is (CLAUDE.md).
 * Content that needs two mods goes in a glue module in {@code synergies/}.
 */
public final class PackCore implements ModInitializer {
	public static final String MOD_ID = "packcore";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	// ---- dev signals ---------------------------------------------------------------------------------------------
	private static final java.util.List<java.util.function.Consumer<String>> SIGNAL_LISTENERS = new java.util.concurrent.CopyOnWriteArrayList<>();

	/** Dev-only observers (the playtest mod) register here to learn about notable gameplay events. */
	public static void onSignal(java.util.function.Consumer<String> listener) { SIGNAL_LISTENERS.add(listener); }

	/** True if anything is listening; probes check this first so they cost nothing in a shipped pack. */
	public static boolean hasSignalListeners() { return !SIGNAL_LISTENERS.isEmpty(); }

	/** Announce an event ("modid:thing"), e.g. for automatic playtest checklist ticking. No-op without listeners. */
	public static void signal(String id) { for (var l : SIGNAL_LISTENERS) l.accept(id); }

	@Override
	public void onInitialize() {
		LOGGER.info("Pack Core ready");
	}
}
