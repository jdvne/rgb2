package org.devines.eateverything.mixin;

import net.minecraft.item.ItemStack;
import org.devines.eateverything.ModBrewing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets honey bottles and mead into the brewing stand's bottle slots (by hand and shift-click). */
@Mixin(targets = "net.minecraft.screen.BrewingStandScreenHandler$PotionSlot")
abstract class PotionSlotMixin {
	@Inject(method = "matches", at = @At("HEAD"), cancellable = true)
	private static void eateverything$bottles(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (ModBrewing.isBottle(stack)) cir.setReturnValue(true);
	}
}
