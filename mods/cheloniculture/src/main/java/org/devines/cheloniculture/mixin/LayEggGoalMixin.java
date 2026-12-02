package org.devines.cheloniculture.mixin;

import net.minecraft.entity.ai.goal.MoveToTargetPosGoal;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.server.world.ServerWorld;
import org.devines.cheloniculture.TurtleHooks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Egg laid: record the clutch (parents) at the egg position and size it from the mother's fertility. */
@Mixin(targets = "net.minecraft.entity.passive.TurtleEntity$LayEggGoal")
public abstract class LayEggGoalMixin extends MoveToTargetPosGoal {
	@Shadow @Final private TurtleEntity turtle;

	protected LayEggGoalMixin(PathAwareEntity mob, double speed, int range) { super(mob, speed, range); }

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/passive/TurtleEntity;setHasEgg(Z)V", shift = At.Shift.BEFORE))
	private void chelo$layClutch(CallbackInfo ci) {
		if (this.turtle.getWorld() instanceof ServerWorld world) TurtleHooks.onEggLaid(world, this.turtle, this.targetPos.up());
	}
}
