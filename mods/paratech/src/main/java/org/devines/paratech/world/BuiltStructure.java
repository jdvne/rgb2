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

/** The structures {@link BuiltPiece} builds in code: the large dead drone and the paraspatial staircase. */
public class BuiltStructure extends Structure {
	public enum Kind implements StringIdentifiable {
		DEAD_LARGE_DRONE, PARASPATIAL_STAIRCASE;

		public static final Codec<Kind> CODEC = StringIdentifiable.createCodec(Kind::values);

		@Override public String asString() { return name().toLowerCase(Locale.ROOT); }
	}

	public static final MapCodec<BuiltStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		configCodecBuilder(i), Kind.CODEC.fieldOf("kind").forGetter(s -> s.kind)
	).apply(i, BuiltStructure::new));

	/** Most the ground may rise or fall under a staircase. */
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
		int x = context.chunkPos().getCenterX(), z = context.chunkPos().getCenterZ();
		int ground = ground(context, x, z, Heightmap.Type.OCEAN_FLOOR_WG);
		if (kind == Kind.PARASPATIAL_STAIRCASE) {
			int low = ground, high = ground;
			for (BlockPos p : new BlockPos[]{new BlockPos(0, 0, 0), new BlockPos(-1, 0, -3), new BlockPos(5, 0, -3), new BlockPos(-1, 0, 10), new BlockPos(5, 0, 10)}) {
				BlockPos at = BuiltPiece.place(p, new BlockPos(x, 0, z), rotation);
				int y = ground(context, at.getX(), at.getZ(), Heightmap.Type.OCEAN_FLOOR_WG);
				if (y != ground(context, at.getX(), at.getZ(), Heightmap.Type.WORLD_SURFACE_WG)) return Optional.empty(); // under water
				low = Math.min(low, y);
				high = Math.max(high, y);
			}
			if (high - low > MAX_SLOPE || ground - StaircaseLayout.BOTTOM - 1 < context.world().getBottomY() + 5) return Optional.empty();
		}
		BlockPos origin = new BlockPos(x, ground, z);
		return Optional.of(new StructurePosition(origin, collector -> collector.addPiece(new BuiltPiece(kind, origin, rotation, seed))));
	}

	/** The top solid block. */
	private static int ground(Context c, int x, int z, Heightmap.Type type) { return c.chunkGenerator().getHeightInGround(x, z, type, c.world(), c.noiseConfig()); }

	@Override public StructureType<?> getType() { return ModWorld.BUILT; }
}
