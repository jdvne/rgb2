package org.devines.gunner.mixin.client;

import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.entity.LivingEntity;
import org.devines.gunner.client.GunPoses;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Players come through here too. */
@Mixin(BipedEntityRenderer.class)
public abstract class BipedStateFillMixin {
	@Inject(method = "updateBipedRenderState", at = @At("TAIL"))
	private static void gunner$pose(LivingEntity entity, BipedEntityRenderState state, float delta, ItemModelManager models, CallbackInfo ci) {
		((GunPoses.Holder) state).gunner$setPose(GunPoses.of(entity));
	}
}
