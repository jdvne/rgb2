package org.devines.gunner.mixin.client;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.AllayEntityModel;
import net.minecraft.client.render.entity.state.AllayEntityRenderState;
import org.devines.gunner.client.GunPoses;
import org.devines.gunner.client.Holders;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AllayEntityModel.class)
public abstract class AllayPoseMixin {
	@Shadow @Final private ModelPart head, body, rightArm, leftArm;

	@Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/AllayEntityRenderState;)V", at = @At("TAIL"))
	private void gunner$hold(AllayEntityRenderState state, CallbackInfo ci) {
		GunPoses.Pose pose = ((GunPoses.Holder) state).gunner$pose();
		if (pose != GunPoses.Pose.NONE) Holders.allay(head, body, rightArm, leftArm);
	}
}
