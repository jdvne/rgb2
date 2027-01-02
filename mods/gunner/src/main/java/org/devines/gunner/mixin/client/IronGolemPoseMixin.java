package org.devines.gunner.mixin.client;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.IronGolemEntityModel;
import net.minecraft.client.render.entity.state.IronGolemEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.devines.gunner.client.Holders;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IronGolemEntityModel.class)
public abstract class IronGolemPoseMixin implements Holders.Arms {
	@Shadow @Final private ModelPart head, rightArm;

	@Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/IronGolemEntityRenderState;)V", at = @At("TAIL"))
	private void gunner$hold(IronGolemEntityRenderState state, CallbackInfo ci) {
		if (state instanceof Holders.Holder holder && !holder.gunner$gun().isEmpty()) Holders.ironGolem(head, rightArm, state.attackTicksLeft > 0);
	}

	@Override public void gunner$toHand(MatrixStack matrices) { Holders.toIronHand(matrices, rightArm); }
}
