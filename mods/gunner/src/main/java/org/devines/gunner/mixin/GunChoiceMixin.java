package org.devines.gunner.mixin;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.item.ItemStack;
import org.devines.gunner.mob.MobGuns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Which weapon a mob would rather have. Piglins think of gold first, so they are asked before that. */
@Mixin({MobEntity.class, PiglinEntity.class})
public abstract class GunChoiceMixin {
	@Inject(method = "prefersNewEquipment", at = @At("HEAD"), cancellable = true)
	private void gunner$prefersGuns(ItemStack found, ItemStack held, EquipmentSlot slot, CallbackInfoReturnable<Boolean> cir) {
		Boolean prefers = MobGuns.prefers(found, held, slot);
		if (prefers != null) cir.setReturnValue(prefers);
	}
}
