package org.devines.gunner;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.util.Identifier;
import org.devines.gunner.command.GunnerCommand;
import org.devines.gunner.mob.ModMobs;
import org.devines.gunner.move.Moves;
import org.devines.gunner.net.Net;
import org.devines.gunner.screen.SatchelScreenHandler;
import org.devines.gunner.shoot.Rewind;
import org.devines.gunner.shoot.Trigger;
import org.devines.gunner.wave.Waves;
import org.devines.gunner.world.ModStructures;
import org.devines.packcore.PackCore;
import org.devines.paratech.world.LibraryPoems;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Gunner: lead, guns and what they fire, and the Doglins. Design: docs/gunner.md; numbers: {@link Tuning}. */
public class Gunner implements ModInitializer {
	public static final String MOD_ID = "gunner";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) { return Identifier.of(MOD_ID, path); }

	/** Gunner is built of Rubies' and Paratech's things, so it is off when either is. Ask this, not {@code PackCore.isEnabled("gunner")}. */
	public static boolean enabled() { return PackCore.isEnabled(MOD_ID) && PackCore.isEnabled("rubies") && PackCore.isEnabled("paratech"); }

	@Override
	public void onInitialize() {
		if (!enabled()) {
			if (PackCore.isEnabled(MOD_ID)) LOGGER.warn("Gunner is off, because Rubies or Paratech is");
			return;
		}
		ModData.register();
		ModBlocks.register();
		ModMobs.register();
		ModItems.register();
		ModSounds.register();
		ModWorld.register();
		ModStructures.register();
		LibraryPoems.MORE.add("book.gunner.poems.outpost");
		Enchants.register();
		Net.register();
		SatchelScreenHandler.register();
		Trigger.register();
		Rewind.register();
		Moves.register();
		Waves.register();
		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> GunnerCommand.register(dispatcher));
		LOGGER.info("Gunner loaded");
	}
}
