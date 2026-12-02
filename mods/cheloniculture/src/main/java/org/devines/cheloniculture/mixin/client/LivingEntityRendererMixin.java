package org.devines.cheloniculture.mixin.client;

import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import org.devines.cheloniculture.client.TintHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the per-turtle tint as the model's colour multiplier. */
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
	@Inject(method = "getMixColor", at = @At("HEAD"), cancellable = true)
	private void chelo$tint(LivingEntityRenderState state, CallbackInfoReturnable<Integer> cir) {
		if (state instanceof TintHolder h && h.chelo$getTint() != -1) cir.setReturnValue(h.chelo$getTint());
	}
}
