package org.devines.paratech.mixin.client;

import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import org.devines.paratech.client.HeartPull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An idle player whom an Iron Heart calls walks to it. After {@link KeyboardInputMixin}, which has nothing to say about it. Runs with a screen open too. */
@Mixin(value = KeyboardInput.class, priority = 1100)
abstract class HeartPullMixin extends Input {
	@Inject(method = "tick", at = @At("TAIL"))
	private void paratech$pull(CallbackInfo info) {
		if (movementForward != 0 || movementSideways != 0) return;
		float[] to = HeartPull.steer();
		if (to == null) return;
		movementSideways = to[0];
		movementForward = to[1];
	}
}
