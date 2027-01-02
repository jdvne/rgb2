package org.devines.gunner.mixin.client;

import net.minecraft.client.render.entity.IronGolemEntityRenderer;
import net.minecraft.client.render.entity.SnowGolemEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.LivingEntity;
import org.devines.gunner.client.Holders;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({IronGolemEntityRenderer.class, SnowGolemEntityRenderer.class})
public abstract class GolemStateFillMixin {
	@Inject(method = {
		"updateRenderState(Lnet/minecraft/entity/passive/IronGolemEntity;Lnet/minecraft/client/render/entity/state/IronGolemEntityRenderState;F)V",
		"updateRenderState(Lnet/minecraft/entity/passive/SnowGolemEntity;Lnet/minecraft/client/render/entity/state/SnowGolemEntityRenderState;F)V"}, at = @At("TAIL"))
	private void gunner$gun(@Coerce LivingEntity golem, @Coerce LivingEntityRenderState state, float delta, CallbackInfo ci) { Holders.see(golem, (Holders.Holder) state); }
}
