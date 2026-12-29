package org.devines.paratech.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.enums.SlabType;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Tuning;
import org.devines.paratech.memetic.GlyphBlock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The sealed chamber, as a function of position and seed: a tomb with walls two blocks thick and no way in, y = 0 its outer floor, x and
 * z from its middle. Coffins lie along both sides with their heads to the wall and a bigger one stands in the middle; class E glyphs hang on the walls.
 */
public final class ChamberLayout {
	/** Half its width and length, walls and all, and its outer ceiling. Inside are 11 by 15 blocks, five high. */
	public static final int WIDE = 7, LONG = 9, TOP = 8;
	/** Where the finder puts you: at one end, on the floor. */
	public static final BlockPos STAND = new BlockPos(0, 2, -6);
	private static final int WALL_X = WIDE - 1, WALL_Z = LONG - 1, FLOOR = 1, CEILING = TOP - 1;

	private static final BlockState AIR = Blocks.AIR.getDefaultState(), BRICKS = Blocks.DEEPSLATE_BRICKS.getDefaultState(), CRACKED = Blocks.CRACKED_DEEPSLATE_BRICKS.getDefaultState(),
		TILES = Blocks.DEEPSLATE_TILES.getDefaultState(), POLISHED = Blocks.POLISHED_DEEPSLATE.getDefaultState(), CHISELED = Blocks.CHISELED_DEEPSLATE.getDefaultState(),
		LID = Blocks.POLISHED_DEEPSLATE_SLAB.getDefaultState().with(Properties.SLAB_TYPE, SlabType.BOTTOM);

	/** Every block of it, not turned yet. The same seed always gives the same. */
	public static Map<BlockPos, BlockState> blocks(long seed) {
		Map<BlockPos, BlockState> all = new HashMap<>();
		for (BlockPos p : BlockPos.iterate(-WIDE, 0, -LONG, WIDE, TOP, LONG)) all.put(p.toImmutable(), at(p.getX(), p.getY(), p.getZ()));
		all.putAll(glyphs(all, seed));
		return all;
	}

	private static BlockState at(int x, int y, int z) {
		int ax = Math.abs(x), az = Math.abs(z);
		boolean worn = Math.floorMod(x * 31 + y * 17 + z * 13 + x * z, 7) == 0;
		if (ax == WIDE || az == LONG || y == 0 || y == TOP) return worn ? CRACKED : BRICKS;
		if (y == FLOOR) return ax <= 2 ? TILES : POLISHED;
		if (y == CEILING) return ax == WALL_X || az == WALL_Z || (z % 5 == 0) ? POLISHED : TILES;
		if (ax == WALL_X || az == WALL_Z) return y == CEILING - 1 ? TILES : ax == WALL_X && az == WALL_Z || y == 3 && ax == WALL_X && z % 5 == 0 ? CHISELED : worn ? CRACKED : BRICKS;
		// six coffins, two blocks long with a sloping foot
		if (ax >= 3 && z % 5 == 0) {
			if (y == 2) return ax == 3 ? Blocks.DEEPSLATE_TILE_STAIRS.getDefaultState().with(Properties.HORIZONTAL_FACING, x > 0 ? Direction.EAST : Direction.WEST) : POLISHED;
			return y == 3 && ax > 3 ? LID : AIR;
		}
		// the big one
		if (ax <= 1 && az <= 2) {
			if (y == 2) return ax == 1 && az == 2 ? CHISELED : TILES;
			return y == 3 ? LID : AIR;
		}
		return y == CEILING - 1 && ax == 2 && az == 4 ? Blocks.SOUL_LANTERN.getDefaultState().with(Properties.HANGING, true) : AIR;
	}

	/** Free spots along the walls, some of each kind. */
	private static Map<BlockPos, BlockState> glyphs(Map<BlockPos, BlockState> room, long seed) {
		Map<BlockPos, Direction> spots = new HashMap<>();
		List<BlockPos> order = new ArrayList<>();
		for (int y = 3; y < CEILING - 1; y++) {
			for (int z = 1 - WALL_Z + 1; z < WALL_Z - 1; z++) for (int side : new int[]{-1, 1}) spot(room, spots, order, new BlockPos(side * (WALL_X - 1), y, z), side < 0 ? Direction.EAST : Direction.WEST);
			for (int x = 1 - WALL_X + 1; x < WALL_X - 1; x++) for (int side : new int[]{-1, 1}) spot(room, spots, order, new BlockPos(x, y, side * (WALL_Z - 1)), side < 0 ? Direction.SOUTH : Direction.NORTH);
		}
		Random random = Random.create(seed);
		List<Block> kinds = ModBlocks.glyphs('E');
		Map<BlockPos, BlockState> made = new HashMap<>();
		for (int i = 0; i < Tuning.CHAMBER_GLYPHS; i++) {
			BlockPos p = order.remove(random.nextInt(order.size()));
			made.put(p, kinds.get(i % kinds.size()).getDefaultState().with(GlyphBlock.FACING, spots.get(p)));
		}
		return made;
	}

	private static void spot(Map<BlockPos, BlockState> room, Map<BlockPos, Direction> spots, List<BlockPos> order, BlockPos p, Direction out) {
		if (!room.get(p).isAir()) return;
		spots.put(p, out);
		order.add(p);
	}

	private ChamberLayout() {}
}
