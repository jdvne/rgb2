package org.devines.paratech.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.IntStream;

/**
 * The paraspatial staircase, as a function of position: x across, z along, {@code d} blocks below the ground floor. Two flights
 * a turn, down lane A (x 0-1), through a doorway in the middle wall, and back down lane B (x 3-4). It repeats exactly every
 * {@link #PERIOD} blocks, so there must be no random decay here: a player lifted one turn must not be able to tell.
 */
public final class StaircaseLayout {
	/** Blocks down one full turn, and how far the loop lifts a player. */
	public static final int PERIOD = 12;
	/** Turns; the loop hangs in the last turn's far doorway. */
	public static final int TURNS = 4;
	/** Depth of the empty landing at the real bottom. */
	public static final int BOTTOM = PERIOD * TURNS;
	public static final int X0 = -1, X1 = 5, Z0 = -3, Z1 = 10, ROOF = -5;
	private static final int HUT_ROOF = -4;
	/** Where the loop blocks hang: the far doorway of the last turn (y up from the ground floor). */
	public static final List<BlockPos> LOOP = IntStream.range(0, 6).mapToObj(i -> new BlockPos(2, -(BOTTOM - PERIOD / 2 - 1 - i / 2), 8 + i % 2)).toList();

	private static final BlockState WALL = Blocks.LIGHT_GRAY_CONCRETE.getDefaultState(), FLOOR = Blocks.SMOOTH_STONE.getDefaultState(),
		SUPPORT = Blocks.POLISHED_ANDESITE.getDefaultState(), AIR = Blocks.AIR.getDefaultState();

	/** The block at a spot (unrotated: +z is south), or null to leave the terrain alone. */
	@Nullable
	public static BlockState at(int x, int z, int d) {
		if (z < -1) return outside(x, z, d);
		if (d < 0) return hut(x, z, d);
		if (x == X0 || x == X1 || z == -1 || z == Z1 || d == BOTTOM + 1) return WALL;
		if (d == 0 && (x > 1 || z > 5)) return WALL; // ground level, except over the first flight
		boolean near = z <= 1, far = z >= 8;
		int landing = far ? PERIOD / 2 : 0; // depth of this end's landings, modulo a turn
		if (x == 2) {
			if (!near && !far || d == 0) return WALL;
			int up = Math.floorMod(landing - d, PERIOD); // how far under this spot the next landing is
			if (up == 0) return d <= lastLanding(far) ? FLOOR : WALL;
			if (up > 3 || d > lastLanding(far)) return WALL;
			return far && d > BOTTOM - PERIOD ? ModBlocks.SPATIAL_LOOP.getDefaultState() : AIR;
		}
		if (near || far) return d > lastLanding(far) ? WALL : Math.floorMod(d - landing, PERIOD) == 0 ? FLOOR : AIR;
		boolean laneA = x < 2;
		int below = d - (laneA ? z - 2 : PERIOD / 2 + 7 - z); // how far under the first flight's step in this column
		if (below < 0) return AIR;
		if (below > BOTTOM - PERIOD + 1) return WALL; // solid under the last flight
		return switch (below % PERIOD) {
			case 0 -> Blocks.POLISHED_ANDESITE_STAIRS.getDefaultState().with(StairsBlock.FACING, laneA ? Direction.NORTH : Direction.SOUTH);
			case 1 -> SUPPORT;
			default -> AIR;
		};
	}

	private static int lastLanding(boolean far) { return far ? BOTTOM - PERIOD / 2 : BOTTOM; }

	/** The utility shed over the first flight: gray concrete between deepslate pillars, louvers, an iron door, ducts on an andesite roof. */
	@Nullable
	private static BlockState hut(int x, int z, int d) {
		if (x > 2 || z > 6) return null;
		boolean sideWall = x == X0 || x == 2, endWall = z == -1 || z == 6;
		if (d == ROOF) { // on the roof
			if (x == 1 && z == 4) return Blocks.CHISELED_STONE_BRICKS.getDefaultState();
			if (x == 0 && (z == 3 || z == 4)) return Blocks.SMOOTH_STONE.getDefaultState();
			return x == 1 && z == 1 ? Blocks.IRON_BARS.getDefaultState() : null;
		}
		if (d == HUT_ROOF) return sideWall || endWall ? Blocks.POLISHED_DEEPSLATE.getDefaultState() : Blocks.POLISHED_ANDESITE.getDefaultState();
		if (sideWall && endWall) return Blocks.DEEPSLATE_TILES.getDefaultState();
		if (z == -1 && x == 0 && d != -3)
			return Blocks.IRON_DOOR.getDefaultState().with(DoorBlock.FACING, Direction.SOUTH).with(DoorBlock.HALF, d == -1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
		if (sideWall || endWall) {
			if (d == -1) return Blocks.POLISHED_DEEPSLATE.getDefaultState();
			if (d == -2 && (sideWall ? z == 1 || z == 4 : z == 6 && x == 0)) return Blocks.CHISELED_STONE_BRICKS.getDefaultState();
			return Blocks.GRAY_CONCRETE.getDefaultState();
		}
		return x == 1 && z == 0 && d == -2 ? button(Direction.SOUTH) : AIR;
	}

	/** A pad, an awning and a lantern under it, in front of the door. */
	@Nullable
	private static BlockState outside(int x, int z, int d) {
		if (x > 2 || d > 0 || d == ROOF) return null;
		if (d == 0) return Blocks.POLISHED_DEEPSLATE.getDefaultState();
		if (d == HUT_ROOF) return z == -2 ? Blocks.POLISHED_ANDESITE_SLAB.getDefaultState() : AIR;
		if (z == -2 && x == 2 && d == -3) return Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true);
		return x == 1 && z == -2 && d == -2 ? button(Direction.NORTH) : AIR;
	}

	private static BlockState button(Direction facing) { return Blocks.STONE_BUTTON.getDefaultState().with(ButtonBlock.FACING, facing); }

	private StaircaseLayout() {}
}
