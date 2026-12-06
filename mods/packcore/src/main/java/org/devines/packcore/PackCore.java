package org.devines.packcore;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/**
 * Tiny shared API for every mod in the pack.
 *
 * <p>Soft toggle: put mod ids in {@code config/packcore.json} under {@code "disabled"} and call
 * {@link #isEnabled(String)} at the top of your initializer to skip registering anything.
 * (Hard removal = leave the jar out of the pack; see {@code packs/*.json}.)
 *
 * <p>Synergies: prefer a glue module in {@code synergies/} that depends on both mods. For tiny
 * cross-mod tweaks inside one mod use {@link #ifEnabled(String, Runnable)} and keep the other mod's
 * classes inside the lambda so they are only loaded when it is present.
 */
public final class PackCore implements ModInitializer {
	public static final String MOD_ID = "packcore";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Set<String> disabled;

	/** True if the mod is installed and not soft-disabled in config/packcore.json. */
	public static boolean isEnabled(String modId) {
		return FabricLoader.getInstance().isModLoaded(modId) && !disabled().contains(modId);
	}

	// ---- dev signals ---------------------------------------------------------------------------------------------
	private static final java.util.List<java.util.function.Consumer<String>> SIGNAL_LISTENERS = new java.util.concurrent.CopyOnWriteArrayList<>();

	/** Dev-only observers (the playtest mod) register here to learn about notable gameplay events. */
	public static void onSignal(java.util.function.Consumer<String> listener) { SIGNAL_LISTENERS.add(listener); }

	/** True if anything is listening; probes check this first so they cost nothing in a shipped pack. */
	public static boolean hasSignalListeners() { return !SIGNAL_LISTENERS.isEmpty(); }

	/** Announce an event ("modid:thing"), e.g. for automatic playtest checklist ticking. No-op without listeners. */
	public static void signal(String id) { for (var l : SIGNAL_LISTENERS) l.accept(id); }

	/** Runs the action only if {@code modId} is installed and enabled. */
	public static void ifEnabled(String modId, Runnable action) {
		if (isEnabled(modId)) action.run();
	}

	private static synchronized Set<String> disabled() {
		if (disabled == null) disabled = load();
		return disabled;
	}

	private static Set<String> load() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("packcore.json");
		Set<String> result = new HashSet<>();
		try {
			if (!Files.exists(file)) {
				JsonObject o = new JsonObject();
				o.add("disabled", new com.google.gson.JsonArray());
				Files.writeString(file, GSON.toJson(o));
			} else {
				JsonObject o = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
				o.getAsJsonArray("disabled").forEach(e -> result.add(e.getAsString()));
			}
		} catch (IOException | RuntimeException e) {
			LOGGER.error("Could not read {}; treating every mod as enabled", file, e);
		}
		return result;
	}

	@Override
	public void onInitialize() {
		net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions.register(ModsEnabledCondition.TYPE);
		LOGGER.info("Pack Core ready; soft-disabled mods: {}", disabled());
	}
}
