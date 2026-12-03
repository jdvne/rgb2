package org.devines.tryitout.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import org.devines.tryitout.TryItOut;
import org.devines.tryitout.Tutorial;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Which steps this player has ticked off, kept on their own computer ({@code config/tryitout/progress.json}) so it
 * follows them between worlds and servers. J ticks the step it moves past; clicking a box toggles it.
 */
final class Progress {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Set<String> DONE = new LinkedHashSet<>();
	private static boolean loaded;

	private Progress() {}

	private static String key(Tutorial t, int step) { return t.id() + "#" + t.steps().get(step).id(); }

	static boolean done(Tutorial t, int step) { load(); return DONE.contains(key(t, step)); }

	static int count(Tutorial t) {
		int n = 0;
		for (int i = 0; i < t.steps().size(); i++) if (done(t, i)) n++;
		return n;
	}

	static boolean complete(Tutorial t) { return count(t) == t.steps().size(); }

	static void set(Tutorial t, int step, boolean done) {
		load();
		if (done ? DONE.add(key(t, step)) : DONE.remove(key(t, step))) {
			save();
			if (done) org.devines.packcore.PackCore.signal("tryitout:check");
		}
	}

	static void toggle(Tutorial t, int step) { set(t, step, !done(t, step)); }

	/** All steps ticked, or (if they already were) all cleared. */
	static void toggleAll(Tutorial t) {
		boolean to = !complete(t);
		for (int i = 0; i < t.steps().size(); i++) set(t, i, to);
	}

	private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("tryitout/progress.json"); }

	private static void load() {
		if (loaded) return;
		loaded = true;
		try {
			if (!Files.exists(file())) return;
			JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
			o.getAsJsonArray("done").forEach(e -> DONE.add(e.getAsString()));
		} catch (IOException | RuntimeException e) {
			TryItOut.LOGGER.warn("Could not read {}; starting with nothing ticked", file(), e);
		}
	}

	private static void save() {
		JsonObject o = new JsonObject();
		JsonArray done = new JsonArray();
		DONE.forEach(done::add);
		o.add("done", done);
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), GSON.toJson(o));
		} catch (IOException e) {
			TryItOut.LOGGER.warn("Could not save {}", file(), e);
		}
	}
}
