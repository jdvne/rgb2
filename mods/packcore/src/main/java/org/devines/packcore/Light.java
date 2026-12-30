package org.devines.packcore;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/** For self-tests: the server works light out on another thread, some time after blocks change. */
public final class Light {
	/** Wait until the light around here is what the blocks make it. Call it between building something and testing what looks at light (crops, spawning, growth). */
	public static void settle(ServerWorld world, BlockPos pos) {
		var light = world.getChunkManager().getLightingProvider();
		var done = light.enqueue(pos.getX() >> 4, pos.getZ() >> 4);
		while (!done.isDone()) {
			light.tick();
			Thread.onSpinWait();
		}
	}

	private Light() {}
}
