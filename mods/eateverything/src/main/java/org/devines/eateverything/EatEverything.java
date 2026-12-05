package org.devines.eateverything;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import org.devines.packcore.PackCore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Eat Everything: meat from mobs that never fed anyone (squid and parrots so far). */
public class EatEverything implements ModInitializer {
	public static final String MOD_ID = "eateverything";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(MOD_ID)) return;
		ModFoods.register();
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, env) -> EatCommand.register(dispatcher));
		LOGGER.info("Eat Everything loaded");
	}
}
