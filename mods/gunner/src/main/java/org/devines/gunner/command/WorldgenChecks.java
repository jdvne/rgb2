package org.devines.gunner.command;

import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModBlocks;
import org.devines.packcore.Sections;

import java.util.ArrayList;
import java.util.List;

/** /gunner worldgen: that real terrain has lead in it, and Outposts on it, run by {@code ./dev worldgen}. Prints GUNNER_WORLDGEN PASS/FAIL. */
final class WorldgenChecks {
	static int run(ServerCommandSource src) {
		List<String> failures = new ArrayList<>();
		int[] checks = {0};
		Sections sections = new Sections(Gunner.LOGGER, "gunner worldgen", (ok, msg) -> { checks[0]++; if (!ok) failures.add(msg); });
		sections.run("outposts", () -> OutpostChecks.worldgen(src.getServer().getOverworld(), (ok, msg) -> { checks[0]++; if (!ok) failures.add(msg); }));
		sections.run("lead", () -> {
			ServerWorld world = src.getServer().getOverworld();
			ChunkPos spawn = new ChunkPos(world.getSpawnPos());
			int[] stone = {0}, deep = {0}, highest = {Integer.MIN_VALUE};
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++)
				world.getChunk(spawn.x + x, spawn.z + z).forEachBlockMatchingPredicate(GunnerCommand::isLead, (p, s) -> {
					if (s.isOf(ModBlocks.LEAD_ORE)) stone[0]++; else deep[0]++;
					highest[0] = Math.max(highest[0], p.getY());
				});
			Gunner.LOGGER.info("lead in 25 chunks: {} in stone, {} in deepslate, up to y {}", stone[0], deep[0], highest[0]);
			checks[0] += 2;
			if (stone[0] < 50 || deep[0] < 50) failures.add("25 chunks have at least 50 lead ore in stone and 50 in deepslate, got " + stone[0] + " and " + deep[0]);
			if (highest[0] > 90) failures.add("lead stays below y 90, got " + highest[0]);
		});
		return Selftest.report(src, "GUNNER_WORLDGEN", failures, checks[0]);
	}

	private WorldgenChecks() {}
}
