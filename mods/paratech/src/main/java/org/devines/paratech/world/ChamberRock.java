package org.devines.paratech.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.MultifaceGrowthBlock;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.chunk.VerticalBlockSample;
import net.minecraft.world.gen.structure.Structure.Context;
import org.devines.paratech.Tuning;

import java.util.ArrayList;
import java.util.List;

/**
 * What keeps a sealed chamber inside the rock. Before there is any terrain, the heights where the generator's own noise (caves, water and lava
 * included) leaves solid rock all round it. Once the terrain is there, a skin of rock over whatever that couldn't foresee: carved caves and ravines, lakes, geodes.
 */
public final class ChamberRock {
	/** Most the skin reaches out from the walls. */
	public static final int SKIN = 3;
	/** Blocks between the columns looked at. */
	private static final int STEP = 3;

	/** Those of {@code heights} with rock all round a chamber with these bounds (at height 0); failing that, the best of them if it is good enough. */
	static List<Integer> solid(Context context, BlockBox room, List<Integer> heights) {
		int reach = Tuning.CHAMBER_ROCK, low = heights.getFirst() - reach, high = heights.getLast() + ChamberLayout.TOP + reach;
		int[] open = new int[heights.size()];
		int looked = 0;
		for (int x : across(room.getMinX() - reach, room.getMaxX() + reach)) for (int z : across(room.getMinZ() - reach, room.getMaxZ() + reach)) {
			boolean over = x >= room.getMinX() && x <= room.getMaxX() && z >= room.getMinZ() && z <= room.getMaxZ();
			VerticalBlockSample column = context.chunkGenerator().getColumnSample(x, z, context.world(), context.noiseConfig());
			// how many open blocks there are below each height
			int[] below = new int[high - low + 2];
			for (int y = low; y <= high; y++) below[y - low + 1] = below[y - low] + (open(column.getState(y)) ? 1 : 0);
			for (int i = 0; i < open.length; i++) {
				int floor = heights.get(i) - low, roof = floor + ChamberLayout.TOP + 1;
				open[i] += below[roof + reach] - below[floor - reach];
				if (over) open[i] -= below[roof] - below[floor]; // the chamber itself takes that
			}
			looked += 2 * reach + (over ? 0 : ChamberLayout.TOP + 1);
		}
		int least = Integer.MAX_VALUE;
		for (int n : open) least = Math.min(least, n);
		List<Integer> good = new ArrayList<>();
		if (least <= looked * Tuning.CHAMBER_OPEN) for (int i = 0; i < open.length; i++) if (open[i] == least) good.add(heights.get(i));
		return good;
	}

	private static int[] across(int from, int to) {
		int n = MathHelper.ceilDiv(to - from, STEP);
		int[] at = new int[n + 1];
		for (int i = 0; i <= n; i++) at[i] = from + (to - from) * i / n;
		return at;
	}

	/** Whether this leaves a wall in the open: air, water, lava, and what only grows there. */
	public static boolean open(BlockState state) {
		return state.isAir() || state.getBlock() instanceof FluidBlock || state.isReplaceable() || state.getBlock() instanceof MultifaceGrowthBlock;
	}

	/** Fills what is open round the room, one to three blocks out, uneven as rock is. The same every time, whichever chunk does it. */
	public static void cover(StructureWorldAccess world, BlockBox clip, BlockBox room, long seed) {
		for (BlockPos p : BlockPos.iterate(room.getMinX() - SKIN, room.getMinY() - SKIN, room.getMinZ() - SKIN, room.getMaxX() + SKIN, room.getMaxY() + SKIN, room.getMaxZ() + SKIN)) {
			if (!clip.contains(p) || room.contains(p)) continue;
			int x = MathHelper.clamp(p.getX(), room.getMinX(), room.getMaxX()), y = MathHelper.clamp(p.getY(), room.getMinY(), room.getMaxY()), z = MathHelper.clamp(p.getZ(), room.getMinZ(), room.getMaxZ());
			double thick = thick(seed, x, y, z);
			if (p.getSquaredDistance(x, y, z) <= thick * thick && open(world.getBlockState(p))) BuiltPiece.set(world, clip, p, rock(p));
		}
	}

	/** How far the skin reaches from this spot on the walls: 1 to {@link #SKIN}, changing slowly from spot to spot. */
	private static double thick(long seed, int x, int y, int z) {
		double wave = Math.sin(x * 0.6 + (seed & 1023)) + Math.sin(y * 0.8 + (seed >> 10 & 1023)) + Math.sin(z * 0.5 + (seed >> 20 & 1023));
		return MathHelper.clamp(2 + wave * 0.7, 1, SKIN);
	}

	/** Deepslate below 0, stone above 8, mixed in between, as everywhere. */
	private static BlockState rock(BlockPos p) {
		return (p.getY() < Math.floorMod(MathHelper.hashCode(p), 8L) ? Blocks.DEEPSLATE : Blocks.STONE).getDefaultState();
	}

	private ChamberRock() {}
}
