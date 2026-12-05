package org.devines.cheloniculture.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.Optional;

/**
 * Cheloniculture's worldgen structures, all built by code in {@link RuinPiece} (no templates): a buried turtle nest on
 * beaches (a gravel one on stony shores), a ruined lab on the sea floor, and tide gate ruins (a broken tide gate portal ring), sunken in the ocean or
 * buried in a beach.
 */
public class RuinStructure extends Structure {
	public enum Kind implements StringIdentifiable {
		NEST(5, 5, false), GRAVEL_NEST(5, 5, false), LAB(13, 11, true), TIDE_GATE(8, 5, true), BURIED_TIDE_GATE(8, 5, false);

		public static final Codec<Kind> CODEC = StringIdentifiable.createCodec(Kind::values);
		public final int width, depth;
		/** Sits on the sea floor (else on a beach, above sea level). */
		public final boolean underwater;
		/** A small mound that needs level, dry ground under all of it. */
		public final boolean nest;

		Kind(int width, int depth, boolean underwater) {
			this.width = width; this.depth = depth; this.underwater = underwater;
			this.nest = width == 5 && depth == 5 && !underwater;
		}

		@Override public String asString() { return name().toLowerCase(java.util.Locale.ROOT); }
	}

	public static final MapCodec<RuinStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		configCodecBuilder(i),
		Kind.CODEC.fieldOf("kind").forGetter(s -> s.kind)
	).apply(i, RuinStructure::new));

	/** Sea floor at least this far under the surface, so a ruin is never left high and dry. */
	static final int MIN_WATER_DEPTH = 5;

	final Kind kind;

	public RuinStructure(Config config, Kind kind) {
		super(config);
		this.kind = kind;
	}

	@Override
	protected Optional<StructurePosition> getStructurePosition(Context context) {
		ChunkGenerator gen = context.chunkGenerator();
		BlockRotation rotation = BlockRotation.random(context.random());
		long seed = context.random().nextLong();
		boolean turned = rotation == BlockRotation.CLOCKWISE_90 || rotation == BlockRotation.COUNTERCLOCKWISE_90;
		int sx = turned ? kind.depth : kind.width, sz = turned ? kind.width : kind.depth;
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getStartX() + 2, z = chunk.getStartZ() + 2;
		int sea = gen.getSeaLevel();
		int y;
		if (kind.underwater) {
			// lowest corner of the sea floor, so nothing floats; the foundation fills in under the rest
			int lowest = Integer.MAX_VALUE;
			for (int[] c : new int[][] {{0, 0}, {sx - 1, 0}, {0, sz - 1}, {sx - 1, sz - 1}, {sx / 2, sz / 2}}) {
				lowest = Math.min(lowest, gen.getHeightInGround(x + c[0], z + c[1], Heightmap.Type.OCEAN_FLOOR_WG, context.world(), context.noiseConfig()));
			}
			if (lowest > sea - 1 - MIN_WATER_DEPTH) return Optional.empty();
			y = lowest;
		} else {
			// beaches are thin: try a few spots across the chunk for dry ground just above the waterline
			y = Integer.MIN_VALUE;
			search:
			for (int ox = 0; ox <= 16 - sx; ox += 4) for (int oz = 0; oz <= 16 - sz; oz += 4) {
				int cx = chunk.getStartX() + ox + sx / 2, cz = chunk.getStartZ() + oz + sz / 2;
				int top = gen.getHeightInGround(cx, cz, Heightmap.Type.WORLD_SURFACE_WG, context.world(), context.noiseConfig());
				if (top < sea || top > sea + 6) continue; // not a cliff top, not under water
				if (gen.getHeightInGround(cx, cz, Heightmap.Type.OCEAN_FLOOR_WG, context.world(), context.noiseConfig()) != top) continue;
				// nests need level ground under the whole mound (no cliff edges, no hanging over water)
				if (kind.nest && !flat(context, chunk.getStartX() + ox, chunk.getStartZ() + oz, sx, sz, top)) continue;
				x = chunk.getStartX() + ox;
				z = chunk.getStartZ() + oz;
				y = top;
				break search;
			}
			if (y == Integer.MIN_VALUE) return Optional.empty();
		}
		BlockPos origin = new BlockPos(x, y, z);
		return Optional.of(new StructurePosition(origin, collector -> collector.addPiece(new RuinPiece(kind, origin, rotation, seed))));
	}

	/** Every column of the footprint is dry land within one block of {@code y}. */
	static boolean flat(Context context, int x0, int z0, int sx, int sz, int y) {
		ChunkGenerator gen = context.chunkGenerator();
		for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
			int top = gen.getHeightInGround(x0 + x, z0 + z, Heightmap.Type.WORLD_SURFACE_WG, context.world(), context.noiseConfig());
			if (Math.abs(top - y) > 1) return false;
			if (gen.getHeightInGround(x0 + x, z0 + z, Heightmap.Type.OCEAN_FLOOR_WG, context.world(), context.noiseConfig()) != top) return false;
		}
		return true;
	}

	@Override
	public StructureType<?> getType() { return ModStructures.RUIN; }
}
