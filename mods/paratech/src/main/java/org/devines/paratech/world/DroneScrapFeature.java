package org.devines.paratech.world;

import net.minecraft.block.Block;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.devines.paratech.ModBlocks;

/** One or two drone blocks among the bedrock (never in place of it). */
public class DroneScrapFeature extends Feature<DefaultFeatureConfig> {
	/** Layers from the bottom that have bedrock in them. */
	public static final int LAYERS = 5;

	public DroneScrapFeature() { super(DefaultFeatureConfig.CODEC); }

	@Override
	public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
		StructureWorldAccess world = context.getWorld();
		Random random = context.getRandom();
		// the lowest layer is all bedrock: start above it, and take the first stone in the column
		BlockPos at = context.getOrigin().withY(world.getBottomY() + 1 + random.nextInt(LAYERS - 1));
		for (int i = 0; i < LAYERS && !put(world, at, random); i++) {
			at = at.up();
			if (at.getY() >= world.getBottomY() + LAYERS) return false;
		}
		if (random.nextBoolean()) {
			BlockPos next = at.offset(Direction.random(random));
			if (next.getY() < world.getBottomY() + LAYERS) put(world, next, random);
		}
		return true;
	}

	private static boolean put(StructureWorldAccess world, BlockPos pos, Random random) {
		if (!world.getBlockState(pos).isIn(BlockTags.BASE_STONE_OVERWORLD)) return false;
		return world.setBlockState(pos, (random.nextInt(10) < 7 ? ModBlocks.DEEPSLATE_EMBEDDED_DRONE_SHELL : ModBlocks.DEEPSLATE_EMBEDDED_DRONE_COMPONENT).getDefaultState(), Block.NOTIFY_LISTENERS);
	}
}
