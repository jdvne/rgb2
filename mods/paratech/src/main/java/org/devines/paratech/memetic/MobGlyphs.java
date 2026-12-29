package org.devines.paratech.memetic;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.Tuning;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The glyphs that do something to mobs, by chunk. There can be hundreds of mobs, nearly always with no such glyph about, so all of
 * them share one look at the world's list for each chunk, which is thrown away every {@link Tuning#GLYPH_INTERVAL_MOBS} ticks.
 */
public final class MobGlyphs {
	private static final Map<ServerWorld, MobGlyphs> ALL = new WeakHashMap<>();

	private final Long2ObjectMap<List<BlockPos>> chunks = new Long2ObjectOpenHashMap<>();
	private long round;

	/** As {@link GlyphBlock#near(ServerWorld, Vec3d, double)}, up to a round out of date. */
	static List<BlockPos> near(ServerWorld world, Vec3d at, double range) {
		MobGlyphs known = ALL.computeIfAbsent(world, w -> new MobGlyphs());
		long round = world.getTime() / Tuning.GLYPH_INTERVAL_MOBS;
		if (known.round != round) known.chunks.clear();
		known.round = round;
		return GlyphBlock.near(at, range, (x, z) -> known.chunks.computeIfAbsent(ChunkPos.toLong(x, z), c ->
			GlyphBlock.inChunk(world, x, z).stream().filter(p -> world.getBlockState(p).getBlock() instanceof GlyphBlock glyph && glyph.hazard.mobs).toList()));
	}

	/** For testing: look afresh, without waiting for the next round. */
	public static void forget(ServerWorld world) { ALL.remove(world); }

	private MobGlyphs() {}
}
