package org.devines.briars.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.server.world.ServerWorld;
import org.devines.briars.CrownOfThorns;
import org.devines.briars.Quicksand;
import org.devines.packcore.PackCore;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Breathing under quicksand: none. And the crown of thorns, which mobs may wear too. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@Inject(method = "baseTick", at = @At("TAIL"))
	private void briars$tick(CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (!PackCore.isEnabled("briars") || !(self.getWorld() instanceof ServerWorld world)) return;
		Quicksand.breathe(world, self);
		CrownOfThorns.tick(world, self);
	}

	/** Vanilla gives air back anywhere but under water. */
	@Inject(method = "getNextAirOnLand", at = @At("HEAD"), cancellable = true)
	private void briars$noAir(int air, CallbackInfoReturnable<Integer> cir) {
		if (PackCore.isEnabled("briars") && Quicksand.smothers((LivingEntity) (Object) this)) cir.setReturnValue(air);
	}
}
