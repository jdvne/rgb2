package org.devines.playtest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Which dev build this is, so several agents' builds can be told apart: {@code ./dev client} and {@code ./dev play} write
 * config/playtest/build.json (the session's name, else the git branch, plus the commit). Shown on the panel and in the
 * window title, and saved with the results.
 */
public record Build(String name, String detail) {
	private static final Build NONE = new Build("", "");
	public static final Build CURRENT = load();

	private static Build load() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("playtest/build.json");
		try {
			if (!Files.exists(file)) return NONE;
			JsonObject o = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			return new Build(o.get("name").getAsString(), o.get("detail").getAsString());
		} catch (Exception e) {
			Playtest.LOGGER.error("Could not read {}", file, e);
			return NONE;
		}
	}

	public boolean named() { return !name.isEmpty(); }
}
