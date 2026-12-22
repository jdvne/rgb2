package org.devines.paratech.recipe;

import net.minecraft.item.ItemStack;
import net.minecraft.recipe.input.RecipeInput;
import org.devines.paratech.data.AnomalyData;

import java.util.List;

/** The alloy furnace's three inputs, or a reconstitution grid (cells 0-8, corners 9-12) with the data at hand. */
public record GridInput(List<ItemStack> stacks, List<AnomalyData> data) implements RecipeInput {
	public GridInput(List<ItemStack> stacks) { this(stacks, List.of()); }

	@Override public ItemStack getStackInSlot(int slot) { return stacks.get(slot); }
	@Override public int size() { return stacks.size(); }
}
