package org.devines.cheloniculture.mixin.client;

import net.minecraft.client.render.entity.TurtleEntityRenderer;
import net.minecraft.client.render.entity.state.TurtleEntityRenderState;
import net.minecraft.entity.passive.TurtleEntity;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.client.TintHolder;
import org.devines.cheloniculture.genetics.Genome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TurtleEntityRenderer.class)
public class TurtleEntityRendererMixin {
	@Inject(method = "updateRenderState(Lnet/minecraft/entity/passive/TurtleEntity;Lnet/minecraft/client/render/entity/state/TurtleEntityRenderState;F)V", at = @At("TAIL"))
	private void chelo$readTint(TurtleEntity turtle, TurtleEntityRenderState state, float tickDelta, CallbackInfo ci) {
		Genome g = TurtleHooks.genomeOf(turtle);
		((TintHolder) state).chelo$setTint(g == null ? -1 : 0xFF000000 | g.turtleType().tint());
	}
}
