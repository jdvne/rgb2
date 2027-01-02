package org.devines.gunner.mixin;

import net.minecraft.entity.EntityData;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.entity.mob.VexEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import org.devines.gunner.mob.MobGuns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Now and then one spawns with a gun. */
@Mixin({ZombieEntity.class, AbstractSkeletonEntity.class, PiglinEntity.class, PillagerEntity.class, VexEntity.class})
public abstract class SpawnGunMixin {
	@Inject(method = "initialize", at = @At("TAIL"))
	private void gunner$arm(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason, EntityData data, CallbackInfoReturnable<EntityData> cir) {
		MobGuns.spawned((MobEntity) (Object) this, world, reason);
	}
}
