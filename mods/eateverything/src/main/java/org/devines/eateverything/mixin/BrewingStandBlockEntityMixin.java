package org.devines.eateverything.mixin;

import net.minecraft.block.entity.BrewingStandBlockEntity;
import net.minecraft.item.ItemStack;
import org.devines.eateverything.ModBrewing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets hoppers put honey bottles and mead into an empty bottle slot. */
@Mixin(BrewingStandBlockEntity.class)
abstract class BrewingStandBlockEntityMixin {
	@Inject(method = "isValid", at = @At("HEAD"), cancellable = true)
	private void eateverything$bottles(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (slot < 3 && ModBrewing.isBottle(stack)) cir.setReturnValue(((BrewingStandBlockEntity) (Object) this).getStack(slot).isEmpty());
	}
}
