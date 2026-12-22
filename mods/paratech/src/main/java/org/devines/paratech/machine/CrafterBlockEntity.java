package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.recipe.GridInput;
import org.devines.paratech.recipe.ModRecipes;
import org.devines.paratech.screen.CrafterScreenHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The crafting machine, and (with {@link #reconstitutes}) the reconstitution machine. The player sets a pattern of ghost items;
 * stock slot i takes only the item of pattern cell i, so automation can't clog it, but a craft draws from every stock slot.
 */
public class CrafterBlockEntity extends MachineBlockEntity implements Ticking {
	public final boolean reconstitutes;
	/** Pattern cells, and as many stock slots (0 to cells - 1). */
	public final int cells;
	public final int slotOutput, slotLeftover, slotData;
	private final DefaultedList<ItemStack> pattern;
	private int progress;
	/** What the pattern makes, worked out again when null (pattern or data tool changed, recipes reloaded). */
	@Nullable private ItemStack result;
	private int age;

	private CrafterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, boolean reconstitutes) {
		super(type, pos, state, (reconstitutes ? ReconstitutionTableBlockEntity.CELLS + 1 : 9) + 2, Role.SINK, Rf.CRAFTER_MAX);
		this.reconstitutes = reconstitutes;
		cells = reconstitutes ? ReconstitutionTableBlockEntity.CELLS : 9;
		slotOutput = cells; slotLeftover = cells + 1; slotData = reconstitutes ? cells + 2 : -1;
		pattern = DefaultedList.ofSize(cells, ItemStack.EMPTY);
	}

	public static CrafterBlockEntity crafting(BlockPos pos, BlockState state) { return new CrafterBlockEntity(ModBlocks.CRAFTING_MACHINE_BE, pos, state, false); }
	public static CrafterBlockEntity reconstitution(BlockPos pos, BlockState state) { return new CrafterBlockEntity(ModBlocks.RECONSTITUTION_MACHINE_BE, pos, state, true); }

	// ---- the pattern ---------------------------------------------------------------------------------------------

	public ItemStack getPattern(int cell) { return pattern.get(cell); }

	/** Set one ghost cell (empty clears it). Stock the cell no longer takes pops out on top. */
	public void setPattern(int cell, ItemStack stack) {
		pattern.set(cell, stack.copyWithCount(1));
		ItemStack stock = items.get(cell);
		if (!stock.isEmpty() && !stock.isOf(stack.getItem()) && world != null) {
			items.set(cell, ItemStack.EMPTY);
			ItemScatterer.spawn(world, pos.getX() + .5, pos.getY() + 1.1, pos.getZ() + .5, stock);
		}
		progress = 0;
		result = null;
		markDirty();
	}

	/** What the pattern makes, empty if it is no recipe. */
	public ItemStack result() {
		if (result == null) result = world instanceof ServerWorld sw ? craft(sw, pattern) : ItemStack.EMPTY;
		return result;
	}

	private ItemStack craft(ServerWorld world, List<ItemStack> grid) {
		if (grid.stream().allMatch(ItemStack::isEmpty)) return ItemStack.EMPTY;
		if (reconstitutes) {
			GridInput in = new GridInput(grid, DataToolItem.data(items.get(slotData)));
			return world.getRecipeManager().getFirstMatch(ModRecipes.RECONSTITUTION, in, world).map(r -> r.value().result().copy()).orElse(ItemStack.EMPTY);
		}
		CraftingRecipeInput in = CraftingRecipeInput.create(3, 3, grid);
		return world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	private List<ItemStack> leftovers(ServerWorld world, List<ItemStack> grid) {
		List<ItemStack> out = new ArrayList<>();
		if (reconstitutes) for (ItemStack s : grid) out.add(s.getItem().getRecipeRemainder().copy());
		else {
			CraftingRecipeInput in = CraftingRecipeInput.create(3, 3, grid);
			world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, in, world).ifPresent(r -> out.addAll(r.value().getRecipeRemainders(in)));
		}
		out.removeIf(ItemStack::isEmpty);
		return out;
	}

	// ---- working -------------------------------------------------------------------------------------------------

	@Override
	public void serverTick(ServerWorld world) {
		if (++age % 200 == 0) result = null; // notices /reload
		if (result().isEmpty() || !fits(slotOutput, result())) { stop(); return; }
		List<ItemStack> grid = gather();
		if (grid == null) { stop(); return; }
		if (energy < Rf.CRAFTER_PER_TICK) return; // starved: keep the progress and wait
		if (progress + 1 >= Rf.CRAFT_TICKS && !finish(world, grid)) return;
		setEnergy(energy - Rf.CRAFTER_PER_TICK);
		if (++progress >= Rf.CRAFT_TICKS) progress = 0;
		markDirty();
	}

	private void stop() { if (progress != 0) { progress = 0; markDirty(); } }

	/** One item from stock for each pattern cell (copies; nothing is taken yet), or null if something is missing. */
	@Nullable
	private List<ItemStack> gather() {
		int[] used = new int[cells];
		List<ItemStack> grid = new ArrayList<>(cells);
		for (int cell = 0; cell < cells; cell++) {
			ItemStack want = pattern.get(cell);
			if (want.isEmpty()) { grid.add(ItemStack.EMPTY); continue; }
			int from = sourceOf(want, used);
			if (from < 0) return null;
			used[from]++;
			grid.add(items.get(from).copyWithCount(1));
		}
		return grid;
	}

	private int sourceOf(ItemStack want, int[] used) {
		for (int s = 0; s < cells; s++) if (items.get(s).isOf(want.getItem()) && items.get(s).getCount() > used[s]) return s;
		return -1;
	}

	/** Make the item; false (and nothing changes) if the real stock doesn't make it or a leftover has nowhere to go. */
	private boolean finish(ServerWorld world, List<ItemStack> grid) {
		ItemStack made = craft(world, grid);
		if (made.isEmpty() || !fits(slotOutput, made)) return false;
		ItemStack left = items.get(slotLeftover).copy();
		boolean wasEmpty = left.isEmpty();
		List<ItemStack> spill = new ArrayList<>();
		for (ItemStack r : leftovers(world, grid)) {
			if (left.isEmpty()) left = r.copy();
			else if (ItemStack.areItemsAndComponentsEqual(left, r) && left.getCount() + r.getCount() <= left.getMaxCount()) left.increment(r.getCount());
			else if (wasEmpty) spill.add(r);
			else return false;
		}
		int[] used = new int[cells];
		for (ItemStack want : pattern) if (!want.isEmpty()) used[sourceOf(want, used)]++;
		for (int s = 0; s < cells; s++) items.get(s).decrement(used[s]);
		ItemStack out = items.get(slotOutput);
		if (out.isEmpty()) items.set(slotOutput, made); else out.increment(made.getCount());
		items.set(slotLeftover, left);
		for (ItemStack s : spill) ItemScatterer.spawn(world, pos.getX() + .5, pos.getY() + 1.1, pos.getZ() + .5, s);
		return true;
	}

	private boolean fits(int slot, ItemStack stack) {
		ItemStack in = items.get(slot);
		return in.isEmpty() || ItemStack.areItemsAndComponentsEqual(in, stack) && in.getCount() + stack.getCount() <= in.getMaxCount();
	}

	// ---- slots ---------------------------------------------------------------------------------------------------

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		if (slot == slotData) return stack.getItem() instanceof DataToolItem;
		return slot < cells && !pattern.get(slot).isEmpty() && stack.isOf(pattern.get(slot).getItem());
	}

	@Override public boolean canInsert(int slot, ItemStack stack, @Nullable Direction dir) { return slot != slotData && isValid(slot, stack); }
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return slot == slotOutput || slot == slotLeftover; }

	@Override
	public void markDirty() {
		if (reconstitutes) result = null; // the data tool may have changed
		super.markDirty();
	}

	@Override protected int guiValues() { return 2; }
	@Override protected int guiValue(int i) { return i == 0 ? energy : progress; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new CrafterScreenHandler(syncId, inv, this); }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		NbtCompound p = new NbtCompound();
		Inventories.writeNbt(p, pattern, registries);
		nbt.put("Pattern", p);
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
