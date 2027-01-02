package org.devines.cmd_and_ctrl;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import org.devines.packcore.PackCore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** cmd-and-ctrl (command and control): small tweaks to how the game is controlled and set up. All of it happens on the client ({@code client/}). */
public class CmdAndCtrl implements ModInitializer {
	public static final String MOD_ID = "cmd_and_ctrl";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(MOD_ID)) return;
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, env) -> dispatcher.register(CommandManager.literal(MOD_ID)
			.requires(s -> s.hasPermissionLevel(2)).then(CommandManager.literal("selftest").executes(c -> Selftest.run(c.getSource())))));
		LOGGER.info("cmd-and-ctrl loaded");
	}
}
