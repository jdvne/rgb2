package org.devines.briars.world;

import com.mojang.serialization.Codec;
import net.minecraft.block.BlockState;
import net.minecraft.block.MultifaceBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.devines.briars.ModBlocks;
import org.devines.briars.Thorns;
import org.devines.briars.block.KudzuBlock;

import java.util.ArrayList;
import java.util.List;

/**
 * A kudzu patch: starts on the ground at the origin (the surface under any trees) and grows {@link
 * Thorns#KUDZU_PATCH_STEPS} times from random kudzu within {@link Thorns#KUDZU_PATCH_RADIUS} blocks, so it carpets the
 * ground and climbs the nearest trunks.
 */
public class KudzuPatchFeature extends Feature<DefaultFeatureConfig> {
	public KudzuPatchFeature(Codec<DefaultFeatureConfig> codec) { super(codec); }

	@Override
	public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
		return generate(context.getWorld(), context.getOrigin(), context.getRandom());
	}

	public static boolean generate(StructureWorldAccess world, BlockPos origin, Random random) {
		KudzuBlock kudzu = (KudzuBlock) ModBlocks.KUDZU;
		BlockState seed = kudzu.withDirection(world.getBlockState(origin), world, origin, Direction.DOWN);
		if (seed == null || !(world.getBlockState(origin).isAir() || world.getBlockState(origin).isReplaceable())) return false;
		world.setBlockState(origin, seed, 2);
		List<BlockPos> grown = new ArrayList<>(List.of(origin));
		int r = Thorns.KUDZU_PATCH_RADIUS;
		for (int step = 0; step < Thorns.KUDZU_PATCH_STEPS; step++) {
			BlockPos from = grown.get(random.nextInt(grown.size()));
			BlockState before = world.getBlockState(from);
			if (!before.isOf(kudzu)) continue;
			if (!kudzu.growOnce(world, from, random)) continue;
			// remember any new kudzu next to where it grew from, if still inside the patch
			for (BlockPos p : BlockPos.iterate(from.add(-1, -1, -1), from.add(1, 1, 1))) {
				if (Math.abs(p.getX() - origin.getX()) > r || Math.abs(p.getZ() - origin.getZ()) > r || Math.abs(p.getY() - origin.getY()) > r + 4) continue;
				if (world.getBlockState(p).isOf(kudzu) && !grown.contains(p)) grown.add(p.toImmutable());
			}
		}
		return MultifaceBlock.hasDirection(world.getBlockState(origin), Direction.DOWN);
	}
}
