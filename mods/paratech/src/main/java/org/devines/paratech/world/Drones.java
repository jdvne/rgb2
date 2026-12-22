package org.devines.paratech.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Shapes of the dead drones. Their works are sealed in shell on every side, so they have to be cracked open; only the large
 * drone's leg joints show. Decay comes from the seed.
 */
public final class Drones {
	/** Every variant of the two drone materials. */
	public static final TagKey<Block> SHELLS = TagKey.of(RegistryKeys.BLOCK, Paratech.id("drone_shells")), COMPONENTS = TagKey.of(RegistryKeys.BLOCK, Paratech.id("drone_components"));
	/** The large drone stays within this many blocks sideways. */
	public static final int LARGE_RADIUS = 9;
	/** How far under the ground block the large drone's claws reach. */
	public static final int LARGE_LOW = -4;

	public static boolean isDrone(BlockState s) { return s.isIn(SHELLS) || s.isIn(COMPONENTS); }

	/**
	 * A jellyfish head sunk to its rim, on four bent claw legs whose knees show and whose claws are buried. y = 0 is the ground
	 * block. Air entries are the sealed hollow around the works.
	 */
	public static Map<BlockPos, BlockState> large(long seed) {
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) for (int y = -1; y <= 5; y++) {
			int flat = x * x + z * z;
			if (flat + Math.max(0, y) * y > 27) continue;
			BlockPos p = new BlockPos(x, y, z);
			if (y < 0 || flat + y * y > 16) out.put(p, headShell(seed, p, flat));
			else out.put(p, flat <= 5 && y <= 2 && (flat == 0 || noise(seed, p) > 0.35f) ? works(x, z) : Blocks.AIR.getDefaultState());
		}
		int[][] leg = {{6, 0}, {6, 1}, {7, 1}, {7, 0}, {8, -1}, {8, -2}, {8, -3}};
		for (int side = 0; side < 4; side++) {
			// one leg in some drones has broken off at the knee
			int upTo = noise(seed, new BlockPos(side, 99, 0)) < 0.2f ? 3 : leg.length;
			for (int i = 0; i < upTo; i++) out.put(turn(leg[i][0], leg[i][1], 0, side), i == 2 ? ModBlocks.DRONE_COMPONENT_CONDUIT.getDefaultState() : shell(seed, turn(leg[i][0], leg[i][1], 0, side)));
			if (upTo == leg.length) for (int claw : new int[]{-1, 1}) {
				out.put(turn(8, -3, claw, side), ModBlocks.DRONE_SHELL_RIDGE.getDefaultState());
				out.put(turn(9, -4, claw, side), ModBlocks.DRONE_SHELL_RIDGE.getDefaultState());
			}
		}
		return out;
	}

	/** Four vents above a riveted rim; the rest is tiles, burnt in patches. */
	private static BlockState headShell(long seed, BlockPos p, int flat) {
		if (p.getY() == 0) return ModBlocks.DRONE_SHELL_RIDGE.getDefaultState();
		if (p.getY() == 2 && (p.getX() == 0 || p.getZ() == 0)) return ModBlocks.VENTED_DRONE_SHELL.getDefaultState();
		return p.getY() == 5 && flat == 0 ? ModBlocks.VENTED_DRONE_SHELL.getDefaultState() : shell(seed, p);
	}

	private static BlockState works(int x, int z) {
		return (x == 0 && z == 0 ? ModBlocks.DRONE_COMPONENT_CORE : (x + z) % 2 != 0 ? ModBlocks.DRONE_COMPONENT_CONDUIT : ModBlocks.DRONE_COMPONENT).getDefaultState();
	}

	/** Burnt in patches a couple of blocks across. */
	private static BlockState shell(long seed, BlockPos p) {
		float patch = noise(seed, new BlockPos(p.getX() + 20 >> 1, p.getY() + 20 >> 1, p.getZ() + 20 >> 1));
		return (patch + 0.3f * noise(seed, p) < 0.42f ? ModBlocks.SCORCHED_DRONE_SHELL : ModBlocks.DRONE_SHELL).getDefaultState();
	}

	/** Palm-sized next to the large one: a solid little dome over one or two components, with three arms. The middle is at y = 0. */
	public static Map<BlockPos, BlockState> small(long seed) {
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		boolean two = noise(seed, BlockPos.ORIGIN) < 0.5f;
		for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y <= 3; y++) {
			int flat = x * x + z * z;
			if (y == 0 ? flat > 1 : flat / 5.5 + (y - 1) * (y - 1) / 5.0 > 1) continue;
			BlockPos p = new BlockPos(x, y, z);
			if (flat == 0 && (y == 1 || y == 2 && two)) out.put(p, (y == 1 ? ModBlocks.DRONE_COMPONENT_CORE : ModBlocks.DRONE_COMPONENT).getDefaultState());
			else if (flat <= 1 || noise(seed, p) > 0.12f) out.put(p, y == 0 ? ModBlocks.VENTED_DRONE_SHELL.getDefaultState() : flat >= 4 && y == 1 ? ModBlocks.DRONE_SHELL_RIDGE.getDefaultState() : shell(seed, p));
		}
		int missing = (int) Math.floorMod(seed, 4L);
		for (int side = 0; side < 4; side++) if (side != missing)
			for (int[] arm : new int[][]{{3, 1}, {4, 0}, {4, -1}}) out.put(turn(arm[0], arm[1], 0, side), shell(seed, turn(arm[0], arm[1], 0, side)));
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
