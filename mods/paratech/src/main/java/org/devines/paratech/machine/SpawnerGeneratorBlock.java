package org.devines.paratech.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ConnectingBlock;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;

import java.util.function.Supplier;

/** Blocks that touch look like one machine: one cage, its frame only along edges with no neighbor, and what is in it linked up. */
public class SpawnerGeneratorBlock extends PoweredBlock {
	/** Standing in a monster spawner's spawning space, so making power. */
	public static final BooleanProperty ACTIVE = BooleanProperty.of("active");

	public SpawnerGeneratorBlock(Settings settings, Supplier<BlockEntityType<?>> type) {
		super(settings, type);
		BlockState s = getDefaultState().with(ACTIVE, false);
		for (BooleanProperty p : ConnectingBlock.FACING_PROPERTIES.values()) s = s.with(p, false);
		setDefaultState(s);
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(ACTIVE);
		for (Direction d : Direction.values()) builder.add(ConnectingBlock.FACING_PROPERTIES.get(d));
	}

	private BlockState joined(BlockState state, BlockView world, BlockPos pos) {
		for (Direction d : Direction.values()) state = state.with(ConnectingBlock.FACING_PROPERTIES.get(d), world.getBlockState(pos.offset(d)).isOf(this));
		return state;
	}

	@Override public BlockState getPlacementState(ItemPlacementContext ctx) { return joined(getDefaultState(), ctx.getWorld(), ctx.getBlockPos()); }

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction side,
			BlockPos neighborPos, BlockState neighborState, Random random) {
		return state.with(ConnectingBlock.FACING_PROPERTIES.get(side), neighborState.isOf(this));
	}

	/** Placed some other way than by a player. */
	@Override
	protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
		super.onBlockAdded(state, world, pos, oldState, notify);
		if (world.isClient || oldState.isOf(this)) return;
		BlockState joined = joined(state, world, pos);
		if (joined != state) world.setBlockState(pos, joined);
	}
}
