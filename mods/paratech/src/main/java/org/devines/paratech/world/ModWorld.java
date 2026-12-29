package org.devines.paratech.world;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.structure.StructureType;
import org.devines.paratech.Paratech;

import java.util.List;

/** Worldgen registration. Where and how often is data: {@code data/paratech/worldgen}. */
public final class ModWorld {
	public static final StructureType<BuiltStructure> BUILT = Registry.register(Registries.STRUCTURE_TYPE, Paratech.id("built"), () -> BuiltStructure.CODEC);
	public static final StructurePieceType BUILT_PIECE = Registry.register(Registries.STRUCTURE_PIECE, Paratech.id("built"), (StructurePieceType) (context, nbt) -> new BuiltPiece(nbt));
	public static final Feature<DefaultFeatureConfig> DEAD_SMALL_DRONE = Registry.register(Registries.FEATURE, Paratech.id("dead_small_drone"), new SmallDroneFeature());
	public static final Feature<DefaultFeatureConfig> DRONE_SCRAP = Registry.register(Registries.FEATURE, Paratech.id("drone_scrap"), new DroneScrapFeature());
	public static final Feature<DefaultFeatureConfig> DEAD_LARGE_DRONE = Registry.register(Registries.FEATURE, Paratech.id("dead_large_drone"), new LargeDroneFeature());
	public static final Feature<DefaultFeatureConfig> GLYPHS = Registry.register(Registries.FEATURE, Paratech.id("cognitohazard_glyphs"), new GlyphFeature());

	public static void register() {
		// last of all, so nothing generated later takes the wall away
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.TOP_LAYER_MODIFICATION, RegistryKey.of(RegistryKeys.PLACED_FEATURE, Paratech.id("cognitohazard_glyphs")));
		for (String f : List.of("dead_small_drone", "drone_scrap"))
			BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Feature.UNDERGROUND_ORES, RegistryKey.of(RegistryKeys.PLACED_FEATURE, Paratech.id(f)));
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), LargeDroneFeature.STEP, RegistryKey.of(RegistryKeys.PLACED_FEATURE, Paratech.id("dead_large_drone")));
	}

	private ModWorld() {}
}
