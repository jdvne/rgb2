package org.devines.paratech.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.Map;

/** A dead small drone: buried in solid stone, or if the spot is in a cave, lying on its floor. */
public class SmallDroneFeature extends Feature<DefaultFeatureConfig> {
	public SmallDroneFeature() { super(DefaultFeatureConfig.CODEC); }

	@Override
	public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
		StructureWorldAccess world = context.getWorld();
		BlockPos.Mutable at = context.getOrigin().mutableCopy();
		if (at.getY() > world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, at.getX(), at.getZ()) - 8) return false;
		int fall = 0;
		while (world.getBlockState(at).isAir() && fall++ < 24) at.move(0, -1, 0);
		if (!natural(world.getBlockState(at))) return false;
		return place(world, fall > 0 ? at.up(2) : at.toImmutable(), context.getRandom().nextLong());
	}

	/** Put one with its middle at {@code at}; it only takes the place of air, water and natural stone. */
	public static boolean place(StructureWorldAccess world, BlockPos at, long seed) {
		boolean any = false;
		for (Map.Entry<BlockPos, BlockState> e : Drones.small(seed).entrySet()) {
			BlockPos p = at.add(e.getKey());
			BlockState there = world.getBlockState(p);
			if (!(there.isAir() || there.isOf(Blocks.WATER) || natural(there))) continue;
			world.setBlockState(p, e.getValue(), Block.NOTIFY_LISTENERS);
			any = true;
		}
		return any;
	}

	private static boolean natural(BlockState s) { return s.isIn(BlockTags.BASE_STONE_OVERWORLD) || s.isIn(BlockTags.DIRT) || s.isOf(Blocks.GRAVEL) || s.isOf(Blocks.DRIPSTONE_BLOCK); }
}
