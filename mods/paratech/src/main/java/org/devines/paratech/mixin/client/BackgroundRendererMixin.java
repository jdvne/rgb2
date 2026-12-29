package org.devines.paratech.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Fog;
import org.devines.paratech.client.HazardView;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The Blindness cognitohazard closes the view in with dark fog. */
@Mixin(BackgroundRenderer.class)
abstract class BackgroundRendererMixin {
	@ModifyReturnValue(method = "applyFog", at = @At("RETURN"))
	private static Fog paratech$blindFog(Fog fog, @Local(argsOnly = true) Camera camera, @Local(argsOnly = true) BackgroundRenderer.FogType type) {
		return HazardView.blind(camera.getFocusedEntity()) ? HazardView.fog(fog, type == BackgroundRenderer.FogType.FOG_SKY) : fog;
	}

	@ModifyReturnValue(method = "getFogColor", at = @At("RETURN"))
	private static Vector4f paratech$blindColor(Vector4f color, @Local(argsOnly = true) Camera camera) {
		return HazardView.blind(camera.getFocusedEntity()) ? HazardView.color(color) : color;
	}
}
