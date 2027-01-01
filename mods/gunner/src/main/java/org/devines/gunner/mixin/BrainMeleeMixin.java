package org.devines.gunner.mixin;

import net.minecraft.entity.ai.brain.task.MeleeAttackTask;
import net.minecraft.entity.mob.MobEntity;
import org.devines.gunner.Gun;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nor does it hit anyone with the gun. */
@Mixin(MeleeAttackTask.class)
public abstract class BrainMeleeMixin {
	@Inject(method = "isHoldingUsableRangedWeapon", at = @At("HEAD"), cancellable = true)
	private static void gunner$gun(MobEntity mob, CallbackInfoReturnable<Boolean> cir) { if (Gun.of(mob.getMainHandStack()) != null) cir.setReturnValue(true); }
}
