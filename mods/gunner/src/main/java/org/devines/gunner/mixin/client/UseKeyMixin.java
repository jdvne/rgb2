package org.devines.gunner.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.ActionResult;
import org.devines.gunner.Gunner;
import org.devines.gunner.client.GunControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With a sniper rifle in hand the use button is the scope's, unless the scope has another. With other guns it aims when there is nothing to use: what came of using is told here. */
@Mixin(MinecraftClient.class)
public abstract class UseKeyMixin {
	@Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
	private void gunner$scope(CallbackInfo ci) { if (Gunner.enabled() && GunControl.takesUse((MinecraftClient) (Object) this)) ci.cancel(); }

	@ModifyExpressionValue(method = "doItemUse", at = {
		@At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;interactEntityAtLocation(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/hit/EntityHitResult;Lnet/minecraft/util/Hand;)Lnet/minecraft/util/ActionResult;"),
		@At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;interactEntity(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/Hand;)Lnet/minecraft/util/ActionResult;"),
		@At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;interactBlock(Lnet/minecraft/client/network/ClientPlayerEntity;Lnet/minecraft/util/Hand;Lnet/minecraft/util/hit/BlockHitResult;)Lnet/minecraft/util/ActionResult;"),
		@At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;interactItem(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/util/Hand;)Lnet/minecraft/util/ActionResult;")})
	private ActionResult gunner$used(ActionResult result) {
		if (result.isAccepted() && Gunner.enabled()) GunControl.used();
		return result;
	}
}
