package org.devines.paratech.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;

import java.util.ArrayList;
import java.util.List;

/**
 * The three blocks cubed around a Processing Experiment 2, which is in the middle of the bottom layer. Above it is the block it works on, which is no part of
 * this. The trapdoor can be on any of the four sides, in any position; copper counts whether weathered, waxed or neither.
 */
public final class ProcessingStructure {
	public enum Part {
		CUT_COPPER, FRAME, TRAPDOOR;

		public boolean fits(BlockState state) { return switch (this) { case CUT_COPPER -> state.isIn(CUT); case FRAME -> state.isOf(ModBlocks.STEEL_GEARBOX_FRAME); case TRAPDOOR -> state.isIn(DOORS); }; }
	}

	/** One block of it, from where the experiment is. */
	public record Spot(BlockPos offset, Part part) {}

	public static final TagKey<Block> CUT = TagKey.of(RegistryKeys.BLOCK, Paratech.id("processing_cut_copper")), DOORS = TagKey.of(RegistryKeys.BLOCK, Paratech.id("processing_trapdoors"));

	/** By the side the trapdoor is on. */
	private static final List<List<Spot>> SPOTS = Direction.Type.HORIZONTAL.stream().sorted(java.util.Comparator.comparingInt(Direction::getHorizontalQuarterTurns)).map(ProcessingStructure::lay).toList();

	private static List<Spot> lay(Direction door) {
		List<Spot> out = new ArrayList<>();
		for (int y = 0; y < 3; y++) for (int z = -1; z <= 1; z++) for (int x = -1; x <= 1; x++) {
			int off = Math.abs(x) + Math.abs(z);
			if (off == 0 && y < 2) continue;
			Part part = y == 1 && off == 1 ? x == door.getOffsetX() && z == door.getOffsetZ() ? Part.TRAPDOOR : Part.FRAME : y == 2 && off == 0 ? Part.FRAME : Part.CUT_COPPER;
			out.add(new Spot(new BlockPos(x, y, z), part));
		}
		return List.copyOf(out);
	}

	public static List<Spot> spots(Direction door) { return SPOTS.get(door.getHorizontalQuarterTurns()); }

	/** How many blocks are missing or wrong, with the trapdoor on this side. */
	public static int mistakes(BlockView world, BlockPos experiment, Direction door) {
		int n = 0;
		for (Spot s : spots(door)) if (!s.part.fits(world.getBlockState(experiment.add(s.offset)))) n++;
		return n;
	}

	/** The side on which the trapdoor makes the fewest mistakes; {@code first} if it makes no difference. */
	public static Direction nearest(BlockView world, BlockPos experiment, Direction first) {
		Direction best = first;
		for (Direction d : Direction.Type.HORIZONTAL) if (mistakes(world, experiment, d) < mistakes(world, experiment, best)) best = d;
		return best;
	}

	/** Whether all of it can be looked at without loading a chunk. */
	public static boolean loaded(World world, BlockPos experiment) { return world.isRegionLoaded(experiment.add(-1, 0, -1), experiment.add(1, 2, 1)); }

	/** What to put there. The trapdoor hangs on a side wall, so that it is out of the way when open. */
	public static BlockState example(Part part, Direction door) {
		return switch (part) {
			case CUT_COPPER -> Blocks.CUT_COPPER.getDefaultState();
			case FRAME -> ModBlocks.STEEL_GEARBOX_FRAME.getDefaultState();
			case TRAPDOOR -> Blocks.COPPER_TRAPDOOR.getDefaultState().with(TrapdoorBlock.FACING, door.rotateYClockwise());
		};
	}

	private ProcessingStructure() {}
}
