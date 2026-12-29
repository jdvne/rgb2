package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.recipe.ServerRecipeManager;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.Rf;
import org.devines.paratech.recipe.AlloyRecipe;
import org.devines.paratech.recipe.GridInput;
import org.devines.paratech.recipe.ModRecipes;

import java.util.List;

/** Three inputs in any order, one alloy out: the Alloy Furnace and the Alloy Machine, which differ in what heats them ({@link #heat}). */
public abstract class AlloyingBlockEntity extends MachineBlockEntity implements Ticking {
	public static final int INPUTS = 3;
	private final ServerRecipeManager.MatchGetter<GridInput, AlloyRecipe> recipes = ServerRecipeManager.createCachedMatchGetter(ModRecipes.ALLOYING);
	private final int slotOutput;
	protected int progress, total;
	/** Ticks since it last had heat. */
	private int cold;

	protected AlloyingBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int slotOutput, Role role, int maxEnergy) {
		super(type, pos, state, slots, role, maxEnergy);
		this.slotOutput = slotOutput;
	}

	/** Use up one tick of heat; false if there is none. Only called when there is something to alloy. */
	protected abstract boolean heat();

	@Override
	public void serverTick(ServerWorld world) {
		GridInput input = new GridInput(items.subList(0, INPUTS));
		AlloyRecipe recipe = input.isEmpty() ? null : recipes.getFirstMatch(input, world).map(r -> r.value()).orElse(null);
		BlockState state = getCachedState();
		boolean lit = false;
		if (recipe == null || !fits(recipe.result())) stop();
		else if (!heat()) lit = state.get(AlloyFurnaceBlock.LIT) && ++cold <= Rf.PULSE; // power comes once a second: too little of it shouldn't make the light flicker
		else {
			lit = true;
			cold = 0;
			total = recipe.time();
			if (++progress >= total) {
				progress = 0;
				for (int i = 0; i < INPUTS; i++) items.get(i).decrement(1);
				ItemStack out = items.get(slotOutput);
				if (out.isEmpty()) items.set(slotOutput, recipe.result().copy()); else out.increment(recipe.result().getCount());
			}
			markDirty();
		}
		if (state.get(AlloyFurnaceBlock.LIT) != lit) world.setBlockState(pos, state.with(AlloyFurnaceBlock.LIT, lit));
	}

	/** Lose the alloy in progress. */
	protected void stop() {
		if (progress == 0) return;
		progress = 0;
		markDirty();
	}

	private boolean fits(ItemStack result) {
		ItemStack out = items.get(slotOutput);
		return out.isEmpty() || ItemStack.areItemsAndComponentsEqual(out, result) && out.getCount() + result.getCount() <= out.getMaxCount();
	}

	/** One ingredient per input slot, so automation can't fill all three with the same metal. */
	@Override
	public boolean isValid(int slot, ItemStack stack) {
		if (slot >= INPUTS) return false;
		for (int i = 0; i < INPUTS; i++) if (i != slot && items.get(i).isOf(stack.getItem())) return false;
		return true;
	}

	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return slot == slotOutput; }

	public List<ItemStack> inputs() { return items.subList(0, INPUTS); }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("Progress", progress); nbt.putInt("Total", total);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		progress = nbt.getInt("Progress"); total = nbt.getInt("Total");
	}
}
