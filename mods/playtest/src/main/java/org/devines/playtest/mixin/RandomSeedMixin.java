package org.devines.playtest.mixin;

import net.minecraft.util.math.random.RandomSeed;
import org.devines.playtest.steady.Steady;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every {@code Random.create()} asks here for its seed. */
@Mixin(RandomSeed.class)
public class RandomSeedMixin {
	@Inject(method = "getSeed", at = @At("HEAD"), cancellable = true)
	private static void playtest$steady(CallbackInfoReturnable<Long> cir) {
		if (Steady.active()) cir.setReturnValue(Steady.next());
	}
}
