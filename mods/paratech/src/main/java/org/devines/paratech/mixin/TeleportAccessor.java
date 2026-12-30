package org.devines.paratech.mixin;

import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The teleport a player's client has yet to confirm, which the endless staircase waits for. */
@Mixin(ServerPlayNetworkHandler.class)
public interface TeleportAccessor {
	/** Null when there is none. */
	@Accessor("requestedTeleportPos") Vec3d paratech$pendingTeleport();
	@Accessor("requestedTeleportId") int paratech$teleportId();
}
