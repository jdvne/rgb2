package org.devines.paratech.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.AbstractCookingRecipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.util.collection.DefaultedList;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Furnaces add the recipe's result count, not always one. Every vanilla recipe's count is one, so nothing else changes. */
@Mixin(AbstractFurnaceBlockEntity.class)
abstract class CountedSmeltingMixin {
	@ModifyArg(method = "craftRecipe", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;increment(I)V"))
	private static int paratech$addWholeResult(int one, @Local(ordinal = 1) ItemStack result) { return result.getCount(); }

	@ModifyReturnValue(method = "canAcceptRecipeOutput", at = @At("RETURN"))
	private static boolean paratech$needRoomForAll(boolean fits, @Local(argsOnly = true) @Nullable RecipeEntry<? extends AbstractCookingRecipe> recipe,
			@Local(argsOnly = true) DefaultedList<ItemStack> inventory, @Local(argsOnly = true) SingleStackRecipeInput input, @Local(argsOnly = true) DynamicRegistryManager registries) {
		if (!fits || recipe == null) return fits;
		int count = recipe.value().craft(input, registries).getCount();
		ItemStack out = inventory.get(2);
		return count <= 1 || out.isEmpty() || out.getCount() + count <= out.getMaxCount();
	}
}
