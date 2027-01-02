package org.devines.cmd_and_ctrl.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.devines.cmd_and_ctrl.CmdAndCtrl;
import org.devines.cmd_and_ctrl.Preferences;
import org.devines.cmd_and_ctrl.Setting;
import org.devines.cmd_and_ctrl.Spot;
import org.devines.packcore.PackCore;

public class CmdAndCtrlClient implements ClientModInitializer {
	private static final int WIDTH = 204, HEIGHT = 20;
	/** After the other mods have put their buttons on the screen. */
	private static final Identifier LATE = Identifier.of(CmdAndCtrl.MOD_ID, "late");
	private static Preferences preferences;

	@Override
	public void onInitializeClient() {
		if (!PackCore.isEnabled(CmdAndCtrl.MOD_ID)) return;
		ScreenEvents.AFTER_INIT.addPhaseOrdering(Event.DEFAULT_PHASE, LATE);
		ScreenEvents.AFTER_INIT.register(LATE, (client, screen, width, height) -> {
			if (screen instanceof GameMenuScreen menu && menu.shouldShowMenu()) addButton(client, screen);
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) -> dispatcher.register(ClientCommandManager.literal("cmdandctrl").executes(c -> {
			Preferences p = preferences(c.getSource().getClient());
			c.getSource().sendFeedback(Text.translatable(p.switched() ? "command.cmd_and_ctrl.on" : "command.cmd_and_ctrl.off"));
			for (Setting s : p.settings()) if (s.get() != null) {
				String saved = p.switched() ? p.saved().get(s.id()) : null;
				c.getSource().sendFeedback(Text.literal(s.id() + ": " + s.get() + (saved == null ? "" : " (" + saved + ")")));
			}
			return 1;
		})));
	}

	/** Made when first needed: by then every mod has its keys and settings. */
	private static Preferences preferences(MinecraftClient client) {
		if (preferences == null) preferences = new Preferences(FabricLoader.getInstance().getConfigDir().resolve(CmdAndCtrl.MOD_ID + ".json"), DevineSettings.all(client.options), CmdAndCtrl.LOGGER::warn);
		return preferences;
	}

	private static void addButton(MinecraftClient client, Screen screen) {
		Preferences p = preferences(client);
		var buttons = Screens.getButtons(screen);
		Spot at = Spot.free(screen.width, screen.height, WIDTH, HEIGHT, buttons.stream().filter(b -> b.visible).map(b -> new Spot(b.getX(), b.getY(), b.getWidth(), b.getHeight())).toList());
		buttons.add(ButtonWidget.builder(Text.translatable(p.switched() ? "menu.cmd_and_ctrl.revert" : "menu.cmd_and_ctrl.switch"), b -> {
			if (p.switched()) p.revert(); else p.switchOver();
			DevineSettings.done(client);
		}).dimensions(at.x(), at.y(), WIDTH, HEIGHT).build());
	}
}
