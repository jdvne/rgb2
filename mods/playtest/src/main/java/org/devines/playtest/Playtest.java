package org.devines.playtest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

/** Shared playtest state: loaded checklists, results, and which item is current. */
public final class Playtest {
	public static final String MOD_ID = "playtest";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	public static final Results RESULTS = new Results();
	public static final List<Checklist> LISTS = new ArrayList<>();
	public static boolean hudVisible = true;
	public static String flash = "";
	public static long flashUntil = 0;
	private static final Queue<String> COMMANDS = new ArrayDeque<>();

	public static Checklist current() {
		for (Checklist l : LISTS) if (l.id().equals(RESULTS.currentList)) return l;
		return LISTS.isEmpty() ? null : LISTS.get(0);
	}

	public static Checklist.Item currentItem() {
		Checklist l = current();
		if (l == null || l.items().isEmpty()) return null;
		RESULTS.currentIndex = Math.max(0, Math.min(l.items().size() - 1, RESULTS.currentIndex));
		return l.items().get(RESULTS.currentIndex);
	}

	public static void select(String listId) { RESULTS.currentList = listId; RESULTS.currentIndex = 0; advanceToPending(false); RESULTS.save(); }

	public static void move(int delta) {
		Checklist l = current();
		if (l == null) return;
		RESULTS.currentIndex = Math.floorMod(RESULTS.currentIndex + delta, l.items().size());
		RESULTS.save();
	}

	/** Jump to the next item that is still pending (wrapping once); stays put if none. */
	public static void advanceToPending(boolean fromNext) {
		Checklist l = current();
		if (l == null) return;
		int n = l.items().size();
		for (int i = fromNext ? 1 : 0; i <= n; i++) {
			int idx = (RESULTS.currentIndex + i) % n;
			if (RESULTS.state(l.id(), l.items().get(idx).id()) == Results.State.PENDING) { RESULTS.currentIndex = idx; return; }
		}
	}

	public static void mark(Results.State state) {
		Checklist l = current(); Checklist.Item it = currentItem();
		if (l == null || it == null) return;
		RESULTS.set(l, it, state, false, null);
		if (state != Results.State.FAIL) advanceToPending(true);
		RESULTS.save();
	}

	/** An event announced by a mod through PackCore.signal(): tick every pending item that listens for it. */
	public static void onSignal(String id) {
		boolean changed = false;
		for (Checklist l : LISTS) {
			for (Checklist.Item it : l.items()) {
				if (it.auto() != null && it.auto().type().equals("signal") && it.auto().value().equals(id) && RESULTS.state(l.id(), it.id()) == Results.State.PENDING) {
					autoPass(l, it);
					changed = true;
				}
			}
		}
		if (changed && current() != null) { advanceToPending(false); RESULTS.save(); }
	}

	public static void autoPass(Checklist l, Checklist.Item it) {
		RESULTS.set(l, it, Results.State.PASS, true, null);
		flash = "auto ✓ " + it.text();
		flashUntil = System.currentTimeMillis() + 3500;
	}

	public static int count(Checklist l, Results.State s) {
		int n = 0;
		for (Checklist.Item it : l.items()) if (RESULTS.state(l.id(), it.id()) == s) n++;
		return n;
	}

	public static void queueCommands(List<String> cmds) { COMMANDS.addAll(cmds); }

	/** Sends one queued command per call (the client sends them as chat commands, so cheats must be enabled). */
	public static void pumpCommands(MinecraftClient client) {
		if (COMMANDS.isEmpty() || client.player == null) return;
		String cmd = COMMANDS.poll();
		client.player.networkHandler.sendChatCommand(cmd.startsWith("/") ? cmd.substring(1) : cmd);
	}

	public static Identifier id(String path) { return Identifier.of(MOD_ID, path); }

	private Playtest() {}
}
