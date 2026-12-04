package org.devines.cheloniculture.mixin;

import com.mojang.serialization.Lifecycle;
import net.minecraft.world.level.LevelProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Worldgen shipped by mods (our structures) is tagged "experimental" by vanilla, which nags with an "Experimental
 * Settings" screen on every world load. Nothing about it is experimental, so report the world as stable.
 */
@Mixin(LevelProperties.class)
public abstract class LevelPropertiesMixin {
	@Inject(method = "getLifecycle", at = @At("HEAD"), cancellable = true)
	private void chelo$stable(CallbackInfoReturnable<Lifecycle> cir) {
		cir.setReturnValue(Lifecycle.stable());
	}
}
