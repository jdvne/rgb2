package org.devines.playtest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/** Pass/fail results, saved to config/playtest/results.json (read by `./dev results`, so nothing has to be copied by hand). */
public final class Results {
	public enum State { PENDING, PASS, FAIL, SKIP }

	public record Entry(String listTitle, String text, State state, boolean auto, String note, String time) {}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private final Path file = FabricLoader.getInstance().getConfigDir().resolve("playtest/results.json");
	private final Map<String, Entry> entries = new LinkedHashMap<>(); // key = listId + "|" + itemId
	public String currentList = "";
	public int currentIndex = 0;

	public Entry get(String listId, String itemId) { return entries.get(listId + "|" + itemId); }

	public State state(String listId, String itemId) {
		Entry e = get(listId, itemId);
		return e == null ? State.PENDING : e.state();
	}

	public void set(Checklist list, Checklist.Item item, State state, boolean auto, String note) {
		Entry old = get(list.id(), item.id());
		String keptNote = note != null ? note : old != null ? old.note() : "";
		entries.put(list.id() + "|" + item.id(), new Entry(list.title(), item.text(), state, auto, keptNote, Instant.now().toString()));
		save();
	}

	public void setNote(Checklist list, Checklist.Item item, String note) {
		Entry old = get(list.id(), item.id());
		set(list, item, old == null ? State.PENDING : old.state(), old != null && old.auto(), note);
	}

	public void clear() { entries.clear(); save(); }

	public void load() {
		entries.clear();
		try {
			if (!Files.exists(file)) return;
			JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			if (root.has("current")) { currentList = root.getAsJsonObject("current").get("list").getAsString(); currentIndex = root.getAsJsonObject("current").get("index").getAsInt(); }
			JsonObject lists = root.getAsJsonObject("lists");
			for (String listId : lists.keySet()) {
				JsonObject l = lists.getAsJsonObject(listId);
				JsonObject items = l.getAsJsonObject("items");
				for (String itemId : items.keySet()) {
					JsonObject o = items.getAsJsonObject(itemId);
					entries.put(listId + "|" + itemId, new Entry(l.get("title").getAsString(), o.get("text").getAsString(),
						State.valueOf(o.get("state").getAsString().toUpperCase()), o.get("auto").getAsBoolean(), o.get("note").getAsString(), o.get("time").getAsString()));
				}
			}
		} catch (IOException | RuntimeException e) {
			Playtest.LOGGER.error("Could not read {}", file, e);
		}
	}

	public void save() {
		JsonObject root = new JsonObject();
		root.addProperty("updated", Instant.now().toString());
		root.addProperty("game", net.minecraft.SharedConstants.getGameVersion().getName());
		if (Build.CURRENT.named()) root.addProperty("build", Build.CURRENT.name() + " (" + Build.CURRENT.detail() + ")");
		JsonObject cur = new JsonObject(); cur.addProperty("list", currentList); cur.addProperty("index", currentIndex); root.add("current", cur);
		JsonObject lists = new JsonObject();
		for (var en : entries.entrySet()) {
			String[] k = en.getKey().split("\\|", 2);
			JsonObject l = lists.has(k[0]) ? lists.getAsJsonObject(k[0]) : new JsonObject();
			if (!lists.has(k[0])) { l.addProperty("title", en.getValue().listTitle()); l.add("items", new JsonObject()); lists.add(k[0], l); }
			JsonObject o = new JsonObject();
			Entry e = en.getValue();
			o.addProperty("text", e.text()); o.addProperty("state", e.state().name().toLowerCase()); o.addProperty("auto", e.auto());
			o.addProperty("note", e.note()); o.addProperty("time", e.time());
			l.getAsJsonObject("items").add(k[1], o);
		}
		root.add("lists", lists);
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(root));
		} catch (IOException e) {
			Playtest.LOGGER.error("Could not write {}", file, e);
		}
	}
}
