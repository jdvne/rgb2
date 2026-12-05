package org.devines.cheloniculture.climate;

import net.minecraft.block.BlockState;
import net.minecraft.block.Stainable;
import net.minecraft.item.DyeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.devines.cheloniculture.genetics.TurtleType;
import org.jetbrains.annotations.Nullable;

/**
 * What a turtle (or a machine holding turtles) has around it: the biome and its climate, and the color of the light. Built
 * from the world for a wild turtle ({@link #at}) or from a machine's slots ({@link #machine}).
 *
 * @param biome  the biome id, or null if unknown
 * @param nether a Nether biome (tag, so modded ones count)
 * @param light  colored light: stained glass overhead in the wild, the lamp dye in a climate machine; null for plain light
 */
public record Conditions(@Nullable Identifier biome, ClimateFamily family, boolean nether, @Nullable DyeColor light) {
	/** How far up stained glass colors a wild turtle's light. */
	public static final int LIGHT_REACH = 16;

	public static Conditions of(@Nullable RegistryEntry<Biome> biome, @Nullable DyeColor light) {
		if (biome == null) return new Conditions(null, ClimateFamily.NONE, false, light);
		return new Conditions(biome.getKey().map(k -> k.getValue()).orElse(null), ClimateFamily.of(biome), biome.isIn(BiomeTags.IS_NETHER), light);
	}

	/** A wild turtle at {@code pos}. */
	public static Conditions at(World world, BlockPos pos) { return of(world.getBiome(pos), lightAbove(world, pos)); }

	/** A machine: the sampled biome (or, with no sample, the real biome where it stands) and the lamp dye. */
	public static Conditions machine(World world, BlockPos pos, @Nullable Identifier sample, ItemStack lamp) {
		RegistryEntry<Biome> biome = sample == null ? world.getBiome(pos)
			: world.getRegistryManager().getOrThrow(RegistryKeys.BIOME).getEntry(sample).map(e -> (RegistryEntry<Biome>) e).orElse(null);
		return of(biome, lamp.getItem() instanceof DyeItem d ? d.getColor() : null);
	}

	public double factor(TurtleType type) { return Habitat.factor(type, family); }

	/** The first block above that isn't air: stained glass (block or pane) colors the light, anything else blocks it. */
	public static @Nullable DyeColor lightAbove(World world, BlockPos pos) {
		BlockPos.Mutable p = pos.mutableCopy();
		for (int i = 1; i <= LIGHT_REACH; i++) {
			p.move(0, 1, 0);
			BlockState s = world.getBlockState(p);
			if (s.isAir()) continue;
			if (s.getBlock() instanceof Stainable glass) return glass.getColor();
			if (!s.isOpaque() && s.getCollisionShape(world, p).isEmpty()) continue; // grass, flowers, water
			return null;
		}
		return null;
	}
}
