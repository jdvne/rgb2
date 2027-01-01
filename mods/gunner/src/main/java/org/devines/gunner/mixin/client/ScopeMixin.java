package org.devines.gunner.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import org.devines.gunner.client.Scope;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Looking through the scope is looking through a spyglass: vanilla then draws its rim, hides the hands and slows the mouse. */
@Mixin(PlayerEntity.class)
public abstract class ScopeMixin {
	@Inject(method = "isUsingSpyglass", at = @At("HEAD"), cancellable = true)
	private void gunner$scope(CallbackInfoReturnable<Boolean> cir) {
		if (Scope.isUp() && (Object) this == MinecraftClient.getInstance().player) cir.setReturnValue(true);
	}
}
