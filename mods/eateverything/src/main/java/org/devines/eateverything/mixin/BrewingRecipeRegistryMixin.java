package org.devines.eateverything.mixin;

import net.minecraft.item.ItemStack;
import net.minecraft.recipe.BrewingRecipeRegistry;
import org.devines.eateverything.ModBrewing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets the brewing stand make mead and vinegar, which are items, not potions (see {@link ModBrewing}). */
@Mixin(BrewingRecipeRegistry.class)
abstract class BrewingRecipeRegistryMixin {
	@Inject(method = "isValidIngredient", at = @At("HEAD"), cancellable = true)
	private void eateverything$ingredient(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (ModBrewing.isIngredient(stack)) cir.setReturnValue(true);
	}

	@Inject(method = "hasRecipe", at = @At("HEAD"), cancellable = true)
	private void eateverything$hasRecipe(ItemStack input, ItemStack ingredient, CallbackInfoReturnable<Boolean> cir) {
		if (ModBrewing.result(ingredient, input) != null) cir.setReturnValue(true);
	}

	@Inject(method = "craft", at = @At("HEAD"), cancellable = true)
	private void eateverything$craft(ItemStack ingredient, ItemStack input, CallbackInfoReturnable<ItemStack> cir) {
		ItemStack out = ModBrewing.result(ingredient, input);
		if (out != null) cir.setReturnValue(out);
	}
}
