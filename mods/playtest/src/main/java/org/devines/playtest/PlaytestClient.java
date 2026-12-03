package org.devines.playtest;

import com.google.gson.JsonParser;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import org.devines.packcore.PackCore;
import org.lwjgl.glfw.GLFW;

import java.io.Reader;
import java.util.Comparator;
import java.util.Map;

/**
 * Dev-only in-game playtest checklist. Keys (rebindable under Controls > Playtest):
 * Y pass, N fail (+note), comma skip, [ ] move, ' run the item's setup commands, ; edit note, U choose list, \ hide panel.
 */
public class PlaytestClient implements ClientModInitializer {
	private static final String CATEGORY = "key.categories.playtest";
	private static KeyBinding key(String name, int code) { return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.playtest." + name, code, CATEGORY)); }

	@Override
	public void onInitializeClient() {
		if (!PackCore.isEnabled(Playtest.MOD_ID)) return;
		KeyBinding pass = key("pass", GLFW.GLFW_KEY_Y), fail = key("fail", GLFW.GLFW_KEY_N), skip = key("skip", GLFW.GLFW_KEY_COMMA);
		KeyBinding prev = key("prev", GLFW.GLFW_KEY_LEFT_BRACKET), next = key("next", GLFW.GLFW_KEY_RIGHT_BRACKET);
		KeyBinding run = key("run", GLFW.GLFW_KEY_APOSTROPHE), note = key("note", GLFW.GLFW_KEY_SEMICOLON);
		KeyBinding lists = key("lists", GLFW.GLFW_KEY_U), hide = key("hide", GLFW.GLFW_KEY_BACKSLASH);

		Playtest.RESULTS.load();
		ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override public Identifier getFabricId() { return Playtest.id("checklists"); }

			@Override public void reload(ResourceManager manager) { loadChecklists(manager); }
		});
		PackCore.onSignal(Playtest::onSignal);
		HudRenderCallback.EVENT.register((ctx, tickCounter) -> PlaytestHud.render(ctx));

		// the playtest window opens maximized (not fullscreen), so the checklist and GUIs have room
		ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
			if (!mc.getWindow().isFullscreen()) GLFW.glfwMaximizeWindow(mc.getWindow().getHandle());
		});

		int[] tick = {0};
		KeyBinding[] all = {pass, fail, skip, prev, next, run, note, lists, hide};
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			// Keybinds can still register while a screen (like the note box) is open, so typing "n", "y", "u", ";" ... would
			// trigger them and reset the screen. While any screen is open: discard the presses and do nothing.
			if (mc.currentScreen != null) {
				for (KeyBinding k : all) while (k.wasPressed()) { /* discard */ }
				Playtest.pumpCommands(mc);
				return;
			}
			while (pass.wasPressed()) Playtest.mark(Results.State.PASS);
			while (skip.wasPressed()) Playtest.mark(Results.State.SKIP);
			while (fail.wasPressed()) {
				Playtest.mark(Results.State.FAIL);
				if (Playtest.current() != null && Playtest.currentItem() != null) mc.setScreen(new NoteScreen(Playtest.current(), Playtest.currentItem()));
			}
			while (note.wasPressed()) if (Playtest.current() != null && Playtest.currentItem() != null) mc.setScreen(new NoteScreen(Playtest.current(), Playtest.currentItem()));
			while (prev.wasPressed()) Playtest.move(-1);
			while (next.wasPressed()) Playtest.move(1);
			while (hide.wasPressed()) Playtest.hudVisible = !Playtest.hudVisible;
			while (lists.wasPressed()) mc.setScreen(new ListScreen());
			while (run.wasPressed()) {
				Checklist.Item it = Playtest.currentItem();
				if (it != null) { Playtest.queueCommands(it.run()); if (!it.run().isEmpty()) { Playtest.flash = "ran " + it.run().size() + " command(s)"; Playtest.flashUntil = System.currentTimeMillis() + 2000; } }
			}
			if (++tick[0] % 4 == 0) Playtest.pumpCommands(mc);
			if (tick[0] % 10 == 0) AutoChecks.tick(mc);
		});
	}

	private static void loadChecklists(ResourceManager manager) {
		Playtest.LISTS.clear();
		Map<Identifier, Resource> found = manager.findResources("playtest", id -> id.getPath().endsWith(".json"));
		for (var e : found.entrySet()) {
			Identifier rid = e.getKey();
			String name = rid.getPath().substring("playtest/".length(), rid.getPath().length() - ".json".length());
			try (Reader r = e.getValue().getReader()) {
				Playtest.LISTS.add(Checklist.parse(rid.getNamespace() + ":" + name, JsonParser.parseReader(r).getAsJsonObject()));
			} catch (Exception ex) {
				Playtest.LOGGER.error("Bad playtest checklist {}", rid, ex);
			}
		}
		Playtest.LISTS.sort(Comparator.comparing(Checklist::id));
		Playtest.LOGGER.info("Loaded {} playtest checklist(s): {}", Playtest.LISTS.size(), Playtest.LISTS.stream().map(Checklist::id).toList());
		if (Playtest.current() != null) Playtest.advanceToPending(false);
	}
}
