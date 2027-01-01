package org.devines.gunner.mixin.client;

import net.minecraft.client.render.entity.model.AbstractZombieModel;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.DrownedEntityModel;
import net.minecraft.client.render.entity.model.PiglinEntityModel;
import net.minecraft.client.render.entity.model.SkeletonEntityModel;
import net.minecraft.client.render.entity.model.ZombieVillagerEntityModel;
import net.minecraft.client.render.entity.model.ZombifiedPiglinEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import org.devines.gunner.client.GunPoses;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** These move their arms after the biped's pose is worked out, so the gun's goes on again, last. */
@Mixin({AbstractZombieModel.class, DrownedEntityModel.class, ZombieVillagerEntityModel.class, SkeletonEntityModel.class, PiglinEntityModel.class, ZombifiedPiglinEntityModel.class})
public abstract class MobPoseMixin {
	@Inject(method = {
		"setAngles(Lnet/minecraft/client/render/entity/state/ZombieEntityRenderState;)V",
		"setAngles(Lnet/minecraft/client/render/entity/state/ZombieVillagerRenderState;)V",
		"setAngles(Lnet/minecraft/client/render/entity/state/SkeletonEntityRenderState;)V",
		"setAngles(Lnet/minecraft/client/render/entity/state/PiglinEntityRenderState;)V",
		"setAngles(Lnet/minecraft/client/render/entity/state/ZombifiedPiglinEntityRenderState;)V"}, at = @At("TAIL"))
	private void gunner$hold(@Coerce BipedEntityRenderState state, CallbackInfo ci) { GunPoses.apply((BipedEntityModel<?>) (Object) this, state); }
}
