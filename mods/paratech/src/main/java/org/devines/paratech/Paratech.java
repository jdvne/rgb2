package org.devines.paratech;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.util.Identifier;
import org.devines.packcore.PackCore;
import org.devines.paratech.bridge.BridgeTrails;
import org.devines.paratech.heart.HeartThings;
import org.devines.paratech.machine.Blueprints;
import org.devines.paratech.command.ParatechCommand;
import org.devines.paratech.command.StairWalker;
import org.devines.paratech.memetic.AmnesiaWorms;
import org.devines.paratech.memetic.Cognitohazards;
import org.devines.paratech.mob.ModMobs;
import org.devines.paratech.power.ElectronumWire;
import org.devines.paratech.power.Power;
import org.devines.paratech.recipe.ModRecipes;
import org.devines.paratech.thaumaturgy.Blasts;
import org.devines.paratech.tube.TubeShow;
import org.devines.paratech.world.SealedChamber;
import org.devines.paratech.world.StairLift;
import org.devines.paratech.world.ModWorld;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Paratech, designed by Noah (Blu90): anomalous materials, machines and power. Design: docs/paratech.md; numbers: {@link Rf}. */
public class Paratech implements ModInitializer {
	public static final String MOD_ID = "paratech";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) { return Identifier.of(MOD_ID, path); }

	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(MOD_ID)) return;
		ModComponents.register();
		ModBlocks.register();
		ModItems.register();
		ModMobs.register();
		ModScreens.register();
		ModRecipes.register();
		ModWorld.register();
		Feat.register();
		Power.CARRIERS.add(new ElectronumWire());
		TubeShow.register();
		BridgeTrails.register();
		Blueprints.register();
		StairLift.register();
		StairWalker.register();
		SealedChamber.register();
		Cognitohazards.register();
		Blasts.register();
		HeartThings.register();
		AmnesiaWorms.register();
		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> ParatechCommand.register(dispatcher));
		LOGGER.info("Paratech loaded");
	}
}
