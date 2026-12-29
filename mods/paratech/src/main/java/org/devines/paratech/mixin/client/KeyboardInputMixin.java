package org.devines.paratech.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.PlayerInput;
import org.devines.paratech.memetic.Cognitohazards;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The No Backwards Movement and Tunneled cognitohazards: the back key does nothing, or the left and right ones. Players move themselves, so this has to be on the client. */
@Mixin(KeyboardInput.class)
abstract class KeyboardInputMixin extends Input {
	@Inject(method = "tick", at = @At("TAIL"))
	private void paratech$noBackwards(CallbackInfo info) {
		ClientPlayerEntity player = MinecraftClient.getInstance().player;
		PlayerInput p = playerInput;
		if (player == null || !p.backward() && !p.left() && !p.right()) return;
		boolean back = p.backward() && !Cognitohazards.noBackwards(player), sideways = !Cognitohazards.noSideways(player);
		playerInput = new PlayerInput(p.forward(), back, p.left() && sideways, p.right() && sideways, p.jump(), p.sneak(), p.sprint());
		if (p.backward() && !back) movementForward = p.forward() ? 1 : 0;
		if (!sideways) movementSideways = 0;
	}
}
