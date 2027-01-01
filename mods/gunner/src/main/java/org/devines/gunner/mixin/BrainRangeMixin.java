package org.devines.gunner.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.task.TargetUtil;
import net.minecraft.entity.mob.MobEntity;
import org.devines.gunner.Gun;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A piglin with a gun stops coming closer where the gun likes to be. */
@Mixin(TargetUtil.class)
public abstract class BrainRangeMixin {
	@Inject(method = "isTargetWithinAttackRange", at = @At("HEAD"), cancellable = true)
	private static void gunner$gunRange(MobEntity mob, LivingEntity target, int less, CallbackInfoReturnable<Boolean> cir) {
		Gun gun = Gun.of(mob.getMainHandStack());
		if (gun != null) cir.setReturnValue(mob.isInRange(target, gun.use.keep()));
	}
}
