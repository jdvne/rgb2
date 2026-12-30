package org.devines.paratech.command;

import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.devines.packcore.Sections;
import org.devines.paratech.Paratech;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * /paratech worldgen: what only real terrain can show, run by {@code ./dev worldgen}. Prints PARATECH_WORLDGEN PASS/FAIL. It is slow, and terrain made on
 * other threads isn't quite the same every time, so a check here allows for that; whatever can do without belongs in {@link Selftest}.
 */
final class WorldgenChecks {
	static int run(ServerCommandSource src) {
		List<String> failures = new ArrayList<>();
		int[] checks = {0};
		BiConsumer<Boolean, String> check = (ok, msg) -> { checks[0]++; if (!ok) failures.add(msg); };
		Sections section = new Sections(Paratech.LOGGER, "paratech worldgen", check);
		ServerWorld world = src.getServer().getOverworld();
		section.run("natural glyphs", () -> MemeticSelftest.scattered(world, check));
		section.run("quiet library", () -> LibraryChecks.generated(world, check));
		section.run("obelisk", () -> obelisk(world, check));
		section.run("micro-factories", () -> MemeticSelftest.placement(world, check));
		section.run("sealed chamber", () -> ClassESelftest.natural(world, check));
		section.run("chamber sites", () -> ChamberChecks.sites(world, check));
		section.run("fastfoot spots", () -> FastfootChecks.spots(world, check));
		return Selftest.report(src, "PARATECH_WORLDGEN", failures, checks[0]);
	}

	private static void obelisk(ServerWorld world, BiConsumer<Boolean, String> check) {
		long start = System.nanoTime();
		BlockPos found = ParatechCommand.locate(world, world.getSpawnPos(), "basalt_obelisk", ParatechCommand.OBELISK_CELLS);
		Paratech.LOGGER.info("nearest obelisk to spawn: {} ({} ms)", found == null ? "none" : (int) Math.sqrt(found.getSquaredDistance(world.getSpawnPos().withY(found.getY()))) + " blocks", (System.nanoTime() - start) / 1_000_000);
		check.accept(found != null, "the finder reaches an obelisk");
	}

	private WorldgenChecks() {}
}
