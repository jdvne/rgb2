package org.devines.paratech.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.devines.paratech.client.SplitView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With Split Vision, each eye has its own crosshair. */
@Mixin(InGameHud.class)
abstract class InGameHudMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void paratech$strip(DrawContext context, RenderTickCounter ticks, CallbackInfo info) { SplitView.strip(context); }

	@WrapMethod(method = "renderCrosshair")
	private void paratech$crosshairs(DrawContext context, RenderTickCounter ticks, Operation<Void> original) { SplitView.crosshairs(context, () -> original.call(context, ticks)); }
}
