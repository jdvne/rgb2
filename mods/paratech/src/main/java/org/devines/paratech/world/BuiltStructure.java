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
import org.devines.paratech.Tuning;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** The structures {@link BuiltPiece} builds in code: the paraspatial staircase, the basalt obelisk, the quiet library, the micro-factory and the sealed chamber. */
public class BuiltStructure extends Structure {
	public enum Kind implements StringIdentifiable {
		PARASPATIAL_STAIRCASE, BASALT_OBELISK, QUIET_LIBRARY, MICRO_FACTORY, SEALED_CHAMBER;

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
		if (kind == Kind.MICRO_FACTORY) return factory(context, new BlockPos(x, 0, z), rotation, seed);
		int ground = ground(context, x, z, Heightmap.Type.OCEAN_FLOOR_WG);
		if (kind == Kind.SEALED_CHAMBER) return Optional.ofNullable(SealedChamber.site(context, rotation, x, z, ground)).map(at -> new StructurePosition(at, collector -> collector.addPiece(new BuiltPiece(kind, at, rotation, seed))));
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

	/** Deep enough that nothing over it, out to its walls, comes near the surface; where it can, with its door onto a cave floor. */
	private Optional<StructurePosition> factory(Context context, BlockPos at, BlockRotation rotation, long seed) {
		int surface = Integer.MAX_VALUE;
		for (int fx = -MicroFactoryLayout.WIDE; fx <= MicroFactoryLayout.WIDE; fx += MicroFactoryLayout.WIDE) for (int fz = 0; fz <= MicroFactoryLayout.Z1; fz += 4) {
			BlockPos p = BuiltPiece.place(new BlockPos(fx, 0, fz), at, rotation);
			surface = Math.min(surface, ground(context, p.getX(), p.getZ(), Heightmap.Type.OCEAN_FLOOR_WG));
		}
		int low = context.world().getBottomY() + Tuning.FACTORY_BOTTOM, high = Math.min(Tuning.FACTORY_TOP, surface - Tuning.FACTORY_COVER - MicroFactoryLayout.ROOF);
		if (high < low) return Optional.empty();
		BlockPos door = BuiltPiece.place(new BlockPos(0, 0, -2), at, rotation);
		var column = context.chunkGenerator().getColumnSample(door.getX(), door.getZ(), context.world(), context.noiseConfig());
		List<Integer> floors = new ArrayList<>();
		for (int y = low; y <= high; y++) if (column.getState(y).isOpaqueFullCube() && column.getState(y + 1).isAir() && column.getState(y + 2).isAir()) floors.add(y);
		int y = floors.isEmpty() ? context.random().nextBetween(low, high) : floors.get(context.random().nextInt(floors.size()));
		BlockPos origin = at.withY(y);
		return Optional.of(new StructurePosition(origin, collector -> collector.addPiece(new BuiltPiece(kind, origin, rotation, seed))));
	}

	/** The top solid block. */
	private static int ground(Context c, int x, int z, Heightmap.Type type) { return c.chunkGenerator().getHeightInGround(x, z, type, c.world(), c.noiseConfig()); }

	@Override public StructureType<?> getType() { return ModWorld.BUILT; }
}
