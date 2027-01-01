package org.devines.gunner.mixin;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.AbstractPiglinEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.world.World;
import org.devines.gunner.Gunner;
import org.devines.gunner.mob.MobGuns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A piglin's brain picks its fights and does its walking; the goal only aims and fires. */
@Mixin(PiglinEntity.class)
public abstract class PiglinGunMixin extends MobEntity {
	private PiglinGunMixin(EntityType<? extends MobEntity> type, World world) { super(type, world); }

	@Inject(method = "<init>", at = @At("TAIL"))
	private void gunner$canShoot(EntityType<? extends AbstractPiglinEntity> type, World world, CallbackInfo ci) {
		if (!world.isClient && Gunner.enabled()) goalSelector.add(MobGuns.priority(this), MobGuns.goal(this));
	}
}
