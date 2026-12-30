package org.devines.packcore;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** The file that keeps the unit a player reads power in ({@code config/packcore-client.json}). Only a client uses it. */
public final class PowerSetting {
	private static final String KEY = "power_unit";

	/** The unit saved there; SPU if there is none, or none that makes sense. */
	public static Power.Unit load(Path file) {
		try {
			if (Files.exists(file)) return Power.Unit.valueOf(JsonParser.parseString(Files.readString(file)).getAsJsonObject().get(KEY).getAsString());
		} catch (IOException | RuntimeException e) {
			PackCore.LOGGER.warn("Could not read {}; showing power in SPU", file, e);
		}
		return Power.Unit.SPU;
	}

	public static void save(Path file, Power.Unit unit) {
		JsonObject o = new JsonObject();
		o.addProperty(KEY, unit.name());
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(o));
		} catch (IOException e) {
			PackCore.LOGGER.warn("Could not save {}", file, e);
		}
	}

	private PowerSetting() {}
}
