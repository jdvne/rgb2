package org.devines.gunner.recipe;

import net.minecraft.item.ItemStack;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.SpecialCraftingRecipe;
import net.minecraft.recipe.book.CraftingRecipeCategory;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.Unit;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.world.World;
import org.devines.gunner.Gun;
import org.devines.gunner.ModData;
import org.devines.gunner.ModItems;
import org.devines.gunner.item.GunItem;

/** A gun and a silencer make a silenced gun, which keeps all else about it; not a revolver. A silenced gun by itself comes apart into the two again. */
public class SilencerRecipe extends SpecialCraftingRecipe {
	public SilencerRecipe(CraftingRecipeCategory category) { super(category); }

	@Override public boolean matches(CraftingRecipeInput input, World world) { return !result(input).isEmpty(); }

	@Override public ItemStack craft(CraftingRecipeInput input, RegistryWrapper.WrapperLookup registries) { return result(input); }

	private static ItemStack result(CraftingRecipeInput input) {
		ItemStack gun = ItemStack.EMPTY;
		boolean silencer = false;
		for (ItemStack stack : input.getStacks()) {
			if (stack.isEmpty()) continue;
			if (Gun.of(stack) != null && gun.isEmpty()) gun = stack;
			else if (stack.isOf(ModItems.SILENCER) && !silencer) silencer = true;
			else return ItemStack.EMPTY;
		}
		if (gun.isEmpty() || silencer == GunItem.hasSilencer(gun) || silencer && !Gun.of(gun).silenceable()) return ItemStack.EMPTY;
		ItemStack out = gun.copyWithCount(1);
		if (silencer) out.set(ModData.SILENCED, Unit.INSTANCE);
		else out.remove(ModData.SILENCED);
		return out;
	}

	@Override
	public DefaultedList<ItemStack> getRecipeRemainders(CraftingRecipeInput input) {
		DefaultedList<ItemStack> left = DefaultedList.ofSize(input.size(), ItemStack.EMPTY);
		for (int i = 0; i < input.size(); i++) if (GunItem.hasSilencer(input.getStackInSlot(i))) left.set(i, new ItemStack(ModItems.SILENCER));
		return left;
	}

	@Override public RecipeSerializer<SilencerRecipe> getSerializer() { return ModItems.SILENCER_RECIPE; }
}
