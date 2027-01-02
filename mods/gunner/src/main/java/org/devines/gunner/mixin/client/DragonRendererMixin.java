package org.devines.gunner.mixin.client;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.DragonEntityModel;
import net.minecraft.client.render.entity.EnderDragonEntityRenderer;
import net.minecraft.client.render.entity.state.EnderDragonEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import org.devines.gunner.client.DragonGunView;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderDragonEntityRenderer.class)
public abstract class DragonRendererMixin {
	@Shadow @Final private DragonEntityModel model;

	@Inject(method = "updateRenderState(Lnet/minecraft/entity/boss/dragon/EnderDragonEntity;Lnet/minecraft/client/render/entity/state/EnderDragonEntityRenderState;F)V", at = @At("TAIL"))
	private void gunner$see(EnderDragonEntity dragon, EnderDragonEntityRenderState state, float delta, CallbackInfo ci) { DragonGunView.see(dragon, ((DragonGunView.Holder) state).gunner$guns(), delta); }

	@Inject(method = "render(Lnet/minecraft/client/render/entity/state/EnderDragonEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/DragonEntityModel;setAngles(Lnet/minecraft/client/render/entity/state/EnderDragonEntityRenderState;)V", shift = At.Shift.AFTER))
	private void gunner$guns(EnderDragonEntityRenderState state, MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {
		DragonGunView.render(state, (DragonGunView.Back) model, matrices, consumers, light);
	}
}
