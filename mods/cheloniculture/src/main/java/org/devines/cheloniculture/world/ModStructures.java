package org.devines.cheloniculture.world;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.structure.StructureType;
import org.devines.cheloniculture.Cheloniculture;

/**
 * Worldgen registration: the structure type and piece behind every Cheloniculture structure, and the loot function that
 * gives nest eggs their parents. The structures themselves (where, how often) are data: {@code data/cheloniculture/worldgen}.
 */
public final class ModStructures {
	public static final StructureType<RuinStructure> RUIN = Registry.register(Registries.STRUCTURE_TYPE,
		Identifier.of(Cheloniculture.MOD_ID, "ruin"), () -> RuinStructure.CODEC);
	public static final StructurePieceType RUIN_PIECE = Registry.register(Registries.STRUCTURE_PIECE,
		Identifier.of(Cheloniculture.MOD_ID, "ruin"), (StructurePieceType) (context, nbt) -> new RuinPiece(nbt));

	public static void register() {
		Registry.register(Registries.LOOT_FUNCTION_TYPE, Identifier.of(Cheloniculture.MOD_ID, "nest_parents"), NestEggs.LootFunction.TYPE);
		Registry.register(Registries.LOOT_FUNCTION_TYPE, Identifier.of(Cheloniculture.MOD_ID, "egg_clutch"), NestEggs.ClutchFunction.TYPE);
	}

	private ModStructures() {}
}
