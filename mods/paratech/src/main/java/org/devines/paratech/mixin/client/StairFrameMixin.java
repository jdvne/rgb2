package org.devines.paratech.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.ObjectAllocator;
import org.devines.paratech.client.StairCopies;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;

/** People in an endless staircase are drawn where the stairs seem to have them. */
@Mixin(WorldRenderer.class)
abstract class StairFrameMixin {
	@WrapMethod(method = "render")
	private void paratech$stairCopies(ObjectAllocator allocator, RenderTickCounter ticks, boolean outline, Camera camera, GameRenderer renderer, Matrix4f position, Matrix4f projection, Operation<Void> original) {
		StairCopies.draw(() -> original.call(allocator, ticks, outline, camera, renderer, position, projection));
	}
}
