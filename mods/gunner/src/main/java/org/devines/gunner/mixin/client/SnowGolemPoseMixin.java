package org.devines.gunner.mixin.client;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.SnowGolemEntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.devines.gunner.client.Holders;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SnowGolemEntityModel.class)
public abstract class SnowGolemPoseMixin implements Holders.Arms {
	@Shadow @Final private ModelPart head, rightArm, leftArm;

	@Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;)V", at = @At("TAIL"))
	private void gunner$hold(LivingEntityRenderState state, CallbackInfo ci) {
		if (state instanceof Holders.Holder holder && !holder.gunner$gun().isEmpty()) Holders.snowGolem(head, rightArm, leftArm);
	}

	@Override public void gunner$toHand(MatrixStack matrices) { Holders.toSnowHand(matrices, rightArm); }
}
