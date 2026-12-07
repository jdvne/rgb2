package org.devines.briars.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;

/**
 * Kudzu over a bed, left by {@link org.devines.briars.KudzuBed} (nothing else can cover a bed). It sits in the block above
 * the bed and its model hangs down over the mattress and the sides. It doesn't grow; it goes with the bed, and shears clear it.
 */
public class KudzuShroudBlock extends Block {
	public static final MapCodec<KudzuShroudBlock> CODEC = createCodec(KudzuShroudBlock::new);
	/** Just the bottom of this block: where you'd click on the covered bed from above. */
	private static final VoxelShape SHAPE = Block.createCuboidShape(0, 0, 0, 16, 1, 16);

	public KudzuShroudBlock(Settings settings) { super(settings); }

	@Override
	protected MapCodec<KudzuShroudBlock> getCodec() { return CODEC; }

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) { return SHAPE; }

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) { return VoxelShapes.empty(); }

	@Override
	protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
		return world.getBlockState(pos.down()).getBlock() instanceof BedBlock;
	}

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction direction,
		BlockPos neighborPos, BlockState neighborState, Random random) {
		return direction == Direction.DOWN && !canPlaceAt(state, world, pos) ? Blocks.AIR.getDefaultState() : state;
	}
}
