package org.devines.gunner.mixin;

import net.minecraft.server.network.ServerPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** So that flying by Heavy Recoil isn't taken for cheating, which vanilla kicks for after four seconds. */
@Mixin(ServerPlayNetworkHandler.class)
public interface FloatingTicksAccessor {
	@Accessor("floatingTicks") void gunner$setFloatingTicks(int ticks);
}
