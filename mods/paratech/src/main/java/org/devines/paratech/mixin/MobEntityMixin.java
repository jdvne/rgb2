package org.devines.paratech.mixin;

import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import org.devines.paratech.memetic.Cognitohazards;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cognitohazards go by the mob's own tick, so there is no list of mobs to keep, and none that isn't running is asked. */
@Mixin(MobEntity.class)
abstract class MobEntityMixin {
	@Inject(method = "baseTick", at = @At("TAIL"))
	private void paratech$hazards(CallbackInfo ci) {
		MobEntity mob = (MobEntity) (Object) this;
		if (mob.getWorld() instanceof ServerWorld world) Cognitohazards.tickMob(world, mob);
	}
}
