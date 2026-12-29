package org.devines.paratech.mixin.client;

import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.client.StairCopies;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Somebody else lifted by an endless staircase doesn't glide up. */
@Mixin(LivingEntity.class)
abstract class StairLiftMixin {
	@Inject(method = "updateTrackedPositionAndAngles", at = @At("HEAD"))
	private void paratech$lifted(double x, double y, double z, float yaw, float pitch, int steps, CallbackInfo ci) {
		if ((Object) this instanceof OtherClientPlayerEntity player) StairCopies.moving(player, new Vec3d(x, y, z));
	}
}
