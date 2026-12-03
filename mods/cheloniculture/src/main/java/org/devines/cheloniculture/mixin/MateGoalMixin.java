package org.devines.cheloniculture.mixin;

import net.minecraft.entity.ai.goal.AnimalMateGoal;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.TurtleEntity;
import org.devines.cheloniculture.TurtleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turtle mating: remember both parents' genomes on the mother until she lays, and set each parent's own cooldown. */
@Mixin(targets = "net.minecraft.entity.passive.TurtleEntity$MateGoal")
public abstract class MateGoalMixin extends AnimalMateGoal {
	protected MateGoalMixin(AnimalEntity animal, double speed) { super(animal, speed); }

	@Inject(method = "breed", at = @At("HEAD"))
	private void chelo$captureParents(CallbackInfo ci) {
		if (this.animal instanceof TurtleEntity mother && this.mate instanceof TurtleEntity father) {
			TurtleHooks.recordParents(mother, father);
		}
	}

	/** Vanilla gives both parents a flat cooldown; fertility decides how long it really is. */
	@Inject(method = "breed", at = @At("TAIL"))
	private void chelo$cooldown(CallbackInfo ci) {
		for (AnimalEntity parent : new AnimalEntity[] {this.animal, this.mate}) {
			if (parent instanceof TurtleEntity t) t.setBreedingAge(TurtleHooks.ensureGenome(t).breedCooldownTicks());
		}
	}
}
