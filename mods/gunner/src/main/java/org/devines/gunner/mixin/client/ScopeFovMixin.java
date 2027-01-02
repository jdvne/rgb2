package org.devines.gunner.mixin.client;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.MinecraftClient;
import org.devines.gunner.Tuning;
import org.devines.gunner.client.Scope;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A sniper rifle's scope doesn't zoom as far as a spyglass, and looking along the sights of another gun only a little. */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class ScopeFovMixin {
	@Inject(method = "getFovMultiplier", at = @At("HEAD"), cancellable = true)
	private void gunner$zoom(boolean firstPerson, float scale, CallbackInfoReturnable<Float> cir) {
		if (firstPerson && (Scope.isUp() || Scope.isAimed()) && (Object) this == MinecraftClient.getInstance().player) cir.setReturnValue(Scope.isUp() ? Tuning.SCOPE_VIEW : Tuning.AIMED_VIEW);
	}
}
