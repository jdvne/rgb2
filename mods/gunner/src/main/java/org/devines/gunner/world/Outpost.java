package org.devines.gunner.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;
import org.devines.gunner.Tuning;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Where Doglins live: one of three ({@link OutpostLayout}) on the flattest ground its chunk has to offer, never near the middle of the world. How often is in its
 * structure set, which is the Pillager Outpost's with another salt.
 */
public class Outpost extends Structure {
	public static final MapCodec<Outpost> CODEC = createCodec(Outpost::new);
	/** Heights are looked up this far apart. */
	private static final int STEP = 6;

	public Outpost(Config config) { super(config); }

	@Override
	protected Optional<StructurePosition> getStructurePosition(Context context) {
		BlockRotation rotation = BlockRotation.random(context.random());
		long seed = context.random().nextLong() >>> 1;
		int cx = context.chunkPos().getCenterX(), cz = context.chunkPos().getCenterZ(), reach = STEP + OutpostLayout.WIDE;
		if (Math.hypot(Math.abs(cx) + reach, Math.abs(cz) + reach) < Tuning.OUTPOST_DISTANCE) return Optional.empty(); // before the slow part
		Integer[][] heights = new Integer[7][7];
		boolean[][] water = new boolean[7][7];
		BlockPos best = null;
		int flattest = Tuning.OUTPOST_SLOPE + 1;
		for (int ox : new int[]{0, -1, 1}) for (int oz : new int[]{0, -1, 1}) {
			List<Integer> ys = new ArrayList<>();
			int wet = 0;
			for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) {
				int gx = ox + i + 3, gz = oz + j + 3;
				if (heights[gx][gz] == null) {
					int x = cx + (ox + i) * STEP, z = cz + (oz + j) * STEP;
					heights[gx][gz] = height(context, x, z, Heightmap.Type.WORLD_SURFACE_WG);
					water[gx][gz] = heights[gx][gz] != height(context, x, z, Heightmap.Type.OCEAN_FLOOR_WG);
				}
				if (water[gx][gz]) wet++;
				ys.add(heights[gx][gz]);
			}
			if (wet > Tuning.OUTPOST_WET || water[ox + 3][oz + 3]) continue;
			ys.sort(null);
			if (ys.getLast() - ys.getFirst() >= flattest) continue;
			flattest = ys.getLast() - ys.getFirst();
			best = new BlockPos(cx + ox * STEP, ys.get(ys.size() / 2), cz + oz * STEP);
		}
		if (best == null || distance(OutpostPiece.box(best)) < Tuning.OUTPOST_DISTANCE) return Optional.empty();
		BlockPos origin = best;
		return Optional.of(new StructurePosition(origin, collector -> collector.addPiece(new OutpostPiece(OutpostLayout.variant(seed), origin, rotation, seed))));
	}

	/** From x 0, z 0 to the nearest block of it. */
	public static double distance(BlockBox box) {
		double x = Math.max(0, Math.max(box.getMinX(), -box.getMaxX())), z = Math.max(0, Math.max(box.getMinZ(), -box.getMaxZ()));
		return Math.hypot(x, z);
	}

	private static int height(Context c, int x, int z, Heightmap.Type type) { return c.chunkGenerator().getHeightInGround(x, z, type, c.world(), c.noiseConfig()); }

	@Override public StructureType<?> getType() { return ModStructures.OUTPOST; }
}
