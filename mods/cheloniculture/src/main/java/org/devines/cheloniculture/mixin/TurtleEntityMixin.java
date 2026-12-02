package org.devines.cheloniculture.mixin;

import net.minecraft.entity.passive.TurtleEntity;
import org.devines.cheloniculture.TurtleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TurtleEntity.class)
public abstract class TurtleEntityMixin {
	@Inject(method = "onGrowUp", at = @At("TAIL"))
	private void chelo$productiveDrops(CallbackInfo ci) {
		TurtleHooks.onGrowUp((TurtleEntity) (Object) this);
	}

	@Inject(method = "tickMovement", at = @At("TAIL"))
	private void chelo$goToSea(CallbackInfo ci) {
		TurtleHooks.seaTick((TurtleEntity) (Object) this);
	}
}
