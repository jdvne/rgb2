package org.devines.playtest.steady;

import com.mojang.brigadier.arguments.LongArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.random.RandomSeed;

/**
 * Makes the self-tests roll the same dice every run. {@code ./dev smoke} and {@code ./dev worldgen} start the server with {@code -Drgb2.steady=true} and
 * send {@code steady <seed>} before each mod's self-test: from then on every {@code Random.create()} on the server thread (each
 * entity makes one) draws its seed from a fixed sequence, and the worlds' own randoms and clocks start from fixed values.
 * Without the property there is no command, and nothing changes.
 */
public final class Steady implements ModInitializer {
	private static final long DAY = 24_000;
	private static Thread thread;
	private static long state;
	private static int runs;

	@Override
	public void onInitialize() {
		if (!Boolean.getBoolean("rgb2.steady")) return;
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, env) -> dispatcher.register(CommandManager.literal("steady").requires(s -> s.hasPermissionLevel(2))
			.then(CommandManager.argument("seed", LongArgumentType.longArg()).executes(c -> { start(c.getSource().getServer(), LongArgumentType.getLong(c, "seed")); return 1; }))));
	}

	private static void start(MinecraftServer server, long seed) {
		thread = Thread.currentThread();
		// a stretch of the sequence of its own for each self-test, far from the last: entities get their UUIDs from it too, and the
		// world refuses one that has the UUID of something the self-test before left behind
		state = seed + (RandomSeed.GOLDEN_RATIO_64 << 40) * runs++;
		// how long the server took to start must not show: the next whole 100 days, in the morning (never back, scheduled ticks would wait)
		var clock = server.getSaveProperties().getMainWorldProperties();
		clock.setTime((clock.getTime() / (100 * DAY) + 1) * 100 * DAY);
		for (ServerWorld world : server.getWorlds()) {
			world.setTimeOfDay(1_000);
			world.random.setSeed(next());
		}
	}

	/** Whether seeds asked for on this thread come from the fixed sequence. */
	public static boolean active() { return thread != null && Thread.currentThread() == thread; }

	public static long next() { return RandomSeed.mixStafford13(state += RandomSeed.GOLDEN_RATIO_64); }
}
