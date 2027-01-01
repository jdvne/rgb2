package org.devines.gunner.mixin;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import org.devines.gunner.mob.MobGuns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Which weapon a mob would rather have, and what it drops of its own gun. */
@Mixin(MobEntity.class)
public abstract class MobGunMixin {
	@Shadow protected abstract float getDropChance(EquipmentSlot slot);

	@Inject(method = "prefersNewEquipment", at = @At("HEAD"), cancellable = true)
	private void gunner$prefersGuns(ItemStack found, ItemStack held, EquipmentSlot slot, CallbackInfoReturnable<Boolean> cir) {
		Boolean prefers = MobGuns.prefers(found, held, slot);
		if (prefers != null) cir.setReturnValue(prefers);
	}

	@Inject(method = "dropEquipment(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/entity/damage/DamageSource;Z)V", at = @At("HEAD"))
	private void gunner$dropGun(ServerWorld world, DamageSource source, boolean byPlayer, CallbackInfo ci) {
		MobGuns.died((MobEntity) (Object) this, getDropChance(EquipmentSlot.MAINHAND), byPlayer);
	}
}
