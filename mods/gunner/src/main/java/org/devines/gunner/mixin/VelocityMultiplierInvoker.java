package org.devines.gunner.mixin;

import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** How much the block under somebody slows them: soul sand, honey. */
@Mixin(Entity.class)
public interface VelocityMultiplierInvoker {
	@Invoker("getVelocityMultiplier") float gunner$velocityMultiplier();
}
