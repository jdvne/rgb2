package org.devines.gunner.mixin.client;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.devines.gunner.client.MovePoses;
import org.devines.gunner.move.Moves;
import org.devines.gunner.move.Posture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public abstract class MoveLookMixin {
	@Inject(method = "updateRenderState(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V", at = @At("TAIL"))
	private void gunner$look(AbstractClientPlayerEntity player, PlayerEntityRenderState state, float delta, CallbackInfo ci) {
		MovePoses.fill(player, ((MovePoses.Holder) state).gunner$look(), delta);
		Posture posture = Moves.posture(player);
		if (posture != null) state.isInSneakingPose = false; // the crouch key may be down as well
		if (posture == Posture.SLIDING) state.isSwimming = false;
	}

	@Inject(method = "setupTransforms(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;FF)V", at = @At("HEAD"))
	private void gunner$lean(PlayerEntityRenderState state, MatrixStack matrices, float yaw, float scale, CallbackInfo ci) { MovePoses.lean(((MovePoses.Holder) state).gunner$look(), matrices); }

	@Inject(method = "setupTransforms(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;FF)V", at = @At("TAIL"))
	private void gunner$slide(PlayerEntityRenderState state, MatrixStack matrices, float yaw, float scale, CallbackInfo ci) { MovePoses.slide(((MovePoses.Holder) state).gunner$look(), matrices); }
}
