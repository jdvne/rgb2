package org.devines.briars.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CactusBlock;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/**
 * A cactus with its thorns cut off (by {@link org.devines.briars.Harvest}): it hurts nothing, and is otherwise a cactus. Its age counts toward
 * having its thorns again, which makes it a vanilla cactus. It drops itself, and placed again it starts from zero, so nothing gives thorns
 * faster than waiting. {@code mixin/CactusBlockMixin} lets the two stand on each other and count as one column.
 */
public class DethornedCactusBlock extends CactusBlock {
	private static final MapCodec<CactusBlock> CODEC = createCodec(DethornedCactusBlock::new);

	public DethornedCactusBlock(Settings settings) { super(settings); }

	@Override
	public MapCodec<CactusBlock> getCodec() { return CODEC; }

	/** Counts wherever it is in the column. On the tick its thorns are back, it also grows a block if a cactus there would have. */
	@Override
	protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		int age = state.get(AGE);
		if (age < MAX_AGE) {
			world.setBlockState(pos, state.with(AGE, age + 1), Block.NO_REDRAW);
			return;
		}
		BlockState ripe = Blocks.CACTUS.getDefaultState().with(AGE, MAX_AGE);
		world.setBlockState(pos, ripe, Block.NOTIFY_ALL);
		ripe.randomTick(world, pos, random);
		// it had no room to grow: that growth isn't saved up for later
		if (world.getBlockState(pos).equals(ripe)) world.setBlockState(pos, Blocks.CACTUS.getDefaultState(), Block.NO_REDRAW);
	}

	@Override
	protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {}
}
