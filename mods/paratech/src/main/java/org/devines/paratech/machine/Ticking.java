package org.devines.paratech.machine;

import net.minecraft.server.world.ServerWorld;

/** A block entity that runs on the server every tick, and can be fast-forwarded by calling this repeatedly. */
public interface Ticking {
	void serverTick(ServerWorld world);
}
