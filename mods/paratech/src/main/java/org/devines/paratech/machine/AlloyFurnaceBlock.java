package org.devines.paratech.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.Direction;

import java.util.function.Supplier;

public class AlloyFurnaceBlock extends MachineBlock {
	public static final EnumProperty<Direction> FACING = Properties.HORIZONTAL_FACING;
	public static final BooleanProperty LIT = Properties.LIT;

	public AlloyFurnaceBlock(Settings settings, Supplier<BlockEntityType<?>> type) {
		super(settings, type);
		setDefaultState(getDefaultState().with(FACING, Direction.NORTH).with(LIT, false));
	}

	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING, LIT); }
	@Override public BlockState getPlacementState(ItemPlacementContext ctx) { return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite()); }
	@Override protected BlockState rotate(BlockState state, BlockRotation r) { return state.with(FACING, r.rotate(state.get(FACING))); }
	@Override protected BlockState mirror(BlockState state, BlockMirror m) { return state.rotate(m.getRotation(state.get(FACING))); }
}
