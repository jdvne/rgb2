package org.devines.paratech.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WorldRenderer;
import org.devines.paratech.client.HazardView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** No sky for the Blindness cognitohazard, as for the effect: it would shine through the fog. */
@Mixin(WorldRenderer.class)
abstract class WorldRendererMixin {
	@ModifyReturnValue(method = "hasBlindnessOrDarkness", at = @At("RETURN"))
	private boolean paratech$blindSky(boolean blind, @Local(argsOnly = true) Camera camera) { return blind || HazardView.blind(camera.getFocusedEntity()); }
}
