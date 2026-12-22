package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.ServerRecipeManager;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.recipe.GridInput;
import org.devines.paratech.recipe.ModRecipes;
import org.devines.paratech.recipe.ReconstitutionRecipe;
import org.devines.paratech.screen.ReconstitutionTableScreenHandler;

import java.util.ArrayList;
import java.util.List;

/** A 3x3 grid, four corners and a data slot whose tool is read but never used up. Needs no power; keeps its items like a chest. */
public class ReconstitutionTableBlockEntity extends MachineBlockEntity {
	/** Cells 0-8 are the grid, 9-12 the corners (top left, top right, bottom left, bottom right). */
	public static final int CELLS = 13, SLOT_DATA = 13, SLOTS = 14;
	private final ServerRecipeManager.MatchGetter<GridInput, ReconstitutionRecipe> recipes = ServerRecipeManager.createCachedMatchGetter(ModRecipes.RECONSTITUTION);

	public ReconstitutionTableBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.RECONSTITUTION_TABLE_BE, pos, state, SLOTS, Role.NONE, 0); }

	/** What the output slot shows. */
	public ItemStack preview() {
		if (!(world instanceof ServerWorld sw)) return ItemStack.EMPTY;
		GridInput input = new GridInput(items.subList(0, CELLS), DataToolItem.data(items.get(SLOT_DATA)));
		return input.isEmpty() ? ItemStack.EMPTY : recipes.getFirstMatch(input, sw).map(r -> r.value().result().copy()).orElse(ItemStack.EMPTY);
	}

	/** Use up one craft's ingredients. Leftovers (empty buckets) stay in their cell; any that can't are returned. */
	public List<ItemStack> consume() {
		List<ItemStack> spill = new ArrayList<>();
		if (preview().isEmpty()) return spill;
		for (int i = 0; i < CELLS; i++) {
			ItemStack stack = items.get(i);
			if (stack.isEmpty()) continue;
			ItemStack left = stack.getItem().getRecipeRemainder().copy();
			stack.decrement(1);
			if (left.isEmpty()) continue;
			if (stack.isEmpty()) items.set(i, left); else spill.add(left);
		}
		markDirty();
		return spill;
	}

	@Override public boolean isValid(int slot, ItemStack stack) { return slot != SLOT_DATA || stack.getItem() instanceof DataToolItem; }
	/** No automation: that is what the reconstitution machine is for. */
	@Override public int[] getAvailableSlots(Direction side) { return new int[0]; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new ReconstitutionTableScreenHandler(syncId, inv, this, gui); }
}
