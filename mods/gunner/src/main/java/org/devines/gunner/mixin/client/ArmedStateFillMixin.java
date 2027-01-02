package org.devines.gunner.mixin.client;

import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.entity.LivingEntity;
import org.devines.gunner.client.GunPoses;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Everybody who can hold something: players, all bipeds, vexes and allays. */
@Mixin(ArmedEntityRenderState.class)
public abstract class ArmedStateFillMixin {
	@Inject(method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/ArmedEntityRenderState;Lnet/minecraft/client/item/ItemModelManager;)V", at = @At("TAIL"))
	private static void gunner$pose(LivingEntity entity, ArmedEntityRenderState state, ItemModelManager models, CallbackInfo ci) {
		((GunPoses.Holder) state).gunner$setPose(GunPoses.of(entity));
	}
}
