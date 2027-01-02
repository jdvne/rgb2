package org.devines.gunner.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.text.Text;
import org.devines.gunner.Gunner;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Two switches beside vanilla's for crouching and sprinting, in Options, Controls ({@code mixin/client/MoveOptionsMixin}). Kept in a file of their own. */
public final class MoveOptions {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("gunner-client.json");
	private static final JsonObject SAVED = read();

	/** True: the crawl key toggles. False: crawling lasts as long as it is held. */
	public static final SimpleOption<Boolean> CRAWL_TOGGLES = SimpleOption.ofBoolean("key.gunner.crawl", SimpleOption.emptyTooltip(),
		(name, on) -> Text.translatable(on ? "options.key.toggle" : "options.key.hold"), saved("crawl_toggles"), on -> save());
	public static final SimpleOption<Boolean> DASHES = SimpleOption.ofBoolean("options.gunner.dash", saved("dash"), on -> save());

	private static boolean saved(String key) { return !SAVED.has(key) || SAVED.get(key).getAsBoolean(); }

	private static JsonObject read() {
		try { if (Files.exists(FILE)) return JsonParser.parseString(Files.readString(FILE)).getAsJsonObject(); }
		catch (IOException | RuntimeException e) { Gunner.LOGGER.warn("Can't read {}", FILE, e); }
		return new JsonObject();
	}

	private static void save() {
		JsonObject json = new JsonObject();
		json.addProperty("crawl_toggles", CRAWL_TOGGLES.getValue());
		json.addProperty("dash", DASHES.getValue());
		try { Files.writeString(FILE, json.toString()); }
		catch (IOException e) { Gunner.LOGGER.warn("Can't write {}", FILE, e); }
	}

	private MoveOptions() {}
}
