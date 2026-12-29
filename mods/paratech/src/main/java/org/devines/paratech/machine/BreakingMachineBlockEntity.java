package org.devines.paratech.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.IceBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.screen.BreakingMachineScreenHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Breaks the block in front of it with whichever plain netherite tool suits it, for {@link Rf#BREAK_COST} RF, and keeps the
 * drops. Leaves alone what can't be broken or harvested, and every block with a block entity, so nothing stored is ever spilled.
 */
public class BreakingMachineBlockEntity extends MachineBlockEntity implements Ticking {
	/** What it is doing, for the screen: {@code gui.paratech.breaking.<name>}. */
	public enum Status { WORKING, NOTHING, REFUSED, POWER, FULL, REDSTONE }

	public static final int SLOTS = 9;
	private static final Item[] TOOLS = {Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL, Items.NETHERITE_HOE, Items.NETHERITE_SWORD};
	private int progress, total = Rf.BREAK_MIN_TICKS, wait, cracks = -1;
	private Status status = Status.NOTHING;
	/** The block being broken; another in its place starts over (as does loading the world). */
	@Nullable private BlockState target;

	public BreakingMachineBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.BREAKING_MACHINE_BE, pos, state, SLOTS, Role.SINK, Rf.BREAKER_MAX); }

	public BlockPos front() { return pos.offset(getCachedState().get(BreakingMachineBlock.FACING)); }
	public Status status() { return status; }

	/** The netherite tool that suits this block, an empty hand if it needs none, or null if it can't be harvested. */
	@Nullable
	private static ItemStack toolFor(BlockState state) {
		ItemStack best = ItemStack.EMPTY;
		for (Item item : TOOLS) {
			ItemStack tool = new ItemStack(item);
			if (tool.isSuitableFor(state)) return tool;
			if (tool.getMiningSpeedMultiplier(state) > (best.isEmpty() ? 1 : best.getMiningSpeedMultiplier(state))) best = tool;
		}
		return state.isToolRequired() ? null : best;
	}

	/** Ticks a player with that tool needs: vanilla's sum, where a harvestable block takes 30 x hardness / speed. */
	private static int ticks(float hardness, BlockState state, ItemStack tool) {
		return Math.max(Rf.BREAK_MIN_TICKS, (int) Math.ceil(hardness * 30 / (tool.isEmpty() ? 1 : tool.getMiningSpeedMultiplier(state))));
	}

	private static boolean nothing(BlockState state) { return state.isAir() || state.isLiquid() || state.isIn(BlockTags.FIRE); }

	@Override
	public void serverTick(ServerWorld world) {
		if (wait > 0) { wait--; return; }
		BlockPos at = front();
		if (!world.isPosLoaded(at)) { idle(Status.NOTHING); return; }
		if (world.isReceivingRedstonePower(pos)) { idle(Status.REDSTONE); return; }
		BlockState state = world.getBlockState(at);
		if (nothing(state)) { idle(Status.NOTHING); return; }
		float hardness = state.getHardness(world, at);
		ItemStack tool = hardness < 0 || state.hasBlockEntity() ? null : toolFor(state);
		if (tool == null) { idle(Status.REFUSED); return; }
		if (state != target) { progress = 0; target = state; }
		if (energy < Rf.BREAK_COST) { status = Status.POWER; return; } // keep the progress and wait
		total = ticks(hardness, state, tool);
		status = Status.WORKING;
		if (++progress >= total && !finish(world, at, state, tool)) {
			progress = total;
			status = Status.FULL;
			wait = Rf.BREAK_RETRY_TICKS;
		}
		crack(world, at, progress * 10 / total);
		markDirty();
	}

	/** False, with nothing changed, if there is no room for the drops. */
	private boolean finish(ServerWorld world, BlockPos at, BlockState state, ItemStack tool) {
		List<ItemStack> drops = world.getGameRules().getBoolean(GameRules.DO_TILE_DROPS) ? Block.getDroppedStacks(state, world, at, null, null, tool) : List.of();
		if (!store(drops)) return false;
		setEnergy(energy - Rf.BREAK_COST);
		world.breakBlock(at, false);
		if (state.getBlock() instanceof IceBlock && !world.getDimension().ultrawarm()) { // as when a player breaks it
			BlockState below = world.getBlockState(at.down());
			if (below.blocksMovement() || below.isLiquid()) world.setBlockState(at, IceBlock.getMeltedState());
		}
		state.onStacksDropped(world, at, tool, true); // experience, and what lives in infested stone
		progress = 0;
		target = null;
		return true;
	}

	/** Put all of these in the slots, or none. */
	private boolean store(List<ItemStack> drops) {
		List<ItemStack> after = new ArrayList<>(items.stream().map(ItemStack::copy).toList());
		for (ItemStack drop : drops) {
			ItemStack left = drop.copy();
			for (ItemStack in : after) if (!left.isEmpty() && ItemStack.areItemsAndComponentsEqual(in, left)) {
				int n = Math.min(left.getCount(), in.getMaxCount() - in.getCount());
				in.increment(n);
				left.decrement(n);
			}
			for (int i = 0; i < after.size() && !left.isEmpty(); i++) if (after.get(i).isEmpty()) after.set(i, left.split(left.getMaxCount()));
			if (!left.isEmpty()) return false;
		}
		for (int i = 0; i < after.size(); i++) items.set(i, after.get(i));
		return true;
	}

	private void idle(Status why) {
		status = why;
		target = null;
		if (progress == 0) return;
		progress = 0;
		if (world != null) crack(world, front(), 0);
		markDirty();
	}

	/** Show the cracks a player's digging would; 0 clears them. */
	private void crack(World world, BlockPos at, int stage) {
		int shown = stage <= 0 ? -1 : Math.min(9, stage);
		if (shown == cracks) return;
		cracks = shown;
		world.setBlockBreakingInfo(pos.hashCode() | Integer.MIN_VALUE, at, shown); // negative, so no entity has this number
	}

	@Override
	public void markRemoved() {
		if (world instanceof ServerWorld && cracks >= 0) crack(world, front(), 0);
		super.markRemoved();
	}

	@Override public boolean isValid(int slot, ItemStack stack) { return false; }
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return true; }
	@Override protected int guiValues() { return 4; }
	@Override protected int guiValue(int i) { return switch (i) { case 0 -> energy; case 1 -> progress; case 2 -> total; default -> status.ordinal(); }; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new BreakingMachineScreenHandler(syncId, inv, this, gui); }
}
