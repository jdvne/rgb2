package org.devines.gunner.mixin;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.BowAttackGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.world.World;
import org.devines.gunner.Gun;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A skeleton with a gun neither draws a bow nor runs up to hit somebody with it. */
@Mixin(AbstractSkeletonEntity.class)
public abstract class SkeletonGunMixin extends MobEntity {
	@Shadow @Final private BowAttackGoal<AbstractSkeletonEntity> bowAttackGoal;
	@Shadow @Final private MeleeAttackGoal meleeAttackGoal;

	private SkeletonGunMixin(EntityType<? extends MobEntity> type, World world) { super(type, world); }

	@Inject(method = "updateAttackType", at = @At("HEAD"), cancellable = true)
	private void gunner$shoot(CallbackInfo ci) {
		if (getWorld() == null || getWorld().isClient || Gun.of(getMainHandStack()) == null) return;
		goalSelector.remove(meleeAttackGoal);
		goalSelector.remove(bowAttackGoal);
		ci.cancel();
	}
}
