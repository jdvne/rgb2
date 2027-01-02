package org.devines.paratech.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.Pool;
import org.devines.paratech.client.SplitView;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Split Vision cognitohazard: a wider view of the world, bent into two before the hand is drawn. */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Shadow @Final private MinecraftClient client;
	@Shadow @Final private Pool pool;

	/** The first is what the world is drawn with. */
	@WrapOperation(method = "renderWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;getBasicProjectionMatrix(F)Lorg/joml/Matrix4f;", ordinal = 0))
	private Matrix4f paratech$wide(GameRenderer renderer, float fov, Operation<Matrix4f> original, @Local(argsOnly = true) RenderTickCounter ticks) {
		return SplitView.begin(client, original.call(renderer, fov), fov, ticks.getTickDelta(true));
	}

	/** The second is what is in view. */
	@WrapOperation(method = "renderWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;getBasicProjectionMatrix(F)Lorg/joml/Matrix4f;", ordinal = 1))
	private Matrix4f paratech$inView(GameRenderer renderer, float fov, Operation<Matrix4f> original) { return SplitView.frustum(client, original.call(renderer, fov)); }

	@Inject(method = "renderWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/util/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lnet/minecraft/client/render/GameRenderer;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V", shift = At.Shift.AFTER))
	private void paratech$bend(CallbackInfo info) { SplitView.bend(client, pool); }

	@WrapWithCondition(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;drawEntityOutlinesFramebuffer()V"))
	private boolean paratech$outlined(WorldRenderer renderer) { return !SplitView.outlined(); }
}
