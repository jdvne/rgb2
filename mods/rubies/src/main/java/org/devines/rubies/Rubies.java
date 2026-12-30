package org.devines.rubies;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import org.devines.rubies.command.RubiesCommand;
import org.devines.rubies.recipe.ModRecipes;
import org.devines.packcore.PackCore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Rubies (called DevineMod until 0.11.0): rubies, lithium ore, and the SPU power network (simple generator, copper dust wire,
 * machining table, burr mill, lithium batteries and the battery buffer). Numbers live in {@link Spu}.
 */
public class Rubies implements ModInitializer {
	public static final String MOD_ID = "rubies";
	/** The id before the rename; {@code mixin/RenamedNamespaceMixin} maps it to {@link #MOD_ID} so old worlds load. */
	public static final String OLD_ID = "devinemod";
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
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_WORLD_TICK.register(org.devines.rubies.power.CopperWire::flush);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_LOAD.register(org.devines.rubies.power.CopperWire::chunkLoaded);
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> RubiesCommand.register(dispatcher));
		LOGGER.info("Rubies loaded");
	}
}
