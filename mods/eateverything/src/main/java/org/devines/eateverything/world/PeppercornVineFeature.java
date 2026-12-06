package org.devines.eateverything.world;

import com.mojang.serialization.Codec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.VineBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.devines.eateverything.ModBlocks;
import org.devines.eateverything.block.PeppercornVineBlock;

/**
 * Hangs a few peppercorn vines off the trees around the origin (the top of the canopy): for each try, goes down a column
 * until an air block sits against a tree trunk or leaves, puts a vine there and lets it hang 1-5 blocks.
 */
public class PeppercornVineFeature extends Feature<DefaultFeatureConfig> {
	public PeppercornVineFeature(Codec<DefaultFeatureConfig> codec) { super(codec); }

	@Override
	public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
		StructureWorldAccess world = context.getWorld();
		Random random = context.getRandom();
		BlockPos origin = context.getOrigin();
		int placed = 0;
		for (int t = 0; t < 6; t++) {
			BlockPos.Mutable p = origin.add(random.nextInt(7) - 3, 2, random.nextInt(7) - 3).mutableCopy();
			for (int dy = 0; dy < 28 && p.getY() > world.getBottomY(); dy++, p.move(Direction.DOWN)) {
				if (!world.isAir(p)) continue;
				Direction side = null;
				for (Direction d : Direction.Type.HORIZONTAL.getShuffled(random)) if (VineBlock.shouldConnectTo(world, p.offset(d), d)) { side = d; break; }
				if (side == null) continue;
				BlockState vine = ModBlocks.PEPPERCORN_VINE.getDefaultState().with(VineBlock.getFacingProperty(side), true)
					.with(PeppercornVineBlock.RIPE, random.nextInt(3) == 0);
				int length = 1 + random.nextInt(5);
				BlockPos.Mutable q = p.mutableCopy();
				for (int k = 0; k < length && world.isAir(q); k++, q.move(Direction.DOWN)) world.setBlockState(q, vine, Block.NOTIFY_LISTENERS);
				placed++;
				break;
			}
		}
		return placed > 0;
	}
}
