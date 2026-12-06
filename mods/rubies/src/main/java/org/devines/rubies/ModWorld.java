package org.devines.rubies;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.PlacedFeature;

/** Lithium ore in the overworld (extra in dry biomes), and ruby ore in rare, dense patches deep down. */
public final class ModWorld {
	public static final RegistryKey<PlacedFeature> LITHIUM_ORE = RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of(Rubies.MOD_ID, "lithium_ore"));
	public static final RegistryKey<PlacedFeature> LITHIUM_ORE_DRY = RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of(Rubies.MOD_ID, "lithium_ore_desert"));

	/** A random_patch of small ruby veins packed into about 9×5×9 blocks: one patch every ~8 chunks, below y 32. */
	public static final RegistryKey<PlacedFeature> RUBY_ORE_PATCH = RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of(Rubies.MOD_ID, "ruby_ore_patch"));

	public static void register() {
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.UNDERGROUND_ORES, RUBY_ORE_PATCH);
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.UNDERGROUND_ORES, LITHIUM_ORE);
		BiomeModifications.addFeature(BiomeSelectors.includeByKey(BiomeKeys.DESERT).or(BiomeSelectors.tag(BiomeTags.IS_BADLANDS)).or(BiomeSelectors.tag(BiomeTags.IS_SAVANNA)),
			GenerationStep.Feature.UNDERGROUND_ORES, LITHIUM_ORE_DRY);
	}

	private ModWorld() {}
}
