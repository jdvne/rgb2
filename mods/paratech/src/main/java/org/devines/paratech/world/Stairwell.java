package org.devines.paratech.world;

import net.minecraft.block.BlockState;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.devines.paratech.ModBlocks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * An intact paraspatial staircase in a world, and the rule for where people in it see each other. The stairs repeat, so
 * somebody the loop has just lifted is drawn a turn lower for whoever is still behind them, and the other way round: at
 * whichever copy of their spot is nearest along the stairs. Nearest in height won't do: from one landing to the next along
 * the same flight is half a turn's height, in plain sight, but well short of half a turn's walk. Two people half a walk
 * apart always have a wall between them, which hides the switch from one copy to the other.
 *
 * <p>Positions called local are in the layout's own space, unrotated, with y up from its ground floor block.
 */
public record Stairwell(BlockPos origin, BlockRotation rotation) {
	/** How long a full turn is, in the units of {@link #progress}: about a block's walk each. */
	public static final double LAP = 18;
	/** From here down people are drawn at the nearest copy; above, where they are. A lap and a half before the loop, so somebody can turn back and pass a friend who hasn't been through. */
	public static final double FROM = 2 * LAP;
	/** Where somebody walking down the middle touches the loop. */
	public static final double LOOP = 3 * LAP + 8.2;
	/** The end of the stairs, once there is no loop. */
	public static final double END = 3 * LAP + 16.5;

	// ---- in a world -----------------------------------------------------------------------------------------------

	/** The intact staircases in the chunks around a spot. Reads what blocks each chunk section has, so not for every frame. */
	public static List<Stairwell> around(World world, Vec3d at) {
		List<Stairwell> found = new ArrayList<>();
		ChunkPos home = new ChunkPos(BlockPos.ofFloored(at));
		for (int cx = home.x - 1; cx <= home.x + 1; cx++) for (int cz = home.z - 1; cz <= home.z + 1; cz++) {
			WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
			if (chunk == null) continue;
			for (int i = 0; i < chunk.getSectionArray().length; i++) {
				ChunkSection section = chunk.getSection(i);
				int y0 = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(i));
				if (y0 + 16 < at.y - StaircaseLayout.BOTTOM - 16 || y0 > at.y + StaircaseLayout.PERIOD || section.isEmpty() || !section.hasAny(s -> s.isOf(ModBlocks.SPATIAL_LOOP))) continue;
				for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
					if (!section.getBlockState(x, y, z).isOf(ModBlocks.SPATIAL_LOOP)) continue;
					Stairwell well = of(world, chunk.getPos().getBlockPos(x, y0 + y, z));
					if (well != null && !found.contains(well)) found.add(well);
				}
			}
		}
		return found;
	}

	/** The staircase one of the loop's blocks belongs to. The loop looks the same from both ends, so the walls around it decide which way it goes. */
	@Nullable
	private static Stairwell of(World world, BlockPos loop) {
		Stairwell best = null;
		int most = -1;
		for (BlockRotation rotation : BlockRotation.values()) for (BlockPos p : StaircaseLayout.LOOP) {
			Stairwell well = new Stairwell(loop.subtract(p.rotate(rotation)), rotation);
			if (!StaircaseLayout.LOOP.stream().allMatch(l -> world.getBlockState(well.block(l)).isOf(ModBlocks.SPATIAL_LOOP))) continue;
			int alike = 0;
			for (int d = StaircaseLayout.BOTTOM - StaircaseLayout.PERIOD; d < StaircaseLayout.BOTTOM; d++)
				for (int x = StaircaseLayout.X0; x <= StaircaseLayout.X1; x++) for (int z = -1; z <= StaircaseLayout.Z1; z++)
					if (world.getBlockState(well.block(new BlockPos(x, -d, z))).isOf(StaircaseLayout.at(x, z, d).getBlock())) alike++;
			if (alike > most) { most = alike; best = well; }
		}
		return best;
	}

	/** Breaking anything beside the loop clears all of it. */
	public boolean intact(World world) { return StaircaseLayout.LOOP.stream().allMatch(p -> world.getBlockState(block(p)).isOf(ModBlocks.SPATIAL_LOOP)); }

	private BlockPos block(BlockPos local) { return BuiltPiece.place(local, origin, rotation); }

	public Vec3d toWorld(Vec3d local) {
		Vec3d v = turn(local.add(-0.5, 0, -0.5), rotation);
		return v.add(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
	}

	public Vec3d toLocal(Vec3d at) {
		BlockRotation back = switch (rotation) { case CLOCKWISE_90 -> BlockRotation.COUNTERCLOCKWISE_90; case COUNTERCLOCKWISE_90 -> BlockRotation.CLOCKWISE_90; default -> rotation; };
		return turn(at.subtract(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5), back).add(0.5, 0, 0.5);
	}

	/** As {@link BlockPos#rotate}. */
	private static Vec3d turn(Vec3d v, BlockRotation rotation) {
		return switch (rotation) {
			case CLOCKWISE_90 -> new Vec3d(-v.z, v.y, v.x);
			case CLOCKWISE_180 -> new Vec3d(-v.x, v.y, -v.z);
			case COUNTERCLOCKWISE_90 -> new Vec3d(v.z, v.y, -v.x);
			default -> v;
		};
	}

	// ---- along the stairs, in local positions ---------------------------------------------------------------------

	/** How far down the stairs somebody's feet are, {@link #LAP} to a turn, or NaN outside the shaft. Jumping makes no difference. */
	public static double progress(Vec3d feet) {
		double x = feet.x, z = feet.z, depth = 1 - feet.y;
		if (x < 0 || x >= 5 || z < 0 || z >= 10 || depth <= -2 || depth > StaircaseLayout.BOTTOM + 0.5) return Double.NaN;
		boolean laneA = x < 2.5;
		double across = Math.min(Math.abs(x - 2.5), 1.5); // from the middle of a doorway
		double along = z < 2 ? across : z >= 8 ? LAP / 2 - across : z - 0.5; // near landing, far landing, flight
		double lap = laneA ? along : LAP - along;
		double level = laneA ? MathHelper.clamp(z - 2, 0, 6) : StaircaseLayout.PERIOD - MathHelper.clamp(z - 2, 0, 6); // how deep the stairs are here, in the first turn
		return LAP * Math.round((depth - level) / StaircaseLayout.PERIOD) + lap;
	}

	/** Where somebody's feet are that far down: the middle of the way, the opposite of {@link #progress}. */
	public static Vec3d spot(double progress) {
		double lap = MathHelper.floorMod(progress, LAP), turns = Math.floor(progress / LAP);
		boolean laneA = lap < LAP / 2;
		double along = laneA ? lap : LAP - lap;
		double across = along < 1.5 ? along : along > 7.5 ? LAP / 2 - along : 1.5;
		double z = along < 1.5 ? 1 + along / 1.5 : along > 7.5 ? 8 + (along - 7.5) / 1.5 : along + 0.5;
		double down = along < 1.5 ? 0 : along >= 7.5 ? 6 : Math.floor((laneA ? along - 1.5 : 7.5 - along) * 2) / 2; // half steps
		double depth = laneA ? down : along < 1.5 ? 12 : 6 + (along >= 7.5 ? 0 : down);
		return new Vec3d(laneA ? 2.5 - across : 2.5 + across, 1 - depth - turns * StaircaseLayout.PERIOD, z);
	}

	/** How many blocks higher to draw {@code other} for somebody at {@code viewer}: 0, or a turn up or down. The same rule both ways, so each sees the other in the same place. */
	public static int shift(Vec3d viewer, Vec3d other) {
		double me = progress(viewer), them = progress(other);
		if (!(me >= FROM && them >= FROM) || Math.abs(them - me) <= LAP / 2) return 0;
		int up = them > me ? StaircaseLayout.PERIOD : -StaircaseLayout.PERIOD;
		BlockState there = StaircaseLayout.at(MathHelper.floor(other.x), MathHelper.floor(other.z), -MathHelper.floor(other.y + up + 0.9)); // at the waist
		return there == null || there.isOpaqueFullCube() ? 0 : up;
	}

	/** Whether a move from one spot to the next was the loop's doing. */
	public static boolean lifted(Vec3d from, Vec3d to) {
		return Math.abs(to.y - from.y - StaircaseLayout.PERIOD) < 3 && to.subtract(from).horizontalLengthSquared() < 9 && !Double.isNaN(progress(from)) && !Double.isNaN(progress(to));
	}
}
