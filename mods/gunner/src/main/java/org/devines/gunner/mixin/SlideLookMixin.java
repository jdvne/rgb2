package org.devines.gunner.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.devines.gunner.move.Moves;
import org.devines.gunner.move.Posture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A slide is feet first ({@code client/MovePoses}), so the body doesn't turn onto its belly meanwhile. */
@Mixin(LivingEntity.class)
public abstract class SlideLookMixin {
	@Shadow private float leaningPitch;
	@Shadow private float lastLeaningPitch;

	@Inject(method = "updateLeaningPitch", at = @At("HEAD"), cancellable = true)
	private void gunner$feetFirst(CallbackInfo ci) {
		if (!((Object) this instanceof PlayerEntity p) || Moves.posture(p) != Posture.SLIDING) return;
		lastLeaningPitch = leaningPitch;
		leaningPitch = Math.max(0, leaningPitch - 0.25f);
		ci.cancel();
	}
}
