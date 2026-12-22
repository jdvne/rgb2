package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.recipe.ServerRecipeManager;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.recipe.AlloyRecipe;
import org.devines.paratech.recipe.GridInput;
import org.devines.paratech.recipe.ModRecipes;
import org.devines.paratech.screen.AlloyFurnaceScreenHandler;

import java.util.List;

/** Three inputs in any order, one alloy out, heated only by lava buckets. The heat keeps while there is nothing to do. */
public class AlloyFurnaceBlockEntity extends MachineBlockEntity implements Ticking {
	public static final int INPUTS = 3, SLOT_FUEL = 3, SLOT_OUTPUT = 4, SLOTS = 5;
	private final ServerRecipeManager.MatchGetter<GridInput, AlloyRecipe> recipes = ServerRecipeManager.createCachedMatchGetter(ModRecipes.ALLOYING);
	private int heat, progress, total;

	public AlloyFurnaceBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.ALLOY_FURNACE_BE, pos, state, SLOTS, Role.NONE, 0); }

	@Override
	public void serverTick(ServerWorld world) {
		GridInput input = new GridInput(items.subList(0, INPUTS));
		AlloyRecipe recipe = input.isEmpty() ? null : recipes.getFirstMatch(input, world).map(r -> r.value()).orElse(null);
		boolean work = recipe != null && fits(recipe.result());
		if (work && heat <= 0 && items.get(SLOT_FUEL).isOf(Items.LAVA_BUCKET)) {
			heat = Rf.LAVA_TICKS;
			items.set(SLOT_FUEL, new ItemStack(Items.BUCKET));
		}
		work &= heat > 0;
		if (work) {
			total = recipe.time();
			heat--;
			if (++progress >= total) {
				progress = 0;
				for (int i = 0; i < INPUTS; i++) items.get(i).decrement(1);
				ItemStack out = items.get(SLOT_OUTPUT);
				if (out.isEmpty()) items.set(SLOT_OUTPUT, recipe.result().copy()); else out.increment(recipe.result().getCount());
			}
			markDirty();
		} else if (progress > 0) {
			progress = 0;
			markDirty();
		}
		BlockState state = getCachedState();
		if (state.get(AlloyFurnaceBlock.LIT) != work) world.setBlockState(pos, state.with(AlloyFurnaceBlock.LIT, work));
	}

	private boolean fits(ItemStack result) {
		ItemStack out = items.get(SLOT_OUTPUT);
		return out.isEmpty() || ItemStack.areItemsAndComponentsEqual(out, result) && out.getCount() + result.getCount() <= out.getMaxCount();
	}

	@Override protected int guiValues() { return 4; }
	@Override protected int guiValue(int i) { return switch (i) { case 1 -> progress; case 2 -> total; case 3 -> heat; default -> 0; }; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new AlloyFurnaceScreenHandler(syncId, inv, this, gui); }

	/** One ingredient per input slot, so automation can't fill all three with the same metal. */
	@Override
	public boolean isValid(int slot, ItemStack stack) {
		if (slot == SLOT_FUEL) return stack.isOf(Items.LAVA_BUCKET) && items.get(SLOT_FUEL).isEmpty();
		if (slot >= INPUTS || stack.isOf(Items.LAVA_BUCKET)) return false;
		for (int i = 0; i < INPUTS; i++) if (i != slot && items.get(i).isOf(stack.getItem())) return false;
		return true;
	}

	/** The alloy, and the empty bucket, from any side. */
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return slot == SLOT_OUTPUT || slot == SLOT_FUEL && !stack.isOf(Items.LAVA_BUCKET); }

	public List<ItemStack> inputs() { return items.subList(0, INPUTS); }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("Heat", heat); nbt.putInt("Progress", progress); nbt.putInt("Total", total);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		heat = nbt.getInt("Heat"); progress = nbt.getInt("Progress"); total = nbt.getInt("Total");
	}
}
