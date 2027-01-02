package org.devines.paratech.heart;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PaneBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.devines.paratech.ModBlocks;

import java.util.ArrayList;
import java.util.List;

/** The five blocks cubed round an Iron Heart Core, which is in the very middle: the one list of its parts, for the blueprint, the check, what can't be broken, and the rigs. */
public final class IronHeartStructure {
	public enum Part {
		FRAME, GEARBOX, BARS, AIR;

		/** Whether this block will do to build it. A rusted frame won't. */
		public boolean fits(BlockState state) { return this == AIR ? state.isAir() : stands(state) && !(this == FRAME && state.get(IronSheetFrameBlock.RUSTED)); }

		/** Whether this block will do once it is running: rusted frames are counted, and nobody minds what is in the two hollows. */
		public boolean stands(BlockState state) { return switch (this) { case FRAME -> state.isOf(ModBlocks.IRON_SHEET_FRAME); case GEARBOX -> state.isOf(ModBlocks.IRON_GEARBOX_FRAME); case BARS -> state.isOf(Blocks.IRON_BARS); case AIR -> true; }; }
	}

	/** One block of it, from where the core is. */
	public record Spot(BlockPos offset, Part part) {}

	/** What a running one has lost, and how many of its frames are rusted. */
	public record Look(int missing, int rusted) {}

	/** Blocks from the core to each side. */
	public static final int REACH = 2;
	/** Seen from above, bottom layer first, the hollows (.) on the left and right: f frame, g gearbox frame, b bars, C the core. */
	private static final String[] ENDS = {"fffff", "fgggf", "fgbgf", "fgggf", "fffff"}, INNER = {"fffff", "bgggb", "bgbgb", "bgggb", "fffff"}, MIDDLE = {"fffff", "bgggb", ".gCg.", "bgggb", "fffff"};
	private static final String[][] LAYERS = {ENDS, INNER, MIDDLE, INNER, ENDS};
	private static final List<Spot> ALONG_X = lay(false), ALONG_Z = lay(true);
	public static final int FRAMES = (int) ALONG_X.stream().filter(s -> s.part == Part.FRAME).count();

	private static List<Spot> lay(boolean turned) {
		List<Spot> out = new ArrayList<>();
		for (int y = 0; y < 5; y++) for (int z = 0; z < 5; z++) for (int x = 0; x < 5; x++) {
			Part part = switch (LAYERS[y][turned ? x : z].charAt(turned ? z : x)) { case 'f' -> Part.FRAME; case 'g' -> Part.GEARBOX; case 'b' -> Part.BARS; case '.' -> Part.AIR; default -> null; };
			if (part != null) out.add(new Spot(new BlockPos(x - REACH, y - REACH, z - REACH), part));
		}
		return List.copyOf(out);
	}

	/** {@code axis}: the one the two hollows are on. */
	public static List<Spot> spots(Direction.Axis axis) { return axis == Direction.Axis.Z ? ALONG_Z : ALONG_X; }

	/** What belongs in this place, seen from the core; null for the core itself and beyond. */
	public static Part part(Direction.Axis axis, int x, int y, int z) {
		if (Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) > REACH || x == 0 && y == 0 && z == 0) return null;
		int i = (y + REACH) * 25 + (z + REACH) * 5 + x + REACH;
		return spots(axis).get(i > 62 ? i - 1 : i).part; // the core is the 63rd of 125 and not in the list
	}

	/** How many blocks are missing or wrong for building it, with the hollows on this axis. */
	public static int mistakes(BlockView world, BlockPos core, Direction.Axis axis) {
		int n = 0;
		for (Spot s : spots(axis)) if (!s.part.fits(world.getBlockState(core.add(s.offset)))) n++;
		return n;
	}

	/** The way round with the fewest mistakes; {@code first} if it makes no difference. */
	public static Direction.Axis nearest(BlockView world, BlockPos core, Direction.Axis first) {
		Direction.Axis other = first == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
		return mistakes(world, core, other) < mistakes(world, core, first) ? other : first;
	}

	public static Look look(BlockView world, BlockPos core, Direction.Axis axis) {
		int missing = 0, rusted = 0;
		for (Spot s : spots(axis)) {
			BlockState state = world.getBlockState(core.add(s.offset));
			if (!s.part.stands(state)) missing++;
			else if (s.part == Part.FRAME && state.get(IronSheetFrameBlock.RUSTED)) rusted++;
		}
		return new Look(missing, rusted);
	}

	/** Three quarters of its frames, or more. */
	public static boolean seized(int rusted) { return rusted * 4 >= FRAMES * 3; }

	/** Whether all of it, and what touches it, can be looked at without loading a chunk. */
	public static boolean loaded(World world, BlockPos core) { return world.isRegionLoaded(core.add(-REACH - 1, -REACH - 1, -REACH - 1), core.add(REACH + 1, REACH + 1, REACH + 1)); }

	/** What to put there. */
	public static BlockState example(Part part) {
		return switch (part) {
			case FRAME -> ModBlocks.IRON_SHEET_FRAME.getDefaultState();
			case GEARBOX -> ModBlocks.IRON_GEARBOX_FRAME.getDefaultState();
			case BARS -> Blocks.IRON_BARS.getDefaultState().with(PaneBlock.NORTH, true).with(PaneBlock.SOUTH, true).with(PaneBlock.EAST, true).with(PaneBlock.WEST, true);
			case AIR -> Blocks.AIR.getDefaultState();
		};
	}

	private IronHeartStructure() {}
}
