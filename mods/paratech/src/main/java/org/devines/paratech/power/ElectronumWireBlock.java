package org.devines.paratech.power;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ConnectingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;

/** A cable that joins wires and powered machines on its six sides. What it carries is worked out in {@link ElectronumWire}. */
public class ElectronumWireBlock extends Block {
	private static final VoxelShape[] SHAPES = new VoxelShape[64];

	static {
		for (int mask = 0; mask < 64; mask++) {
			VoxelShape s = Block.createCuboidShape(6, 6, 6, 10, 10, 10);
			for (Direction d : Direction.values()) if ((mask >> d.getId() & 1) == 1) {
				double[] lo = {6, 6, 6}, hi = {10, 10, 10};
				int a = d.getAxis().ordinal();
				if (d.getDirection() == Direction.AxisDirection.POSITIVE) hi[a] = 16; else lo[a] = 0;
				s = VoxelShapes.union(s, Block.createCuboidShape(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]));
			}
			SHAPES[mask] = s;
		}
	}

	public ElectronumWireBlock(Settings settings) {
		super(settings);
		BlockState s = getDefaultState();
		for (Direction d : Direction.values()) s = s.with(side(d), false);
		setDefaultState(s);
	}

	private static BooleanProperty side(Direction d) { return ConnectingBlock.FACING_PROPERTIES.get(d); }

	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { for (Direction d : Direction.values()) builder.add(side(d)); }

	private BlockState joined(BlockState state, BlockView world, BlockPos pos) {
		for (Direction d : Direction.values()) state = state.with(side(d), ElectronumWire.joins(world.getBlockState(pos.offset(d))));
		return state;
	}

	@Override public BlockState getPlacementState(ItemPlacementContext ctx) { return joined(getDefaultState(), ctx.getWorld(), ctx.getBlockPos()); }

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction side,
			BlockPos neighborPos, BlockState neighborState, Random random) {
		return state.with(side(side), ElectronumWire.joins(neighborState));
	}

	/** Placed some other way than by a player. */
	@Override
	protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
		if (world.isClient || oldState.isOf(this)) return;
		BlockState joined = joined(state, world, pos);
		if (joined != state) world.setBlockState(pos, joined);
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		int mask = 0;
		for (Direction d : Direction.values()) if (state.get(side(d))) mask |= 1 << d.getId();
		return SHAPES[mask];
	}
}
