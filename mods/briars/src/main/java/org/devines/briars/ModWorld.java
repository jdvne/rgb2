package org.devines.briars;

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
import org.devines.briars.world.KudzuPatchFeature;

import java.util.List;

/**
 * Thistle patches (all over the overworld), briar patches (each briar in its own biomes, {@link Briar#biomes}), kudzu patches in warm, wet forests and quicksand pools in jungles. Rarity and
 * patch size are in the placed- and configured-feature JSON ({@code <bush>_patch}, {@code kudzu_patch}).
 */
public final class ModWorld {
	public static final Feature<DefaultFeatureConfig> KUDZU_PATCH_FEATURE = Registry.register(Registries.FEATURE,
		Identifier.of(Briars.MOD_ID, "kudzu_patch"), new KudzuPatchFeature(DefaultFeatureConfig.CODEC));

	public static final RegistryKey<PlacedFeature> KUDZU_PATCH = placed("kudzu_patch");
	public static final RegistryKey<PlacedFeature> THISTLE_PATCH = placed("thistle_patch");
	public static final List<net.minecraft.registry.RegistryKey<net.minecraft.world.biome.Biome>> KUDZU_BIOMES = List.of(BiomeKeys.JUNGLE,
		BiomeKeys.SPARSE_JUNGLE, BiomeKeys.BAMBOO_JUNGLE, BiomeKeys.SWAMP, BiomeKeys.MANGROVE_SWAMP, BiomeKeys.DARK_FOREST);

	public static final Feature<DefaultFeatureConfig> QUICKSAND_POOL_FEATURE = Registry.register(Registries.FEATURE,
		Identifier.of(Briars.MOD_ID, "quicksand_pool"), new org.devines.briars.world.QuicksandPoolFeature(DefaultFeatureConfig.CODEC));
	public static final RegistryKey<PlacedFeature> QUICKSAND_POOL = placed("quicksand_pool");
	public static final List<RegistryKey<net.minecraft.world.biome.Biome>> QUICKSAND_BIOMES = List.of(BiomeKeys.JUNGLE, BiomeKeys.SPARSE_JUNGLE, BiomeKeys.BAMBOO_JUNGLE);
	/** Early on: the ground is there, but no structures, trees or plants yet. */
	public static final GenerationStep.Feature QUICKSAND_STEP = GenerationStep.Feature.LAKES;

	public static RegistryKey<PlacedFeature> briarPatch(Briar b) { return placed(b.bush + "_patch"); }

	public static RegistryKey<ConfiguredFeature<?, ?>> configured(String name) {
		return RegistryKey.of(RegistryKeys.CONFIGURED_FEATURE, Identifier.of(Briars.MOD_ID, name));
	}

	private static RegistryKey<PlacedFeature> placed(String name) {
		return RegistryKey.of(RegistryKeys.PLACED_FEATURE, Identifier.of(Briars.MOD_ID, name));
	}

	static void register() {
		for (Briar b : Briar.values())
			BiomeModifications.addFeature(BiomeSelectors.includeByKey(b.biomes), GenerationStep.Feature.VEGETAL_DECORATION, briarPatch(b));
		// thistles: the commonest briar, on grass anywhere in the overworld
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.VEGETAL_DECORATION, THISTLE_PATCH);
		BiomeModifications.addFeature(BiomeSelectors.includeByKey(KUDZU_BIOMES), GenerationStep.Feature.VEGETAL_DECORATION, KUDZU_PATCH);
		BiomeModifications.addFeature(BiomeSelectors.includeByKey(QUICKSAND_BIOMES), QUICKSAND_STEP, QUICKSAND_POOL);
	}

	private ModWorld() {}
}
