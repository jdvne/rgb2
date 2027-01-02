package org.devines.gunner.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.RotationAxis;
import org.devines.gunner.Tuning;
import org.devines.gunner.move.Lean;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leaning tilts the head, so the world turns the other way. The gun tilts with the head, and looks straight. */
@Mixin(GameRenderer.class)
public abstract class LeanTiltMixin {
	@WrapOperation(method = "renderWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;tiltViewWhenHurt(Lnet/minecraft/client/util/math/MatrixStack;F)V"))
	private void gunner$tilt(GameRenderer self, MatrixStack matrices, float delta, Operation<Void> hurt) {
		hurt.call(self, matrices, delta);
		MinecraftClient client = MinecraftClient.getInstance();
		Entity who = client.getCameraEntity();
		double out = who == null || !client.options.getPerspective().isFirstPerson() ? 0 : Lean.out(who, delta);
		if (out != 0) matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) out * Tuning.LEAN_TILT));
	}
}
