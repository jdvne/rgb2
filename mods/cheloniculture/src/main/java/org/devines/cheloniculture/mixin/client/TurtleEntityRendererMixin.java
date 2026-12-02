package org.devines.cheloniculture.mixin.client;

import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.TurtleEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.state.TurtleEntityRenderState;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.client.TurtleTagFeature;
import org.devines.cheloniculture.client.TypeHolder;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

/** Per-type turtle textures (assets/cheloniculture/textures/entity/turtle/<type>.png; green = vanilla). */
@Mixin(TurtleEntityRenderer.class)
public class TurtleEntityRendererMixin {
	private static final Map<String, Identifier> TEXTURES = new HashMap<>();

	@Inject(method = "updateRenderState(Lnet/minecraft/entity/passive/TurtleEntity;Lnet/minecraft/client/render/entity/state/TurtleEntityRenderState;F)V", at = @At("TAIL"))
	private void chelo$readType(TurtleEntity turtle, TurtleEntityRenderState state, float tickDelta, CallbackInfo ci) {
		Genome g = TurtleHooks.genomeOf(turtle);
		((TypeHolder) state).chelo$setType(g == null || g.turtleType() == TurtleTypes.GREEN ? "" : g.type());
		String side = TurtleHooks.tagSide(turtle);
		((TypeHolder) state).chelo$setTagSide(side == null ? 0 : side.equals("left") ? 1 : 2);
	}

	/** Adds the ear-tag layer to the turtle renderer. */
	@Inject(method = "<init>", at = @At("TAIL"))
	@SuppressWarnings({"unchecked", "rawtypes"})
	private void chelo$addTagLayer(EntityRendererFactory.Context context, CallbackInfo ci) {
		((LivingEntityRendererAccessor) this).chelo$addFeature(new TurtleTagFeature((FeatureRendererContext) this));
	}

	@Inject(method = "getTexture(Lnet/minecraft/client/render/entity/state/TurtleEntityRenderState;)Lnet/minecraft/util/Identifier;", at = @At("HEAD"), cancellable = true)
	private void chelo$texture(TurtleEntityRenderState state, CallbackInfoReturnable<Identifier> cir) {
		String type = ((TypeHolder) state).chelo$getType();
		if (!type.isEmpty()) {
			cir.setReturnValue(TEXTURES.computeIfAbsent(type, t -> Identifier.of(Cheloniculture.MOD_ID, "textures/entity/turtle/" + t + ".png")));
		}
	}
}
