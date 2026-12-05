package org.devines.devinemod;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.PlacedFeature;

/** Lithium ore in the overworld (extra in dry biomes). */
public final class ModWorld {
	public static final RegistryKey<PlacedFeature> LITHIUM_ORE = RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of(DevineMod.MOD_ID, "lithium_ore"));
	public static final RegistryKey<PlacedFeature> LITHIUM_ORE_DRY = RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of(DevineMod.MOD_ID, "lithium_ore_desert"));

	public static void register() {
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.UNDERGROUND_ORES, LITHIUM_ORE);
		BiomeModifications.addFeature(BiomeSelectors.includeByKey(BiomeKeys.DESERT).or(BiomeSelectors.tag(BiomeTags.IS_BADLANDS)).or(BiomeSelectors.tag(BiomeTags.IS_SAVANNA)),
			GenerationStep.Feature.UNDERGROUND_ORES, LITHIUM_ORE_DRY);
	}

	private ModWorld() {}
}
