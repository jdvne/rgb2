package org.devines.gunner.mixin.client;

import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import org.devines.gunner.client.MoveControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After Paratech's hazards (1000), which take keys away, and the Iron Heart's pull (1100), which is for those who press none: who leans or slides isn't idle. */
@Mixin(value = KeyboardInput.class, priority = 1200)
public abstract class MoveKeysMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void gunner$move(CallbackInfo ci) { MoveControl.step((Input) (Object) this); }
}
