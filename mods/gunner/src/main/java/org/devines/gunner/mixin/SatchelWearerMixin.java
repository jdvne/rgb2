package org.devines.gunner.mixin;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import org.devines.gunner.item.SatchelItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla asks who may wear something only of dispensers and players: a mob that finds a satchel doesn't put it on. */
@Mixin(MobEntity.class)
public abstract class SatchelWearerMixin {
	@Inject(method = "prefersNewEquipment", at = @At("HEAD"), cancellable = true)
	private void gunner$notForMobs(ItemStack found, ItemStack worn, EquipmentSlot slot, CallbackInfoReturnable<Boolean> cir) { if (slot == EquipmentSlot.CHEST && SatchelItem.is(found)) cir.setReturnValue(false); }
}
