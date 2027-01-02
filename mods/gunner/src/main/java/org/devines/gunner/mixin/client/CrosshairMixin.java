package org.devines.gunner.mixin.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.devines.gunner.client.Scope;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Aiming, the gun's own sights are where the crosshair was. */
@Mixin(InGameHud.class)
public abstract class CrosshairMixin {
	@Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
	private void gunner$sights(DrawContext context, RenderTickCounter counter, CallbackInfo ci) { if (Scope.isAimed()) ci.cancel(); }
}
