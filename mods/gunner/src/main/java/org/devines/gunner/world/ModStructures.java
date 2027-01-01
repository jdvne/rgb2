package org.devines.gunner.world;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;
import org.devines.gunner.Gunner;

public final class ModStructures {
	public static final StructureType<Outpost> OUTPOST = Registry.register(Registries.STRUCTURE_TYPE, Gunner.id("outpost"), () -> Outpost.CODEC);
	public static final StructurePieceType PIECE = Registry.register(Registries.STRUCTURE_PIECE, Gunner.id("outpost"), (StructurePieceType) (context, nbt) -> new OutpostPiece(nbt));
	public static final RegistryKey<Structure> OUTPOST_KEY = RegistryKey.of(RegistryKeys.STRUCTURE, Gunner.id("outpost"));
	/** Every biome of the Overworld that is land. */
	public static final TagKey<Biome> HAS_OUTPOST = TagKey.of(RegistryKeys.BIOME, Gunner.id("has_structure/outpost"));

	/** Loads the class. */
	public static void register() {}

	private ModStructures() {}
}
