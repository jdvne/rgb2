package org.devines.playtest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/**
 * A playtest checklist, loaded from {@code assets/<ns>/playtest/<name>.json} in any mod (so F3+T hot-reloads them).
 *
 * <pre>{ "title": "Incubator", "items": [
 *   { "id": "place", "text": "An incubator placed near sand ...", "hint": "optional detail",
 *     "setup": "what the ' key does (gives an incubator)",                    // shown under the item
 *     "auto":  { "block_near": "cheloniculture:incubator", "radius": 8 },     // or { "inventory_has": "modid:item", "count": 1 } or { "signal": "modid:event" }
 *     "run":   [ "give @s minecraft:coal 16" ] }                              // commands for the ' key
 * ] }</pre>
 */
public record Checklist(String id, String title, List<Item> items) {
	public record Auto(String type, String value, int count, int radius) {}

	public record Item(String id, String text, String hint, String setup, Auto auto, List<String> run) {}

	public static Checklist parse(String id, JsonObject json) {
		List<Item> items = new ArrayList<>();
		for (JsonElement e : json.getAsJsonArray("items")) {
			JsonObject o = e.getAsJsonObject();
			Auto auto = null;
			if (o.has("auto")) {
				JsonObject a = o.getAsJsonObject("auto");
				int count = a.has("count") ? a.get("count").getAsInt() : 1;
				int radius = Math.min(12, a.has("radius") ? a.get("radius").getAsInt() : 8);
				for (String type : List.of("inventory_has", "block_near", "signal")) {
					if (a.has(type)) auto = new Auto(type, a.get(type).getAsString(), count, radius);
				}
			}
			List<String> run = new ArrayList<>();
			if (o.has("run")) for (JsonElement r : (JsonArray) o.get("run")) run.add(r.getAsString());
			items.add(new Item(o.get("id").getAsString(), o.get("text").getAsString(), o.has("hint") ? o.get("hint").getAsString() : "",
				o.has("setup") ? o.get("setup").getAsString() : "", auto, run));
		}
		return new Checklist(id, json.has("title") ? json.get("title").getAsString() : id, items);
	}
}
