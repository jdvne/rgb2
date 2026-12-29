package org.devines.paratech.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.Locale;
import java.util.Optional;

/** The structures {@link BuiltPiece} builds in code: the paraspatial staircase, the basalt obelisk and the quiet library. */
public class BuiltStructure extends Structure {
	public enum Kind implements StringIdentifiable {
		PARASPATIAL_STAIRCASE, BASALT_OBELISK, QUIET_LIBRARY;

		public static final Codec<Kind> CODEC = StringIdentifiable.createCodec(Kind::values);

		@Override public String asString() { return name().toLowerCase(Locale.ROOT); }
	}

	public static final MapCodec<BuiltStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		configCodecBuilder(i), Kind.CODEC.fieldOf("kind").forGetter(s -> s.kind)
	).apply(i, BuiltStructure::new));

	/** Most the ground may rise or fall under one. */
	private static final int MAX_SLOPE = 6;
	private final Kind kind;

	public BuiltStructure(Config config, Kind kind) {
		super(config);
		this.kind = kind;
	}

	@Override
	protected Optional<StructurePosition> getStructurePosition(Context context) {
		BlockRotation rotation = BlockRotation.random(context.random());
		long seed = context.random().nextLong();
		if (kind == Kind.QUIET_LIBRARY) {
			BlockPos site = QuietLibrary.site(context, rotation, (a, b) -> ground(context, a, b, Heightmap.Type.OCEAN_FLOOR_WG), (a, b) -> ground(context, a, b, Heightmap.Type.WORLD_SURFACE_WG));
			return Optional.ofNullable(site).map(at -> new StructurePosition(at, collector -> collector.addPiece(new BuiltPiece(kind, at, rotation, seed))));
		}
		int x = context.chunkPos().getCenterX(), z = context.chunkPos().getCenterZ();
		int ground = ground(context, x, z, Heightmap.Type.OCEAN_FLOOR_WG);
		boolean stairs = kind == Kind.PARASPATIAL_STAIRCASE;
		int r = ObeliskLayout.RADIUS, x0 = stairs ? -1 : -r, x1 = stairs ? 5 : r, z0 = stairs ? -3 : -r, z1 = stairs ? 10 : r, low = ground, high = ground;
		for (int[] p : new int[][]{{0, 0}, {x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}}) {
			BlockPos at = BuiltPiece.place(new BlockPos(p[0], 0, p[1]), new BlockPos(x, 0, z), rotation);
			int y = ground(context, at.getX(), at.getZ(), Heightmap.Type.OCEAN_FLOOR_WG);
			if (y != ground(context, at.getX(), at.getZ(), Heightmap.Type.WORLD_SURFACE_WG)) return Optional.empty(); // under water
			low = Math.min(low, y);
			high = Math.max(high, y);
		}
		if (high - low > MAX_SLOPE || stairs && ground - StaircaseLayout.BOTTOM - 1 < context.world().getBottomY() + 5) return Optional.empty();
		BlockPos origin = new BlockPos(x, ground, z);
		return Optional.of(new StructurePosition(origin, collector -> collector.addPiece(new BuiltPiece(kind, origin, rotation, seed))));
	}

	/** The top solid block. */
	private static int ground(Context c, int x, int z, Heightmap.Type type) { return c.chunkGenerator().getHeightInGround(x, z, type, c.world(), c.noiseConfig()); }

	@Override public StructureType<?> getType() { return ModWorld.BUILT; }
}
