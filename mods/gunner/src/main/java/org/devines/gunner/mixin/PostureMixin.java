package org.devines.gunner.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import org.devines.gunner.move.Moves;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Crawling and sliding: the low box, on both sides, and no going over a ledge, as when crouching. */
@Mixin(PlayerEntity.class)
public abstract class PostureMixin {
	@Inject(method = "updatePose", at = @At("HEAD"), cancellable = true)
	private void gunner$low(CallbackInfo ci) {
		PlayerEntity self = (PlayerEntity) (Object) this;
		if (Moves.posture(self) == null || !Moves.can(self)) return;
		self.setPose(EntityPose.SWIMMING);
		ci.cancel();
	}

	@ModifyReturnValue(method = "clipAtLedge", at = @At("RETURN"))
	private boolean gunner$ledge(boolean sneaking) { return sneaking || Moves.posture((PlayerEntity) (Object) this) != null; }
}
