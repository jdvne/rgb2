package org.devines.gunner.mixin;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.IllagerEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.devines.gunner.Gun;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A pillager holds a gun as it holds a crossbow, and a raid's later waves don't swap it for one. */
@Mixin(PillagerEntity.class)
public abstract class PillagerGunMixin extends MobEntity {
	private PillagerGunMixin(EntityType<? extends MobEntity> type, World world) { super(type, world); }

	@Inject(method = "getState", at = @At("HEAD"), cancellable = true)
	private void gunner$hold(CallbackInfoReturnable<IllagerEntity.State> cir) { if (Gun.of(getMainHandStack()) != null) cir.setReturnValue(IllagerEntity.State.CROSSBOW_HOLD); }

	@Inject(method = "addBonusForWave", at = @At("HEAD"), cancellable = true)
	private void gunner$keep(ServerWorld world, int wave, boolean unused, CallbackInfo ci) { if (Gun.of(getMainHandStack()) != null) ci.cancel(); }
}
