package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.block.FluidFillable;
import net.minecraft.block.OperatorBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.AutomaticItemPlacementContext;
import net.minecraft.fluid.Fluid;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BucketItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.PowderSnowBucketItem;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.mixin.BucketFluidAccessor;
import org.devines.paratech.screen.PlacingMachineScreenHandler;

import java.util.List;
import java.util.stream.Stream;

/**
 * Places a block from its slots in front of it, for {@link Rf#PLACE_COST} RF: the {@link BreakingMachineBlockEntity}'s
 * counterpart. The item's own placing code does it, so the rules are a player's and what the item holds goes with it.
 */
public class PlacingMachineBlockEntity extends MachineBlockEntity implements Ticking {
	/** What it is doing, for the screen: {@code gui.paratech.placing.<name>}. */
	public enum Status { WORKING, NOTHING, BLOCKED, REFUSED, POWER, REDSTONE, BUCKETS }

	/** Placed as by a player who stands where the machine is, looks the way it faces, and clicks its front. */
	private static final class Placement extends AutomaticItemPlacementContext {
		private final Direction facing;

		Placement(ServerWorld world, BlockPos at, Direction facing, ItemStack stack) {
			super(world, at, facing, stack, facing);
			this.facing = facing;
		}

		/** Vanilla's asks {@link #canPlace}, which for a slab on a slab asks this again, forever. */
		@Override public boolean canReplaceExisting() { return false; }
		@Override public Direction getPlayerLookDirection() { return facing; }
	}

	/** Slots of things to place, then the one for empty buckets. */
	public static final int INPUTS = 9, SLOT_BUCKETS = INPUTS, SLOTS = INPUTS + 1;
	private int progress, wait;
	private Status status = Status.NOTHING;

	public PlacingMachineBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.PLACING_MACHINE_BE, pos, state, SLOTS, Role.SINK, Rf.PLACER_MAX); }

	public BlockPos front() { return pos.offset(facing()); }
	private Direction facing() { return getCachedState().get(BreakingMachineBlock.FACING); }
	public Status status() { return status; }

	/** Blocks and full buckets. Not operator blocks, which come out blank without an operator. */
	public static boolean places(ItemStack stack) { return stack.getItem() instanceof BlockItem item ? !(item.getBlock() instanceof OperatorBlock) : pours(stack); }

	/** Buckets of water, lava and mobs. Powder snow is a block to vanilla, apart from the bucket it leaves. */
	private static boolean pours(ItemStack stack) { return stack.getItem() instanceof BucketItem && !stack.isOf(Items.BUCKET); }
	private static boolean leavesBucket(ItemStack stack) { return pours(stack) || stack.getItem() instanceof PowderSnowBucketItem; }

	private boolean bucketsFull() { return items.get(SLOT_BUCKETS).getCount() >= items.get(SLOT_BUCKETS).getMaxCount(); }

	/** Whether the item might go where that block is. Fluids go where a player's would, so also into the same fluid again. */
	private boolean goes(ServerWorld world, BlockPos at, BlockState there, ItemStack stack) {
		if (!pours(stack)) return there.canReplace(new Placement(world, at, facing(), stack));
		Fluid fluid = ((BucketFluidAccessor) stack.getItem()).paratech$fluid();
		return there.isAir() || there.canBucketPlace(fluid) || there.getBlock() instanceof FluidFillable f && f.canFillWithFluid(null, world, at, there, fluid);
	}

	@Override
	public void serverTick(ServerWorld world) {
		if (wait > 0) { wait--; return; }
		BlockPos at = front();
		if (!world.isPosLoaded(at) || inputs().allMatch(ItemStack::isEmpty)) { idle(Status.NOTHING); return; }
		if (world.isReceivingRedstonePower(pos)) { idle(Status.REDSTONE); return; }
		BlockState there = world.getBlockState(at);
		List<ItemStack> fit = inputs().filter(s -> !s.isEmpty() && goes(world, at, there, s)).toList();
		if (fit.isEmpty()) { idle(Status.BLOCKED); return; }
		if (bucketsFull() && fit.stream().allMatch(PlacingMachineBlockEntity::leavesBucket)) { idle(Status.BUCKETS); return; }
		if (energy < Rf.PLACE_COST) { status = Status.POWER; return; } // keep the progress and wait
		status = Status.WORKING;
		if (++progress >= Rf.PLACE_TICKS) {
			progress = 0;
			if (place(world, at)) setEnergy(energy - Rf.PLACE_COST);
			else {
				status = Status.REFUSED;
				wait = Rf.PLACE_RETRY_TICKS;
			}
		}
		markDirty();
	}

	private Stream<ItemStack> inputs() { return items.stream().limit(INPUTS); }

	/** Place the first of its items that can go there. Buckets wait while there is no room for an empty one; blocks behind them don't. */
	private boolean place(ServerWorld world, BlockPos at) {
		for (int i = 0; i < INPUTS; i++) {
			ItemStack stack = items.get(i);
			boolean bucket = leavesBucket(stack);
			if (!places(stack) || bucket && bucketsFull()) continue;
			if (!(pours(stack) ? pour(world, at, stack) : ((BlockItem) stack.getItem()).place(new Placement(world, at, facing(), stack)).isAccepted())) continue;
			if (bucket) {
				if (items.get(SLOT_BUCKETS).isEmpty()) items.set(SLOT_BUCKETS, new ItemStack(Items.BUCKET)); else items.get(SLOT_BUCKETS).increment(1);
			}
			return true;
		}
		return false;
	}

	/** Empty a bucket as a player would, mob and all. */
	private static boolean pour(ServerWorld world, BlockPos at, ItemStack stack) {
		BucketItem bucket = (BucketItem) stack.getItem();
		if (!bucket.placeFluid(null, world, at, null)) return false;
		bucket.onEmptied(null, world, stack, at);
		stack.decrement(1);
		return true;
	}

	private void idle(Status why) {
		status = why;
		if (progress == 0) return;
		progress = 0;
		markDirty();
	}

	@Override public boolean isValid(int slot, ItemStack stack) { return slot < INPUTS && places(stack); }
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return slot == SLOT_BUCKETS; }
	@Override protected int guiValues() { return 3; }
	@Override protected int guiValue(int i) { return switch (i) { case 0 -> energy; case 1 -> progress; default -> status.ordinal(); }; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new PlacingMachineScreenHandler(syncId, inv, this, gui); }
}
