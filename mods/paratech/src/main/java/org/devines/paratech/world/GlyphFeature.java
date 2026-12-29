package org.devines.paratech.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Tuning;
import org.devines.paratech.memetic.GlyphBlock;

import java.util.List;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/** Class F glyphs on cave walls of plain stone and deepslate, a chunk at a time. The deeper, the more. */
public class GlyphFeature extends Feature<DefaultFeatureConfig> {
	public GlyphFeature() { super(DefaultFeatureConfig.CODEC); }

	@Override
	public boolean generate(FeatureContext<DefaultFeatureConfig> context) { return scatter(context.getWorld(), new ChunkPos(context.getOrigin()), context.getRandom(), Tuning.GLYPH_TRIES) > 0; }

	/** The chance that a good spot at this height gets a glyph. */
	public static double chance(int y, int bottom) { return chance(y, bottom, Tuning.GLYPH_THIN); }

	/** The same, if they are at their fewest from {@code thin} up. */
	public static double chance(int y, int bottom, int thin) {
		return MathHelper.clampedMap(y, bottom, thin, Tuning.GLYPH_CHANCE_LOW, Tuning.GLYPH_CHANCE_HIGH);
	}

	/** The only blocks a glyph grows on by itself. */
	public static boolean wall(BlockState state) { return state.isOf(Blocks.STONE) || state.isOf(Blocks.DEEPSLATE); }

	/** Below the ground, with something over it. A world that is already there keeps no worldgen heightmap. */
	public static boolean covered(StructureWorldAccess world, BlockPos at) {
		return at.getY() <= world.getTopY(world instanceof ServerWorld ? Heightmap.Type.OCEAN_FLOOR : Heightmap.Type.OCEAN_FLOOR_WG, at.getX(), at.getZ()) - Tuning.GLYPH_COVER;
	}

	private static final List<Block> KINDS = ModBlocks.glyphs('F');

	/** Try so many spots in a chunk; returns how many glyphs that made. */
	public static int scatter(StructureWorldAccess world, ChunkPos chunk, Random random, int tries) {
		return scatter(world, chunk, random, tries, Tuning.GLYPH_TOP, r -> KINDS.get(r.nextInt(KINDS.size())), at -> covered(world, at) ? chance(at.getY(), world.getBottomY()) : 0);
	}

	/** The same below {@code top}, with a say in which glyphs, and in how likely one is at a good spot. */
	public static int scatter(StructureWorldAccess world, ChunkPos chunk, Random random, int tries, int top, Function<Random, Block> kind, ToDoubleFunction<BlockPos> chance) {
		int made = 0, bottom = world.getBottomY();
		BlockPos.Mutable at = new BlockPos.Mutable();
		for (int i = 0; i < tries; i++) {
			at.set(chunk.getStartX() + random.nextInt(16), bottom + random.nextInt(top - bottom), chunk.getStartZ() + random.nextInt(16));
			BlockState there = world.getBlockState(at);
			if (!there.isAir() || random.nextDouble() >= chance.applyAsDouble(at)) continue;
			for (Direction out : Direction.Type.HORIZONTAL.getShuffled(random)) {
				if (!wall(world.getBlockState(at.offset(out.getOpposite())))) continue;
				world.setBlockState(at, kind.apply(random).getDefaultState().with(GlyphBlock.FACING, out), Block.NOTIFY_LISTENERS);
				made++;
				break;
			}
		}
		return made;
	}
}
