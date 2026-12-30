package org.devines.briars.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.FishingBobberEntity;
import org.devines.briars.Quicksand;
import org.devines.packcore.PackCore;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A fishing rod pulls people out of quicksand. Runs on the hooked player's own client, on the server for the rest. */
@Mixin(FishingBobberEntity.class)
public abstract class FishingBobberEntityMixin {
	@Inject(method = "pullHookedEntity", at = @At("TAIL"))
	private void briars$haul(Entity entity, CallbackInfo ci) {
		Entity angler = ((FishingBobberEntity) (Object) this).getOwner();
		if (angler != null && PackCore.isEnabled("briars")) Quicksand.haul(entity, angler);
	}
}
