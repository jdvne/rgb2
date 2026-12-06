package org.devines.eateverything;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.PlacedFeature;
import org.devines.eateverything.world.PeppercornVineFeature;

/**
 * Wild mustard (a patch every ~10 chunks) and wild cabbage (every ~28) on grass anywhere in the overworld, and peppercorn
 * vines on the trees of the biomes where vanilla vines grow (jungles and swamps). The numbers are in the placed-feature JSON.
 */
public final class ModWorld {
	public static final Feature<DefaultFeatureConfig> PEPPERCORN_VINES = Registry.register(Registries.FEATURE,
		Identifier.of(EatEverything.MOD_ID, "peppercorn_vines"), new PeppercornVineFeature(DefaultFeatureConfig.CODEC));

	public static final RegistryKey<PlacedFeature> WILD_MUSTARD = placed("wild_mustard");
	public static final RegistryKey<PlacedFeature> WILD_CABBAGE = placed("wild_cabbage");
	public static final RegistryKey<PlacedFeature> PEPPERCORN_VINE = placed("peppercorn_vines");

	public static RegistryKey<ConfiguredFeature<?, ?>> configured(String name) {
		return RegistryKey.of(RegistryKeys.CONFIGURED_FEATURE, Identifier.of(EatEverything.MOD_ID, name));
	}

	private static RegistryKey<PlacedFeature> placed(String name) {
		return RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of(EatEverything.MOD_ID, name));
	}

	static void register() {
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.VEGETAL_DECORATION, WILD_MUSTARD);
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.VEGETAL_DECORATION, WILD_CABBAGE);
		BiomeModifications.addFeature(BiomeSelectors.includeByKey(BiomeKeys.JUNGLE, BiomeKeys.SPARSE_JUNGLE, BiomeKeys.BAMBOO_JUNGLE,
			BiomeKeys.SWAMP, BiomeKeys.MANGROVE_SWAMP), GenerationStep.Feature.VEGETAL_DECORATION, PEPPERCORN_VINE);
	}

	private ModWorld() {}
}
