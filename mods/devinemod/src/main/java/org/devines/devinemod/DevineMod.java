package org.devines.devinemod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import org.devines.devinemod.command.DevineCommand;
import org.devines.devinemod.recipe.ModRecipes;
import org.devines.packcore.PackCore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * DevineMod: squid and parrot meat, lithium ore, and the SPU power network (simple generator, copper dust wire,
 * machining table, burr mill, lithium batteries and the battery buffer). Numbers live in {@link Spu}.
 */
public class DevineMod implements ModInitializer {
	public static final String MOD_ID = "devinemod";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(MOD_ID)) return;
		ModComponents.register();
		ModBlocks.register();
		ModItems.register();
		ModScreens.register();
		ModRecipes.register();
		ModWorld.register();
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_WORLD_TICK.register(org.devines.devinemod.power.CopperWire::flush);
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> DevineCommand.register(dispatcher));
		LOGGER.info("DevineMod loaded");
	}
}
