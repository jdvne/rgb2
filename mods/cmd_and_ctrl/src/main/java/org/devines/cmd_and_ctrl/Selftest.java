package org.devines.cmd_and_ctrl;

import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** {@code /cmd_and_ctrl selftest}, which {@code ./dev smoke} runs: saving, switching and reverting on made-up settings (a server has no real ones), and where the button goes. */
final class Selftest {
	private static final List<String> failures = new ArrayList<>();
	private static int checks;

	private static void check(boolean ok, String message) {
		checks++;
		if (!ok) failures.add(message);
	}

	/** A setting in a map. */
	private record Fake(String id, @Nullable String preferred, Map<String, String> game) implements Setting {
		@Override public String get() { return game.get(id); }

		@Override
		public void set(String value) {
			if (value.equals("bad")) throw new IllegalArgumentException("made to fail");
			game.put(id, value);
		}
	}

	static int run(ServerCommandSource src) {
		failures.clear();
		checks = 0;
		Path dir = null;
		try {
			dir = Files.createTempDirectory("cmd_and_ctrl");
			preferences(dir);
			spots();
		} catch (IOException | RuntimeException e) {
			CmdAndCtrl.LOGGER.error("selftest threw", e);
			failures.add("threw " + e);
		} finally {
			if (dir != null) delete(dir);
		}
		String result = failures.isEmpty() ? "CMDCTRL_SELFTEST PASS (" + checks + " checks)" : "CMDCTRL_SELFTEST FAIL: " + String.join("; ", failures);
		CmdAndCtrl.LOGGER.info(result);
		src.sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}

	private static void preferences(Path dir) throws IOException {
		Path file = dir.resolve("config/prefs.json"), copy = dir.resolve("config/prefs.json.bak");
		Map<String, String> game = new HashMap<>(Map.of("fov", "70", "attack", "left", "follows", "x", "other", "1")), mine = Map.copyOf(game);
		List<Setting> settings = List.of(new Fake("fov", "110", game), new Fake("broken", "bad", game), new Fake("attack", "right", game),
			new Fake("follows", null, game), new Fake("absent", "5", game));
		game.put("broken", "ok");

		List<String> trouble = new ArrayList<>(); // not in the log, where it would count as a failure
		Preferences p = new Preferences(file, settings, (what, why) -> trouble.add(what));
		check(!p.switched() && !p.revert() && !Files.exists(file), "nothing is switched, and there is nothing to revert, at first");
		check(p.switchOver() && p.switched(), "it switches");
		check(game.get("fov").equals("110") && game.get("attack").equals("right"), "...every setting to its preferred value, past one that fails, got " + game);
		check(trouble.equals(List.of("Could not set broken to bad")), "...and tells of the one that fails, got " + trouble);
		check(game.get("follows").equals("x") && !game.containsKey("absent") && game.get("other").equals("1"), "...and leaves alone what has no preferred value, isn't in the game or isn't in the list");
		check(p.saved().equals(Map.of("fov", "70", "attack", "left", "broken", "ok")), "...with the old values saved, got " + p.saved());
		check(!p.switchOver() && p.saved().get("fov").equals("70"), "switching twice doesn't save the preferred values over the old ones");

		game.put("fov", "90");
		game.put("other", "2");
		p = new Preferences(file, settings, (what, why) -> trouble.add(what));
		check(p.switched() && p.saved().get("fov").equals("70"), "a restart remembers");
		check(p.revert() && !p.switched() && game.get("fov").equals("70") && game.get("attack").equals("left"), "reverting brings the old values back, over a change made since, got " + game);
		check(game.get("other").equals("2"), "...and touches nothing else");
		check(!new Preferences(file, settings, (what, why) -> trouble.add(what)).switched(), "a restart remembers that too");
		game.put("fov", "80");
		check(p.switchOver() && p.revert() && game.get("fov").equals("80"), "the next switch saves anew");

		p.switchOver();
		Files.writeString(file, "{ \"switched\": tr");
		p = new Preferences(file, settings, (what, why) -> trouble.add(what));
		check(p.switched() && p.saved().get("fov").equals("80"), "the copy stands in for a broken file");
		check(Files.exists(dir.resolve("config/prefs.json.broken")), "...which is kept");
		check(p.revert() && game.get("fov").equals("80") && !new Preferences(file, settings, (what, why) -> trouble.add(what)).switched(), "...and replaced with the next save");
		Files.writeString(file, "");
		Files.writeString(copy, "[]");
		check(!new Preferences(file, settings, (what, why) -> trouble.add(what)).switched(), "with both broken, it starts over");

		Files.writeString(dir.resolve("blocked"), "a file where the folder should be");
		p = new Preferences(dir.resolve("blocked/prefs.json"), settings, (what, why) -> trouble.add(what));
		check(!p.switchOver() && !p.switched() && game.get("fov").equals("80") && game.get("attack").equals("left"), "without a place to save, nothing is switched");
		check(mine.get("attack").equals(game.get("attack")), "the made-up game ends as it began");
	}

	private static void spots() {
		Spot title = new Spot(0, 40, 427, 9), menu = new Spot(111, 80, 204, 116);
		check(Spot.free(427, 240, 204, 20, List.of(title, menu)).equals(new Spot(111, 200, 204, 20)), "the button goes under the menu, got " + Spot.free(427, 240, 204, 20, List.of(title, menu)));
		Spot tall = new Spot(111, 80, 204, 150);
		check(Spot.free(427, 240, 204, 20, List.of(title, tall)).equals(new Spot(4, 4, 204, 20)), "a corner that the menu reaches into isn't free");
		check(Spot.free(640, 240, 204, 20, List.of(title, new Spot(218, 80, 204, 150))).equals(new Spot(4, 216, 204, 20)), "with no room under the menu it goes to the bottom left");
		check(Spot.free(640, 240, 204, 20, List.of(title, new Spot(218, 80, 204, 150), new Spot(0, 200, 30, 30))).equals(new Spot(432, 216, 204, 20)), "...or the bottom right, if that is taken");
	}

	private static void delete(Path dir) {
		try (Stream<Path> all = Files.walk(dir)) {
			for (Path p : all.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(p);
		} catch (IOException e) {
			CmdAndCtrl.LOGGER.warn("Could not delete {}", dir, e);
		}
	}

	private Selftest() {}
}
