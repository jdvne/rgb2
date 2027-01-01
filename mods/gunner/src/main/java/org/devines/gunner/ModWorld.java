package org.devines.gunner;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.PlacedFeature;

/** Lead ore, all over the Overworld below y 80. */
public final class ModWorld {
	public static final RegistryKey<PlacedFeature> LEAD_ORE = RegistryKey.of(RegistryKeys.PLACED_FEATURE, Gunner.id("lead_ore"));

	static void register() { BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.UNDERGROUND_ORES, LEAD_ORE); }

	private ModWorld() {}
}
