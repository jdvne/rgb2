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

/** The No Backwards Movement cognitohazard: the back key does nothing. Players move themselves, so this has to be on the client. */
@Mixin(KeyboardInput.class)
abstract class KeyboardInputMixin extends Input {
	@Inject(method = "tick", at = @At("TAIL"))
	private void paratech$noBackwards(CallbackInfo info) {
		ClientPlayerEntity player = MinecraftClient.getInstance().player;
		if (!playerInput.backward() || player == null || !Cognitohazards.noBackwards(player)) return;
		PlayerInput p = playerInput;
		playerInput = new PlayerInput(p.forward(), false, p.left(), p.right(), p.jump(), p.sneak(), p.sprint());
		movementForward = p.forward() ? 1 : 0;
	}
}
