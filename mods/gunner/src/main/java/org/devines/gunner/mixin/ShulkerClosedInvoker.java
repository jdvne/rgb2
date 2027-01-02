package org.devines.gunner.mixin;

import net.minecraft.entity.mob.ShulkerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ShulkerEntity.class)
public interface ShulkerClosedInvoker {
	@Invoker("isClosed") boolean gunner$isClosed();
}
