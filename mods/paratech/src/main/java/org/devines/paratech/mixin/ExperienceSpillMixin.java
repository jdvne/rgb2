package org.devines.paratech.mixin;

import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.machine.Spills;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets {@link Spills} catch experience before it joins an orb that is already lying there. */
@Mixin(ExperienceOrbEntity.class)
abstract class ExperienceSpillMixin {
	@Inject(method = "spawn", at = @At("HEAD"), cancellable = true)
	private static void paratech$catch(ServerWorld world, Vec3d pos, int amount, CallbackInfo ci) {
		if (Spills.take(world, amount)) ci.cancel();
	}
}
