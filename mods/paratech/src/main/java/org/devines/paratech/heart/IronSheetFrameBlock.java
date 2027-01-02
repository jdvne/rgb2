package org.devines.paratech.heart;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;

import java.util.List;

/** Rusts the moment water is on one of its six sides: still, flowing, or in a waterlogged block. Rain does nothing. Picked up, it is as good as new. */
public class IronSheetFrameBlock extends Block {
	public static final BooleanProperty RUSTED = BooleanProperty.of("rusted");

	public IronSheetFrameBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(RUSTED, false));
	}

	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(RUSTED); }

	/** Whether there is water beside it. */
	public static boolean wet(BlockView world, BlockPos pos) {
		for (Direction d : Direction.values()) if (world.getFluidState(pos.offset(d)).isIn(FluidTags.WATER)) return true;
		return false;
	}

	@Override public BlockState getPlacementState(ItemPlacementContext ctx) { return getDefaultState().with(RUSTED, wet(ctx.getWorld(), ctx.getBlockPos())); }

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, Random random) {
		return neighbor.getFluidState().isIn(FluidTags.WATER) ? state.with(RUSTED, true) : state;
	}

	/** However it got there: a piston, a machine, a command. */
	@Override
	protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
		if (!state.get(RUSTED) && wet(world, pos)) world.setBlockState(pos, state.with(RUSTED, true));
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType options) {
		for (int i = 1; i <= 3; i++) tooltip.add(Text.translatable("tooltip.paratech.iron_sheet_frame_" + i).formatted(Formatting.GRAY));
	}
}
