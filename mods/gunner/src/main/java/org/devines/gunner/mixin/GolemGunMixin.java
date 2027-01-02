package org.devines.gunner.mixin;

import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.SnowGolemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.devines.gunner.mob.GolemGuns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Golems can be given a gun and relieved of it. */
@Mixin({IronGolemEntity.class, SnowGolemEntity.class})
public abstract class GolemGunMixin {
	@Inject(method = "interactMob", at = @At("HEAD"), cancellable = true)
	private void gunner$giveGun(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
		ActionResult result = GolemGuns.use((MobEntity) (Object) this, player, hand);
		if (result != null) cir.setReturnValue(result);
	}
}
