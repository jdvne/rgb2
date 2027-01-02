package org.devines.gunner.mixin;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AllayEntity;
import net.minecraft.world.World;
import org.devines.gunner.Gunner;
import org.devines.gunner.mob.MobGuns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An allay's brain does its flying and fetching; the goals only pick an enemy, aim and fire. */
@Mixin(AllayEntity.class)
public abstract class AllayGunMixin extends MobEntity {
	private AllayGunMixin(EntityType<? extends MobEntity> type, World world) { super(type, world); }

	@Inject(method = "<init>", at = @At("TAIL"))
	private void gunner$canShoot(EntityType<? extends AllayEntity> type, World world, CallbackInfo ci) {
		if (world.isClient || !Gunner.enabled()) return;
		goalSelector.add(MobGuns.priority(this), MobGuns.goal(this));
		targetSelector.add(1, MobGuns.watch((AllayEntity) (Object) this));
	}
}
