package org.devines.rubies.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.devines.rubies.ModBlocks;
import org.devines.rubies.Spu;
import org.devines.rubies.power.CopperEnergySink;
import org.devines.rubies.recipe.MachiningInput;
import org.devines.rubies.recipe.ModRecipes;
import org.devines.rubies.screen.AutoMachiningTableScreenHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Makes one machining recipe over and over: a pattern of ghost items laid out like the {@link MachiningTableBlockEntity}'s grid, and a
 * stock slot for each of its cells that takes only that cell's item, so nothing a hopper or a tube brings can crowd out the
 * rest. A craft may draw from any stock slot, takes {@link Spu#AUTO_TABLE_TICKS} and costs {@link Spu#AUTO_TABLE_PER_CRAFT} when it is done.
 */
public class AutoMachiningTableBlockEntity extends MachineBlockEntity implements CopperEnergySink {
	/** Pattern cells, and as many stock slots (0 to GRID - 1); then the product, and what a recipe gives back (an empty bucket, say). */
	public static final int GRID = MachiningInput.WIDTH * MachiningInput.HEIGHT, SLOT_OUTPUT = GRID, SLOT_LEFTOVER = GRID + 1, SLOTS = GRID + 2;
	private final DefaultedList<ItemStack> pattern = DefaultedList.ofSize(GRID, ItemStack.EMPTY);
	/** What the pattern makes; null: to be worked out again. */
	@Nullable private ItemStack result;
	private int progress;

	public AutoMachiningTableBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.AUTO_MACHINING_TABLE_BE, pos, state, SLOTS, Spu.AUTO_TABLE_MAX);
	}

	// ---- the pattern ----------------------------------------------------------------------------------------------

	public ItemStack getPattern(int cell) { return pattern.get(cell); }

	/** Set one cell of the pattern (an empty stack clears it). Stock the cell no longer takes pops out on top. */
	public void setPattern(int cell, ItemStack stack) {
		pattern.set(cell, stack.isEmpty() ? ItemStack.EMPTY : new ItemStack(stack.getItem()));
		ItemStack stock = items.get(cell);
		if (!stock.isEmpty() && !isValid(cell, stock)) {
			items.set(cell, ItemStack.EMPTY);
			popOut(stock);
		}
		result = null;
		progress = 0;
		markDirty();
	}

	/** What the pattern makes, empty if it is no recipe. */
	public ItemStack result() {
		if (result == null) result = world instanceof ServerWorld sw ? MachiningTableBlockEntity.make(sw, pattern) : ItemStack.EMPTY;
		return result;
	}

	private void popOut(ItemStack stack) {
		if (world != null) ItemScatterer.spawn(world, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, stack);
	}

	// ---- working --------------------------------------------------------------------------------------------------

	@Override
	protected void serverTick(World world, BlockPos pos, BlockState state) {
		if (age % 200 == 0 || progress + 1 >= Spu.AUTO_TABLE_TICKS) result = null; // recipes may have been reloaded
		int[] take = energy < Spu.AUTO_TABLE_PER_CRAFT || result().isEmpty() || !fits(items.get(SLOT_OUTPUT), result()) ? null : plan();
		boolean working = take != null;
		if (!working) {
			if (progress != 0) { progress = 0; markDirty(); }
		} else {
			if (progress + 1 < Spu.AUTO_TABLE_TICKS) progress++;
			else if (finish(take)) {
				progress = 0;
				world.playSound(null, pos, SoundEvents.BLOCK_CRAFTER_CRAFT, SoundCategory.BLOCKS, 0.3f, 1f);
			} else working = false; // what the recipe gives back has nowhere to go
			markDirty();
		}
		if (state.get(AutoMachiningTableBlock.LIT) != working) world.setBlockState(pos, state.with(AutoMachiningTableBlock.LIT, working), Block.NOTIFY_LISTENERS);
	}

	/** How many a craft takes from each stock slot, or null if something is missing. */
	@Nullable
	private int[] plan() {
		int[] take = new int[GRID];
		for (ItemStack want : pattern) {
			if (want.isEmpty()) continue;
			int from = 0;
			while (from < GRID && !(items.get(from).isOf(want.getItem()) && items.get(from).getCount() > take[from])) from++;
			if (from == GRID) return null;
			take[from]++;
		}
		return take;
	}

	/** Make the product; false, and nothing changes, if there is no room for what the recipe gives back. */
	private boolean finish(int[] take) {
		List<ItemStack> back = new ArrayList<>();
		for (int s = 0; s < GRID; s++) for (int n = 0; n < take[s]; n++) back.add(items.get(s).getRecipeRemainder());
		if (!giveBack(back)) return false;
		for (int s = 0; s < GRID; s++) items.get(s).decrement(take[s]);
		ItemStack out = items.get(SLOT_OUTPUT);
		if (out.isEmpty()) items.set(SLOT_OUTPUT, result().copy());
		else out.increment(result().getCount());
		energy -= Spu.AUTO_TABLE_PER_CRAFT;
		return true;
	}

	/** Put what a craft gives back in its slot, which holds one kind: a second kind pops out on top. False, and nothing changes, if the slot is too full. */
	public boolean giveBack(List<ItemStack> back) {
		ItemStack kept = items.get(SLOT_LEFTOVER).copy();
		boolean wasEmpty = kept.isEmpty();
		List<ItemStack> spill = new ArrayList<>();
		for (ItemStack b : back) {
			if (b.isEmpty()) continue;
			if (kept.isEmpty()) kept = b.copy();
			else if (fits(kept, b)) kept.increment(b.getCount());
			else if (wasEmpty) spill.add(b.copy());
			else return false;
		}
		items.set(SLOT_LEFTOVER, kept);
		spill.forEach(this::popOut);
		return true;
	}

	private static boolean fits(ItemStack existing, ItemStack add) {
		return existing.isEmpty() || ItemStack.areItemsAndComponentsEqual(existing, add) && existing.getCount() + add.getCount() <= existing.getMaxCount();
	}

	@Override public int receiveCopperEnergy(int amount) { return receive(amount); }

	// ---- slots: stock in and products out on any side ---------------------------------------------------------------

	private static final int[] ALL = java.util.stream.IntStream.range(0, SLOTS).toArray();

	@Override public boolean isValid(int slot, ItemStack stack) { return slot < GRID && !pattern.get(slot).isEmpty() && stack.isOf(pattern.get(slot).getItem()); }
	@Override public int[] getAvailableSlots(Direction side) { return ALL; }
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return slot >= GRID; }

	// ---- screen and saving ----------------------------------------------------------------------------------------

	@Override protected int guiValue(int index) { return index == 1 ? progress : super.guiValue(index); }
	@Override protected int guiValues() { return 2; }

	@Nullable
	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new AutoMachiningTableScreenHandler(syncId, inv, this); }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		NbtCompound cells = new NbtCompound();
		Inventories.writeNbt(cells, pattern, registries);
		nbt.put("Pattern", cells);
		nbt.putInt("Progress", progress);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		pattern.clear();
		Inventories.readNbt(nbt.getCompound("Pattern"), pattern, registries);
		progress = nbt.getInt("Progress");
		result = null;
	}
}
