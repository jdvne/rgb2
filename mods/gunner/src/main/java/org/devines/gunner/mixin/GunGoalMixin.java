package org.devines.gunner.mixin;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.entity.mob.VexEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.SnowGolemEntity;
import net.minecraft.world.World;
import org.devines.gunner.Gunner;
import org.devines.gunner.mob.MobGuns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zombies and skeletons of all kinds, pillagers, vexes and golems can use a gun. */
@Mixin({ZombieEntity.class, AbstractSkeletonEntity.class, PillagerEntity.class, VexEntity.class, IronGolemEntity.class, SnowGolemEntity.class})
public abstract class GunGoalMixin extends MobEntity {
	private GunGoalMixin(EntityType<? extends MobEntity> type, World world) { super(type, world); }

	@Inject(method = "initGoals", at = @At("TAIL"))
	private void gunner$canShoot(CallbackInfo ci) { if (Gunner.enabled()) goalSelector.add(MobGuns.priority(this), MobGuns.goal(this)); }
}
