package org.devines.cmd_and_ctrl;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Switches a list of settings to the preferred values and back to what they were. What they were is in a file, written before anything is
 * changed, so neither a restart nor a crash halfway loses it; a second copy stands in if the file can't be read.
 */
public final class Preferences {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private final Path file, copy;
	private final List<Setting> settings;
	/** Told what goes wrong, and why. */
	private final BiConsumer<String, Exception> trouble;
	private boolean switched;
	private Map<String, String> saved = Map.of();

	public Preferences(Path file, List<Setting> settings, BiConsumer<String, Exception> trouble) {
		this.file = file;
		this.copy = file.resolveSibling(file.getFileName() + ".bak");
		this.settings = List.copyOf(settings);
		this.trouble = trouble;
		if (!read(file)) read(copy);
	}

	/** Whether the preferred settings are on, and {@link #revert} is next. */
	public boolean switched() { return switched; }

	/** The values from before the last switch, by setting id. */
	public Map<String, String> saved() { return saved; }

	public List<Setting> settings() { return settings; }

	/** Saves the settings as they are and switches to the preferred ones. Nothing happens if they are on already, or if saving fails. */
	public boolean switchOver() {
		if (switched) return false;
		Map<String, String> before = new LinkedHashMap<>(), after = new LinkedHashMap<>();
		for (Setting s : settings) {
			String now = s.get(), then = s.preferred();
			if (now == null || then == null) continue;
			before.put(s.id(), now);
			after.put(s.id(), then);
		}
		if (!write(true, before)) return false;
		apply(after);
		return true;
	}

	/** Puts every setting that was switched back to its saved value, whatever it was set to since. */
	public boolean revert() {
		if (!switched) return false;
		apply(saved);
		return write(false, saved);
	}

	private void apply(Map<String, String> values) {
		for (Setting s : settings) {
			String value = values.get(s.id());
			if (value == null) continue;
			try {
				if (s.get() != null) s.set(value);
			} catch (RuntimeException e) {
				trouble.accept("Could not set " + s.id() + " to " + value, e);
			}
		}
	}

	/** False if there is such a file and it can't be read; it is then set aside, in case someone wants to look. */
	private boolean read(Path from) {
		if (!Files.exists(from)) return false;
		try {
			JsonObject o = JsonParser.parseString(Files.readString(from)).getAsJsonObject();
			Map<String, String> values = new LinkedHashMap<>();
			o.getAsJsonObject("saved").entrySet().forEach(e -> values.put(e.getKey(), e.getValue().getAsString()));
			switched = o.get("switched").getAsBoolean();
			saved = values;
			return true;
		} catch (IOException | RuntimeException e) {
			trouble.accept("Could not read " + from + "; it is kept with .broken after its name", e);
			try {
				Files.move(from, from.resolveSibling(from.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException moving) {
				trouble.accept("Could not move " + from, moving);
			}
			return false;
		}
	}

	private boolean write(boolean switched, Map<String, String> saved) {
		JsonObject o = new JsonObject(), values = new JsonObject();
		o.addProperty("switched", switched);
		saved.forEach(values::addProperty);
		o.add("saved", values);
		try {
			Files.createDirectories(file.getParent());
			for (Path to : List.of(file, copy)) {
				Path half = to.resolveSibling(to.getFileName() + ".tmp");
				Files.writeString(half, GSON.toJson(o));
				Files.move(half, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			}
		} catch (IOException e) {
			trouble.accept("Could not save " + file, e);
			return false;
		}
		this.switched = switched;
		this.saved = saved;
		return true;
	}
}
