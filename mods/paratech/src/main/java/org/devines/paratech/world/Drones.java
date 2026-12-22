package org.devines.paratech.world;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.ModBlocks;

import java.util.LinkedHashMap;
import java.util.Map;

/** Shapes of the dead drones, relative to the ground block under the middle. Decay comes from the seed, so every chunk agrees. */
public final class Drones {
	/** The large drone stays within this many blocks sideways, and between these heights. */
	public static final int LARGE_RADIUS = 9, LARGE_LOW = -8, LARGE_HIGH = 10;

	/** A jellyfish head on four bent claw legs. Feet of claw legs are at {@code y = 0}. */
	public static Map<BlockPos, BlockState> large(long seed) {
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		BlockState shell = ModBlocks.DRONE_SHELL.getDefaultState(), component = ModBlocks.DRONE_COMPONENT.getDefaultState();
		int base = 4;
		for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) for (int y = 0; y <= 5; y++) {
			double outer = (x * x + z * z) / 27.0 + y * y / 27.0, inner = (x * x + z * z) / 16.0 + y * y / 16.0;
			if (outer > 1) continue;
			BlockPos p = new BlockPos(x, base + y, z);
			if (inner > 1) { if (noise(seed, p) > 0.14f) out.put(p, shell); }
			else if (x * x + z * z <= 5 && y <= 2 && noise(seed, p) > 0.35f) out.put(p, component); // the works, hanging in the hollow
		}
		int[][] leg = {{4, 3}, {5, 3}, {6, 4}, {7, 3}, {7, 2}, {8, 1}, {8, 0}};
		for (int side = 0; side < 4; side++) {
			// one leg in some drones has broken off at the knee
			int upTo = noise(seed, new BlockPos(side, 99, 0)) < 0.2f ? 3 : leg.length;
			for (int i = 0; i < upTo; i++) out.put(turn(leg[i][0], leg[i][1], 0, side), i == 2 ? component : shell);
			if (upTo == leg.length) for (int claw : new int[]{-1, 1}) { out.put(turn(8, 0, claw, side), shell); out.put(turn(9, -1, claw, side), shell); }
		}
		return out;
	}

	/** Palm-sized next to the large one: a small dome with three arms. The middle is at y = 0. */
	public static Map<BlockPos, BlockState> small(long seed) {
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		BlockState shell = ModBlocks.DRONE_SHELL.getDefaultState(), component = ModBlocks.DRONE_COMPONENT.getDefaultState();
		for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 1; y <= 3; y++) {
			BlockPos p = new BlockPos(x, y, z);
			if ((x * x + z * z) / 5.5 + (y - 1) * (y - 1) / 5.0 > 1 || x == 0 && z == 0 && y <= 2 || noise(seed, p) < 0.12f) continue;
			if (x * x + z * z <= 1 && y == 1) continue; // hollow underneath
			out.put(p, shell);
		}
		out.put(new BlockPos(0, 1, 0), component);
		if (noise(seed, BlockPos.ORIGIN) < 0.5f) out.put(new BlockPos(0, 2, 0), component);
		int missing = (int) Math.floorMod(seed, 4L);
		for (int side = 0; side < 4; side++) if (side != missing) {
			out.put(turn(3, 1, 0, side), shell);
			out.put(turn(4, 0, 0, side), shell);
			out.put(turn(4, -1, 0, side), shell);
		}
		return out;
	}

	private static BlockPos turn(int r, int y, int across, int side) {
		return switch (side) {
			case 0 -> new BlockPos(r, y, across);
			case 1 -> new BlockPos(-across, y, r);
			case 2 -> new BlockPos(-r, y, -across);
			default -> new BlockPos(across, y, -r);
		};
	}

	/** Even noise from 0 to 1. */
	static float noise(long seed, BlockPos p) {
		long h = seed ^ p.asLong() * 0x9E3779B97F4A7C15L;
		h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
		return ((h ^ h >>> 31) >>> 40) / (float) (1 << 24);
	}

	private Drones() {}
}
