package org.devines.devinemod.recipe;

import net.minecraft.item.ItemStack;
import net.minecraft.recipe.input.RecipeInput;

import java.util.List;

/** The machining table's 4-wide, 2-tall grid, row by row. */
public record MachiningInput(List<ItemStack> stacks) implements RecipeInput {
	public static final int WIDTH = 4, HEIGHT = 2;

	public ItemStack get(int x, int y) { return stacks.get(y * WIDTH + x); }

	@Override public ItemStack getStackInSlot(int slot) { return stacks.get(slot); }
	@Override public int size() { return WIDTH * HEIGHT; }
}
