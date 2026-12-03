package org.devines.cheloniculture.mixin;

import net.minecraft.entity.passive.TurtleEntity;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Genome;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Vanilla halves a walking turtle's speed every tick but never lets it fall under a fixed floor, which swallows most of a
 * speed bonus. Scaling that floor by the genes makes actual speed proportional to them.
 */
@Mixin(targets = "net.minecraft.entity.passive.TurtleEntity$TurtleMoveControl")
public abstract class TurtleMoveControlMixin {
	@Shadow @Final private TurtleEntity turtle;

	@ModifyArg(method = "updateVelocity", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"), index = 1)
	private float chelo$geneSpeedFloor(float floor) {
		Genome g = TurtleHooks.genomeOf(turtle);
		return g == null ? floor : floor * (float) g.speedFactor();
	}
}
