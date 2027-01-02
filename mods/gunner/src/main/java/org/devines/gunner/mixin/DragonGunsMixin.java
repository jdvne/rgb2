package org.devines.gunner.mixin;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.EnderDragonFrameTracker;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.world.World;
import org.devines.gunner.dragon.DragonGuns;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderDragonEntity.class)
public abstract class DragonGunsMixin extends MobEntity implements DragonGuns.Bearer {
	@Shadow @Final public EnderDragonFrameTracker frameTracker;
	@Unique private final DragonGuns gunner$guns = new DragonGuns((EnderDragonEntity) (Object) this);

	private DragonGunsMixin(EntityType<? extends MobEntity> type, World world) { super(type, world); }

	@Override public DragonGuns gunner$guns() { return gunner$guns; }

	@Inject(method = "tickMovement", at = @At("RETURN")) // it has several: dead, without a mind, alive
	private void gunner$fight(CallbackInfo ci) {
		// without a mind, as in a rig, vanilla never notes which way it is turned, and would draw it facing north
		if (isAiDisabled() && isAlive()) frameTracker.tick(getY(), getYaw());
		gunner$guns.tick();
	}
}
