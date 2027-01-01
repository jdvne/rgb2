package org.devines.gunner.mixin.client;

import net.minecraft.client.MinecraftClient;
import org.devines.gunner.Gunner;
import org.devines.gunner.client.GunControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With a sniper rifle in hand the use button is the scope's, unless the scope has another. */
@Mixin(MinecraftClient.class)
public abstract class UseKeyMixin {
	@Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
	private void gunner$scope(CallbackInfo ci) { if (Gunner.enabled() && GunControl.takesUse((MinecraftClient) (Object) this)) ci.cancel(); }
}
