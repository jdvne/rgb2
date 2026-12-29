package org.devines.paratech.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.StairsBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.ModBlocks;
import org.jetbrains.annotations.Nullable;

/**
 * The basalt obelisk, as a function of position; y = 0 is the ground block. One walkway, cut two blocks deep into the faces
 * behind a parapet, climbs {@link #RISE} blocks a side round and round to the roof, with an alcove at every corner.
 */
public final class ObeliskLayout {
	/** Half the width, the roof, the tip of the spire, and how deep the footing may go. */
	public static final int RADIUS = 11, ROOF = 42, TOP = 53, FOOTING = 8;
	/** Blocks the walkway climbs along each side. */
	public static final int RISE = 6;
	/** Sides the walkway takes to the roof. */
	private static final int SIDES = ROOF / RISE;
	/** The solid middle. */
	private static final int CORE = 8;
	public static final BlockPos HEART = new BlockPos(0, 20, 0);
	private static final Direction[] UPHILL = {Direction.EAST, Direction.NORTH, Direction.WEST, Direction.SOUTH};
	private static final BlockState AIR = Blocks.AIR.getDefaultState();

	/** Blocks from the obelisk at which it can't be missed, and at which it is forgotten again; no amount of staring helps past that. */
	public static final double NOTICE = 10, FORGET = 48;
	/** Ticks of staring right at it that also do. */
	public static final int STARE_TICKS = 60;

	/** What stands above the ground, around a heart. */
	public static Box box(BlockPos heart) {
		BlockPos ground = heart.subtract(HEART);
		return new Box(ground.getX() - RADIUS, ground.getY() + 1, ground.getZ() - RADIUS, ground.getX() + RADIUS + 1, ground.getY() + TOP + 1, ground.getZ() + RADIUS + 1);
	}

	/** Too far off to be aware of it. */
	public static boolean outOfRange(BlockPos heart, Vec3d player) { return box(heart).squaredMagnitude(player) > FORGET * FORGET; }

	/** Whether someone there, who has stared at it for so many ticks, becomes aware of it. */
	public static boolean noticed(BlockPos heart, Vec3d player, int stared) {
		return box(heart).squaredMagnitude(player) <= NOTICE * NOTICE || stared >= STARE_TICKS && !outOfRange(heart, player);
	}

	/** Position along a side in the direction of the climb, and outward from the middle. */
	private static int along(int side, int x, int z) { return switch (side) { case 0 -> x; case 1 -> -z; case 2 -> -x; default -> z; }; }
	private static int out(int side, int x, int z) { return switch (side) { case 0 -> z; case 1 -> x; case 2 -> -z; default -> -x; }; }

	/** The block at a spot above the ground, or null to leave it alone. */
	@Nullable
	public static BlockState at(int x, int y, int z) {
		int m = Math.max(Math.abs(x), Math.abs(z));
		if (m > RADIUS || y < 1 || y > TOP) return null;
		BlockState basalt = ModBlocks.OBELISK_BASALT.getDefaultState(), glyph = ModBlocks.OBELISK_GLYPH.getDefaultState();
		if (x == 0 && z == 0 && y == HEART.getY()) return ModBlocks.OBELISK_HEART.getDefaultState();
		if (m <= CORE) {
			if (y > ROOF) return m <= (y <= 46 ? 2 : y <= 50 ? 1 : 0) ? y == 45 && Math.min(Math.abs(x), Math.abs(z)) == 0 ? glyph : basalt : AIR;
			return core(x, y, z, m, basalt, glyph);
		}
		for (int side = 0; side < 4; side++) {
			int a = along(side, x, z), r = out(side, x, z);
			if (r <= CORE || a < -CORE) continue;
			for (int s = side - 4; s < SIDES; s += 4) {
				if (s < -1 || s < 0 && a <= CORE) continue; // the way in is the corner before the first side
				int climbed = Math.clamp(a + 4, 0, RISE), floor = s * RISE + climbed;
				if (y == floor && a >= -3 && a <= 2) return ModBlocks.OBELISK_BASALT_STAIRS.getDefaultState().with(StairsBlock.FACING, UPHILL[side]);
				if (y == floor) return basalt;
				if (y == floor + 1 && m == RADIUS && floor > 0) return basalt;
				if (y > floor && y <= floor + 3) return AIR;
			}
		}
		if (y > ROOF) return m == RADIUS && y == ROOF + 1 ? basalt : AIR;
		// grooves down the outer face
		int across = Math.min(Math.abs(x), Math.abs(z));
		return m == RADIUS && across <= CORE && across % 5 == 3 && y > 1 && y < ROOF - 1 ? AIR : basalt;
	}

	/** Solid, but for the alcoves and the carvings along the walkway. */
	private static BlockState core(int x, int y, int z, int m, BlockState basalt, BlockState glyph) {
		int ax = Math.abs(x), az = Math.abs(z);
		for (int side = 0; side < 4; side++) {
			int a = along(side, x, z), r = out(side, x, z);
			for (int s = side - 4; s < SIDES; s += 4) {
				if (s < -1) continue;
				int corner = (s + 1) * RISE;
				if (a >= CORE - 1 && r >= CORE - 1 && (y == corner + 1 || y == corner + 2) && corner < ROOF) return AIR;
				if (corner < ROOF && y == corner + 2 && a > 0 && r > 0 && (a == CORE - 2 && r >= CORE - 1 || r == CORE - 2 && a >= CORE - 1)) return glyph;
				if (s >= 0 && r == CORE && Math.abs(a) < CORE - 1 && Math.floorMod(a, 4) == 0 && y == s * RISE + Math.clamp(a + 4, 0, RISE) + 2) return glyph;
			}
		}
		return basalt;
	}

	private ObeliskLayout() {}
}
