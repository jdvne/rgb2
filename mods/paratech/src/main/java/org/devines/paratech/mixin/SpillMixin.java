package org.devines.paratech.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import org.devines.paratech.machine.Spills;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets {@link Spills} catch what a container spills while a Breaking Machine breaks it. */
@Mixin(ServerWorld.class)
abstract class SpillMixin {
	@Inject(method = "spawnEntity", at = @At("HEAD"), cancellable = true)
	private void paratech$catch(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (Spills.take((ServerWorld) (Object) this, entity)) cir.setReturnValue(true);
	}
}
