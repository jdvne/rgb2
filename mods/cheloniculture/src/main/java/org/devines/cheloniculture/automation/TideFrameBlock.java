package org.devines.cheloniculture.automation;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.cheloniculture.ModItems;
import org.jetbrains.annotations.Nullable;

/** One block of a tide gate's ring. Right-click it with a pearl to set the pearl into it, like an eye in an end portal frame.
 * The pearl is set for good: breaking the frame loses it. */
public class TideFrameBlock extends Block implements net.minecraft.block.Waterloggable {
	/** Frames hold water around them, so sunken ruins and gates built under the sea have no air pockets. */
	public static final BooleanProperty WATERLOGGED = net.minecraft.state.property.Properties.WATERLOGGED;
	public static final BooleanProperty PEARLED = BooleanProperty.of("pearled");
	/** The axis the socket faces along: toward whoever placed it, and turned to face out of the gate once it opens. */
	public static final net.minecraft.state.property.EnumProperty<net.minecraft.util.math.Direction.Axis> AXIS = net.minecraft.state.property.Properties.HORIZONTAL_AXIS;

	public TideFrameBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(PEARLED, false).with(AXIS, net.minecraft.util.math.Direction.Axis.Z).with(WATERLOGGED, false));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(PEARLED, AXIS, WATERLOGGED); }

	@Override
	public BlockState getPlacementState(net.minecraft.item.ItemPlacementContext ctx) {
		return getDefaultState().with(AXIS, ctx.getHorizontalPlayerFacing().getAxis())
			.with(WATERLOGGED, ctx.getWorld().getFluidState(ctx.getBlockPos()).getFluid() == net.minecraft.fluid.Fluids.WATER);
	}

	@Override
	protected net.minecraft.fluid.FluidState getFluidState(BlockState state) {
		return state.get(WATERLOGGED) ? net.minecraft.fluid.Fluids.WATER.getStill(false) : super.getFluidState(state);
	}

	/** Water arriving in the opening of a fully pearled ring opens it (on a tick: neighbor updates cannot set blocks). */
	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, net.minecraft.world.WorldView world, net.minecraft.world.tick.ScheduledTickView tickView,
			BlockPos pos, net.minecraft.util.math.Direction direction, BlockPos neighborPos, BlockState neighborState, net.minecraft.util.math.random.Random random) {
		if (state.get(WATERLOGGED)) tickView.scheduleFluidTick(pos, net.minecraft.fluid.Fluids.WATER, net.minecraft.fluid.Fluids.WATER.getTickRate(world));
		if (state.get(PEARLED) && neighborState.isOf(net.minecraft.block.Blocks.WATER)) tickView.scheduleBlockTick(pos, this, 2);
		return state;
	}

	@Override
	protected void scheduledTick(BlockState state, net.minecraft.server.world.ServerWorld world, BlockPos pos, net.minecraft.util.math.random.Random random) {
		if (state.get(PEARLED)) TidePortal.tryOpen(world, pos);
	}

	/** Buckets and dispensers never waterlog a frame: a bucket fills the gate's opening instead (placing in water still does). */
	@Override
	public boolean canFillWithFluid(@Nullable PlayerEntity player, net.minecraft.world.BlockView world, BlockPos pos, BlockState state, net.minecraft.fluid.Fluid fluid) {
		return false;
	}

	@Override
	protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (stack.isOf(net.minecraft.item.Items.WATER_BUCKET)) {
			if (pourWater(world, pos, hit.getSide()) == 0) return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
			if (!world.isClient) {
				player.setStackInHand(hand, net.minecraft.item.BucketItem.getEmptiedStack(stack, player));
				player.incrementStat(net.minecraft.stat.Stats.USED.getOrCreateStat(stack.getItem()));
			}
			return ActionResult.SUCCESS;
		}
		if (!stack.isOf(ModItems.PEARL)) return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
		if (state.get(PEARLED) && TidePortal.find(world, pos, true, false) == null) return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
		if (!world.isClient) insertPearl(world, pos, stack, player);
		return ActionResult.SUCCESS;
	}

	/**
	 * A water bucket emptied onto a frame: fills every empty block of the opening of the ring it belongs to (one bucket
	 * fills the whole gate, which then opens if all eight pearls are in), or, for a frame that is not part of a ring, the
	 * block in front of the clicked face. How many blocks got water; 0 = nothing to fill (the bucket then acts as usual).
	 */
	public static int pourWater(World world, BlockPos pos, net.minecraft.util.math.Direction side) {
		if (world.getDimension().ultrawarm()) return 0; // let the bucket's own use make it hiss away
		java.util.List<BlockPos> targets = new java.util.ArrayList<>();
		TidePortal.Gate ring = TidePortal.find(world, pos, false, false);
		if (ring != null) {
			for (BlockPos p : ring.inside()) if (fillable(world.getBlockState(p))) targets.add(p);
		} else if (fillable(world.getBlockState(pos.offset(side)))) {
			targets.add(pos.offset(side));
		}
		if (targets.isEmpty()) return 0;
		if (!world.isClient) {
			for (BlockPos p : targets) world.setBlockState(p, net.minecraft.block.Blocks.WATER.getDefaultState(), Block.NOTIFY_ALL);
			world.playSound(null, pos, SoundEvents.ITEM_BUCKET_EMPTY, SoundCategory.BLOCKS, 1f, 1f);
			world.emitGameEvent(null, net.minecraft.world.event.GameEvent.FLUID_PLACE, targets.get(0));
		}
		return targets.size();
	}

	private static boolean fillable(BlockState s) {
		return s.isAir() || s.isOf(net.minecraft.block.Blocks.WATER) && !s.getFluidState().isStill();
	}

	/** Sets a pearl into the frame (if it has none) and opens the gate once all eight are in. True if the gate opened. */
	public static boolean insertPearl(World world, BlockPos pos, ItemStack stack, @Nullable PlayerEntity player) {
		BlockState state = world.getBlockState(pos);
		if (!state.isOf(ModAutomation.TIDE_FRAME)) return false;
		if (!state.get(PEARLED)) {
			world.setBlockState(pos, state.with(PEARLED, true), Block.NOTIFY_ALL);
			if (player == null || !player.isInCreativeMode()) stack.decrement(1);
			world.playSound(null, pos, SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, SoundCategory.BLOCKS, 1f, 1.4f);
		}
		boolean opened = TidePortal.tryOpen(world, pos);
		if (player != null) {
			TidePortal.Gate ring = TidePortal.find(world, pos, false, false);
			if (opened) player.sendMessage(Text.translatable("message.cheloniculture.tide_gate_open"), true);
			else if (ring != null) {
				long done = ring.frames().stream().filter(p -> TidePortal.pearled(world.getBlockState(p))).count();
				player.sendMessage(done == 8 ? Text.translatable("message.cheloniculture.tide_gate_water")
					: Text.translatable("message.cheloniculture.tide_gate_pearls", done, 8), true);
			}
		}
		return opened;
	}
}
