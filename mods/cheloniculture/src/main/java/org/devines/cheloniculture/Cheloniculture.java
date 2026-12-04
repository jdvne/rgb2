package org.devines.cheloniculture;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import org.devines.cheloniculture.automation.ModAutomation;
import org.devines.cheloniculture.command.ChelonicultureCommand;
import org.devines.packcore.PackCore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Cheloniculture implements ModInitializer {
	public static final String MOD_ID = "cheloniculture";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(MOD_ID)) return;
		ModAttachments.init();
		ModPotions.register();
		ModScreens.register();
		ModBlocks.register();
		ModComponents.register();
		ModAutomation.register();
		ModItems.register();
		org.devines.cheloniculture.item.GeneEdit.register();
		org.devines.cheloniculture.world.ModStructures.register();
		TurtleHooks.register();
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> ChelonicultureCommand.register(dispatcher));
		LOGGER.info("Cheloniculture loaded");
	}
}
