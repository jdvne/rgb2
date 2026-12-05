package org.devines.cheloniculture.automation;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;


/**
 * The tank multiblock, 4 blocks tall: tank frames on all twelve edges, tank glass for floor, walls and roof, a bed layer
 * and a layer of air. The controller replaces one wall pane; tubes connect to any part. The bed picks the dimension the
 * tank recreates ({@link NurseryRealm}), as a nursery's floors do: half sand and half water for the Overworld, half soul
 * sand and half lava for the Nether, all end stone for the End. Nether and End turtles only live in a tank of their own.
 *
 * @param min   inside corner with the lowest x/z, on the bed layer
 * @param width inside size along x
 * @param depth inside size along z
 * @param realm the dimension its bed recreates
 */
public record TankShape(BlockPos min, int width, int depth, NurseryRealm realm) {
	public static final int MIN_INSIDE = 2, MAX_INSIDE = 16;

	/** One turtle per 2x2 square that fits inside (3x3 still fits only one). */
	public static int capacity(int width, int depth) { return (width / 2) * (depth / 2); }

	public int capacity() { return capacity(width, depth); }

	/** Either the shape, or a lang key saying what is wrong with it. */
	public record Result(@Nullable TankShape shape, String problem) {}

	public static Result find(BlockView world, BlockPos controller) {
		String problem = "tank.cheloniculture.no_inside";
		for (Direction d : Direction.Type.HORIZONTAL) {
			BlockPos inside = controller.offset(d);
			if (isBed(world.getBlockState(inside))) { /* controller is level with the sand/water layer */ }
			else if (world.getBlockState(inside).isAir() && isBed(world.getBlockState(inside.down()))) inside = inside.down();
			else continue;
			Result r = check(world, controller, inside);
			if (r.shape() != null) return r;
			problem = r.problem();
		}
		return new Result(null, problem);
	}

	private static Result check(BlockView world, BlockPos controller, BlockPos start) {
		int west = reach(world, start, Direction.WEST), east = reach(world, start, Direction.EAST);
		int north = reach(world, start, Direction.NORTH), south = reach(world, start, Direction.SOUTH);
		int w = west + east + 1, dp = north + south + 1;
		if (w < MIN_INSIDE || dp < MIN_INSIDE || w > MAX_INSIDE || dp > MAX_INSIDE) return bad("tank.cheloniculture.size");
		BlockPos min = start.add(-west, 0, -north);
		int sand = 0, water = 0;
		NurseryRealm realm = null;
		BlockPos.Mutable p = new BlockPos.Mutable();
		for (int x = -1; x <= w; x++) {
			for (int z = -1; z <= dp; z++) {
				boolean wall = x == -1 || x == w || z == -1 || z == dp;
				for (int y = -1; y <= 2; y++) {
					p.set(min.getX() + x, min.getY() + y, min.getZ() + z);
					BlockState s = world.getBlockState(p);
					if (y == -1 || y == 2 || wall) {
						int edges = (x == -1 || x == w ? 1 : 0) + (z == -1 || z == dp ? 1 : 0) + (y == -1 || y == 2 ? 1 : 0);
						if (edges >= 2) {
							if (!s.isOf(ModAutomation.TANK_FRAME)) return bad("tank.cheloniculture.frame");
						} else if (!p.equals(controller) && !s.isOf(ModAutomation.TANK_GLASS)) return bad("tank.cheloniculture.glass");
					} else if (y == 0) {
						NurseryRealm here = bedRealm(s);
						if (here == null || (realm != null && here != realm)) return bad("tank.cheloniculture.bed");
						realm = here;
						if (isWet(s)) water++; else sand++;
					} else if (!s.isAir()) {
						return bad("tank.cheloniculture.air");
					}
				}
			}
		}
		if (realm != NurseryRealm.END && Math.abs(sand - water) > 1) return bad("tank.cheloniculture.half");
		return new Result(new TankShape(min, w, dp, realm), "");
	}

	/** Is this position part of the floor, walls or roof? */
	public boolean inShell(BlockPos p) {
		int x = p.getX() - min.getX(), y = p.getY() - min.getY(), z = p.getZ() - min.getZ();
		if (x < -1 || x > width || y < -1 || y > 2 || z < -1 || z > depth) return false;
		return x == -1 || x == width || y == -1 || y == 2 || z == -1 || z == depth;
	}

	/** Switch every part of the shell between its loose look and its formed (connected) look. */
	public void setFormed(World world, boolean formed) {
		for (BlockPos p : BlockPos.iterate(min.add(-1, -1, -1), min.add(width, 2, depth))) {
			if (!inShell(p)) continue;
			BlockState s = world.getBlockState(p);
			if (!TankParts.isPart(s)) continue;
			BlockState next = s.with(TankParts.FORMED, formed);
			int x = p.getX() - min.getX(), y = p.getY() - min.getY(), z = p.getZ() - min.getZ();
			boolean ex = x == -1 || x == width, ey = y == -1 || y == 2, ez = z == -1 || z == depth;
			if (s.isOf(ModAutomation.TANK_FRAME)) {
				// shape: the axis the beam runs along, or a corner
				next = next.with(TankParts.SHAPE, ex && ey && ez ? 3 : !ex ? 0 : !ey ? 1 : 2);
			} else if (next.contains(Properties.HORIZONTAL_FACING)) {
				next = next.with(Properties.HORIZONTAL_FACING, x == -1 ? Direction.WEST : x == width ? Direction.EAST : z == -1 ? Direction.NORTH : Direction.SOUTH);
			}
			if (TankParts.isSolidPart(s)) {
				for (Direction d : Direction.values()) {
					BlockPos n = p.offset(d);
					next = next.with(TankParts.JOINS.get(d), formed && inShell(n) && TankParts.isSolidPart(world.getBlockState(n)));
				}
			}
			if (next != s) world.setBlockState(p, next, Block.NOTIFY_LISTENERS);
		}
	}

	private static Result bad(String key) { return new Result(null, key); }

	private static boolean isBed(BlockState s) { return bedRealm(s) != null; }

	/** Which dimension a bed block belongs to, or null if it can't be part of a bed. Fluids count only as source blocks. */
	private static @Nullable NurseryRealm bedRealm(BlockState s) {
		if (s.isOf(Blocks.SAND) || s.isOf(Blocks.RED_SAND) || isSource(s, Blocks.WATER)) return NurseryRealm.OVERWORLD;
		if (s.isOf(Blocks.SOUL_SAND) || isSource(s, Blocks.LAVA)) return NurseryRealm.NETHER;
		if (s.isOf(Blocks.END_STONE)) return NurseryRealm.END;
		return null;
	}

	private static boolean isWet(BlockState s) { return s.isOf(Blocks.WATER) || s.isOf(Blocks.LAVA); }

	private static boolean isSource(BlockState s, Block fluid) { return s.isOf(fluid) && s.getFluidState().isStill(); }

	/** Can a turtle of this type live here? Nether and End turtles need a tank of their own dimension. */
	public boolean fits(org.devines.cheloniculture.genetics.TurtleType type) {
		NurseryRealm home = NurseryRealm.home(type);
		return home == NurseryRealm.OVERWORLD || home == realm;
	}

	private static int reach(BlockView world, BlockPos from, Direction d) {
		int n = 0;
		while (n <= MAX_INSIDE && isBed(world.getBlockState(from.offset(d, n + 1)))) n++;
		return n;
	}
}
