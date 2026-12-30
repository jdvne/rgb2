package org.devines.cheloniculture.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.BlockState;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.VerticalBlockSample;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Cheloniculture's worldgen structures, all built by code in {@link RuinPiece} (no templates): a buried turtle nest on
 * beaches (a gravel one on stony shores), a ruined lab on the sea floor, and tide gate ruins (a broken tide gate portal ring), sunken in the ocean or
 * buried in a beach. Of the other dimensions: a nest on the floor of a soul sand valley, and one hanging under an outer End island.
 */
public class RuinStructure extends Structure {
	public enum Kind implements StringIdentifiable {
		NEST(5, 5, false), GRAVEL_NEST(5, 5, false), LAB(13, 11, true), TIDE_GATE(8, 5, true), BURIED_TIDE_GATE(8, 5, false),
		SOUL_NEST(5, 5, false), END_NEST(5, 5, false);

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
		if (kind == Kind.SOUL_NEST || kind == Kind.END_NEST) {
			// the biome is nearly the same all through a chunk, and far quicker to ask for than rock
			ChunkPos here = context.chunkPos();
			if (!context.biomePredicate().test(context.biomeSource().getBiome(BiomeCoords.fromBlock(here.getCenterX()), BiomeCoords.fromBlock(64), BiomeCoords.fromBlock(here.getCenterZ()),
				context.noiseConfig().getMultiNoiseSampler()))) return Optional.empty();
			BlockPos spot = kind == Kind.END_NEST ? underIsland(context) : cavernFloor(context, seed);
			if (spot == null) return Optional.empty();
			x = spot.getX(); y = spot.getY(); z = spot.getZ();
		} else if (kind.underwater) {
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

	/** The noise's own blocks in one column, before surface rules, caves and features. */
	private static VerticalBlockSample column(Context context, int x, int z) {
		return context.chunkGenerator().getColumnSample(x, z, context.world(), context.noiseConfig());
	}

	private static boolean rock(VerticalBlockSample column, int y) {
		BlockState s = column.getState(y);
		return !s.isAir() && s.getFluidState().isEmpty();
	}

	/** Air over a soul nest, and rock under it: at least this much. */
	static final int HEADROOM = 5, FLOOR_ROCK = 3;

	private static boolean floor(VerticalBlockSample column, int y) {
		for (int i = 0; i < FLOOR_ROCK; i++) if (!rock(column, y - i)) return false;
		for (int i = 1; i <= HEADROOM; i++) if (!column.getState(y + i).isAir()) return false;
		return true;
	}

	/**
	 * A level cavern floor somewhere in the chunk, over the lava sea. The Nether has several floors in a column, all as good: which one is
	 * tried first is the seed's.
	 */
	@org.jetbrains.annotations.Nullable
	private static BlockPos cavernFloor(Context context, long seed) {
		int lowest = context.chunkGenerator().getSeaLevel() + 1, highest = context.world().getTopYInclusive() - HEADROOM - 8;
		highest = Math.min(highest, context.chunkGenerator().getMinimumY() + context.chunkGenerator().getWorldHeight() - HEADROOM - 8);
		for (int ox = 0; ox <= 11; ox += 4) for (int oz = 0; oz <= 11; oz += 4) {
			int x = context.chunkPos().getStartX() + ox, z = context.chunkPos().getStartZ() + oz;
			VerticalBlockSample middle = column(context, x + 2, z + 2);
			List<Integer> floors = new ArrayList<>();
			for (int y = lowest; y <= highest; y++) if (floor(middle, y)) floors.add(y);
			for (int i = 0; i < floors.size(); i++) {
				int y = floors.get((int) Math.floorMod(seed + i, (long) floors.size()));
				if (level(context, x, z, c -> floor(c, y) || floor(c, y - 1) || floor(c, y + 1))) return new BlockPos(x, y, z);
			}
		}
		return null;
	}

	/** Rock over an End nest: at least this much, so it hangs under an island and not under a thin edge. */
	static final int ISLAND_ROCK = 6;
	/** No End nest lower than this: there has to be room to stand under it. */
	private static final int LOWEST_UNDERSIDE = 10;

	/** The lowest rock of a column with an island over it; -1 for the void, a thin edge or one that reaches too low. */
	private static int underside(VerticalBlockSample column, HeightLimitView world, ChunkGenerator gen) {
		int bottom = Math.max(world.getBottomY(), gen.getMinimumY()), top = bottom + gen.getWorldHeight() - ISLAND_ROCK;
		for (int y = bottom; y < top; y++) {
			if (!rock(column, y)) continue;
			for (int i = 1; i < ISLAND_ROCK; i++) if (!rock(column, y + i)) return -1;
			return y < LOWEST_UNDERSIDE ? -1 : y;
		}
		return -1;
	}

	/** A spot in the chunk where the underside of an island is level enough to hang a nest from. */
	@org.jetbrains.annotations.Nullable
	private static BlockPos underIsland(Context context) {
		ChunkGenerator gen = context.chunkGenerator();
		for (int ox = 0; ox <= 11; ox += 3) for (int oz = 0; oz <= 11; oz += 3) {
			int x = context.chunkPos().getStartX() + ox, z = context.chunkPos().getStartZ() + oz;
			int y = underside(column(context, x + 2, z + 2), context.world(), gen);
			if (y >= 0 && level(context, x, z, c -> { int u = underside(c, context.world(), gen); return u >= y - 1 && u <= y + 1; })) return new BlockPos(x, y, z);
		}
		return null;
	}

	/** Every column of a nest's 5x5 footprint passes; the corners first, which fail most. */
	private static boolean level(Context context, int x0, int z0, java.util.function.Predicate<VerticalBlockSample> test) {
		for (int[] c : new int[][] {{0, 0}, {4, 4}, {0, 4}, {4, 0}}) if (!test.test(column(context, x0 + c[0], z0 + c[1]))) return false;
		for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) {
			if ((x == 0 || x == 4) && (z == 0 || z == 4) || x == 2 && z == 2) continue;
			if (!test.test(column(context, x0 + x, z0 + z))) return false;
		}
		return true;
	}

	@Override
	public StructureType<?> getType() { return ModStructures.RUIN; }
}
