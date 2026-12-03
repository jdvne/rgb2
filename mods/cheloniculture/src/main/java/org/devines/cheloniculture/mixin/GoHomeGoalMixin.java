package org.devines.cheloniculture.mixin;

import net.minecraft.entity.passive.TurtleEntity;
import org.devines.cheloniculture.TurtleHooks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Our turtles don't walk home to lay. Without an egg they still drift back as vanilla turtles do. */
@Mixin(targets = "net.minecraft.entity.passive.TurtleEntity$GoHomeGoal")
public abstract class GoHomeGoalMixin {
	@Shadow @Final private TurtleEntity turtle;

	// shouldContinue too: the goal holds no controls, so a trip already under way would keep running after mating
	@Inject(method = {"canStart", "shouldContinue"}, at = @At("HEAD"), cancellable = true)
	private void chelo$stayToLay(CallbackInfoReturnable<Boolean> cir) {
		if (this.turtle.hasEgg() && TurtleHooks.isOurs(this.turtle)) cir.setReturnValue(false);
	}
}
