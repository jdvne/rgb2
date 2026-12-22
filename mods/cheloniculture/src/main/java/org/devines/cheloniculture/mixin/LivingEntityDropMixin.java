package org.devines.cheloniculture.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.server.world.ServerWorld;
import org.devines.cheloniculture.Saddles;
import org.devines.cheloniculture.TurtleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Killing one of our turtles gives nothing (no loot, no XP) but what a synergy adds: with Eat Everything, its meat. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDropMixin {
	@Inject(method = "drop", at = @At("HEAD"), cancellable = true)
	private void chelo$noKillRewards(ServerWorld world, DamageSource source, CallbackInfo ci) {
		if ((Object) this instanceof TurtleEntity turtle) {
			Saddles.drop(world, turtle); // the player's own saddle, gear and cargo are not a kill reward
			if (TurtleHooks.isOurs(turtle)) {
				TurtleHooks.deathDrops(world, turtle, source);
				ci.cancel();
			}
		}
	}
}
