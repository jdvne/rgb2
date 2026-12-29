package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.block.OperatorBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.AutomaticItemPlacementContext;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PowderSnowBucketItem;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.screen.PlacingMachineScreenHandler;

/**
 * Places a block from its slots in front of it, for {@link Rf#PLACE_COST} RF: the {@link BreakingMachineBlockEntity}'s
 * counterpart. The item's own placing code does it, so the rules are a player's and what the item holds goes with it.
 */
public class PlacingMachineBlockEntity extends MachineBlockEntity implements Ticking {
	/** What it is doing, for the screen: {@code gui.paratech.placing.<name>}. */
	public enum Status { WORKING, NOTHING, BLOCKED, REFUSED, POWER, REDSTONE }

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

	public static final int SLOTS = 9;
	private int progress, wait;
	private Status status = Status.NOTHING;

	public PlacingMachineBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.PLACING_MACHINE_BE, pos, state, SLOTS, Role.SINK, Rf.PLACER_MAX); }

	public BlockPos front() { return pos.offset(facing()); }
	private Direction facing() { return getCachedState().get(BreakingMachineBlock.FACING); }
	public Status status() { return status; }

	/** Blocks only. Not powder snow, whose empty bucket would be lost, nor operator blocks, which come out blank without an operator. */
	public static boolean places(ItemStack stack) {
		return stack.getItem() instanceof BlockItem item && !(item instanceof PowderSnowBucketItem) && !(item.getBlock() instanceof OperatorBlock);
	}

	@Override
	public void serverTick(ServerWorld world) {
		if (wait > 0) { wait--; return; }
		BlockPos at = front();
		if (!world.isPosLoaded(at) || isEmpty()) { idle(Status.NOTHING); return; }
		if (world.isReceivingRedstonePower(pos)) { idle(Status.REDSTONE); return; }
		BlockState there = world.getBlockState(at);
		if (items.stream().noneMatch(s -> !s.isEmpty() && there.canReplace(new Placement(world, at, facing(), s)))) { idle(Status.BLOCKED); return; }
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

	/** Place the first of its items that can go there. */
	private boolean place(ServerWorld world, BlockPos at) {
		for (ItemStack stack : items) if (places(stack) && ((BlockItem) stack.getItem()).place(new Placement(world, at, facing(), stack)).isAccepted()) return true;
		return false;
	}

	private void idle(Status why) {
		status = why;
		if (progress == 0) return;
		progress = 0;
		markDirty();
	}

	@Override public boolean isValid(int slot, ItemStack stack) { return places(stack); }
	@Override protected int guiValues() { return 3; }
	@Override protected int guiValue(int i) { return switch (i) { case 0 -> energy; case 1 -> progress; default -> status.ordinal(); }; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new PlacingMachineScreenHandler(syncId, inv, this, gui); }
}
