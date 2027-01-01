package org.devines.rubies.command;

import net.minecraft.block.BlockState;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.devines.rubies.ModBlocks;
import org.devines.rubies.Rubies;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** /rubies worldgen: counts the gem ores in real terrain round spawn. Prints RUBIES_WORLDGEN PASS/FAIL for {@code ./dev worldgen}. */
final class OreChecks {
	/** 13 chunks across, 169 in all: some 21 patches of each gem, so luck can't decide a check. */
	private static final int RADIUS = 6;

	/** How much of an ore there is, in how many chunks, and how high it lies. */
	private static final class Tally {
		final Predicate<BlockState> ore;
		int count, deep, chunks, low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
		long heights;

		Tally(Predicate<BlockState> ore) { this.ore = ore; }

		void add(ServerWorld world, WorldChunk chunk) {
			int before = count;
			ChunkSection[] sections = chunk.getSectionArray();
			for (int i = 0; i < sections.length; i++) {
				if (sections[i].isEmpty() || !sections[i].hasAny(ore)) continue;
				int bottom = world.sectionIndexToCoord(i) << 4;
				for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
					BlockState s = sections[i].getBlockState(x, y, z);
					if (!ore.test(s)) continue;
					count++;
					if (s.isOf(ModBlocks.DEEPSLATE_RUBY_ORE) || s.isOf(ModBlocks.DEEPSLATE_SAPPHIRE_ORE)) deep++;
					heights += bottom + y;
					low = Math.min(low, bottom + y);
					high = Math.max(high, bottom + y);
				}
			}
			if (count > before) chunks++;
		}

		double mean() { return count == 0 ? Double.NaN : heights / (double) count; }

		@Override public String toString() {
			return String.format("%d ore (%d in deepslate) in %d chunks, y %d to %d, %.0f on average", count, deep, chunks, low, high, mean());
		}
	}

	static int run(ServerCommandSource src) {
		ServerWorld world = src.getServer().getOverworld();
		ChunkPos home = new ChunkPos(world.getSpawnPos());
		Tally ruby = new Tally(RubiesCommand::isRuby), sapphire = new Tally(RubiesCommand::isSapphire);
		for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++) {
			WorldChunk chunk = world.getChunk(home.x + x, home.z + z);
			ruby.add(world, chunk);
			sapphire.add(world, chunk);
		}
		Rubies.LOGGER.info("RUBIES ore in {} chunks: ruby {}; sapphire {}", (2 * RADIUS + 1) * (2 * RADIUS + 1), ruby, sapphire);
		List<String> failures = new ArrayList<>();
		if (ruby.count == 0 || sapphire.count == 0) failures.add("both gems generate: ruby " + ruby + ", sapphire " + sapphire);
		else {
			if (sapphire.mean() < ruby.mean() + 15) failures.add("sapphires lie well above rubies: ruby " + ruby + ", sapphire " + sapphire);
			if (sapphire.count * 3 < ruby.count || ruby.count * 3 < sapphire.count) failures.add("the gems are about as rare as each other: ruby " + ruby + ", sapphire " + sapphire);
		}
		String result = failures.isEmpty() ? "RUBIES_WORLDGEN PASS (ruby: " + ruby + ", sapphire: " + sapphire + ")" : "RUBIES_WORLDGEN FAIL: " + String.join("; ", failures);
		Rubies.LOGGER.info(result);
		src.sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}

	private OreChecks() {}
}
