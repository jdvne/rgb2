package org.devines.playtest.mixin;

import net.minecraft.client.MinecraftClient;
import org.devines.playtest.Build;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Puts the build's name first in the window title. */
@Mixin(MinecraftClient.class)
public abstract class WindowTitleMixin {
	@Inject(method = "getWindowTitle", at = @At("RETURN"), cancellable = true)
	private void playtest$buildName(CallbackInfoReturnable<String> cir) {
		if (Build.CURRENT.named()) cir.setReturnValue(Build.CURRENT.name() + " | " + cir.getReturnValue());
	}
}
