package org.devines.paratech.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChiseledBookshelfBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.LecternBlock;
import net.minecraft.block.PaneBlock;
import net.minecraft.block.PillarBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.math.random.Xoroshiro128PlusPlusRandom;
import org.devines.paratech.Rf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Quiet Library: everything in one, worked out from its seed alone, since each chunk it stands in builds its own part. y = 0
 * is the floor, level with the ground at the door, which looks north; the aisles run south. The floor is wool, so it is quiet.
 */
public final class LibraryLayout {
	/** What is in one slot of a chiseled bookshelf. */
	public enum Book { NONE, PLAIN, ENCHANTED, GUIDE }

	/** {@code shelves} has the six slots of every chiseled bookshelf; {@code poems}, whether the lectern holds {@link LibraryPoems}. */
	public record Plan(Map<BlockPos, BlockState> blocks, Map<BlockPos, List<Book>> shelves, boolean table, boolean poems) {}

	/** The space it takes up, eaves and doorstep included, and how deep its footing may go. */
	public static final int X = 5, Z0 = -1, Z1 = 11, TOP = 9, FOOTING = 4;
	/** Books in a chiseled bookshelf. */
	public static final int SLOTS = 6;
	/** Where the enchanting table goes, or the lectern if there is none. */
	public static final BlockPos DESK = new BlockPos(0, 1, 7);

	/** Whether the building itself, not just the cleared space around it, covers this column: it needs a footing. */
	public static boolean covers(int x, int z) { return Math.abs(x) <= 4 && z >= 0 && z <= 10 || z == Z0 && Math.abs(x) <= 1; }

	public static Plan plan(long seed) {
		Random random = new Xoroshiro128PlusPlusRandom(seed);
		Map<BlockPos, BlockState> blocks = new HashMap<>();
		boolean table = random.nextFloat() < Rf.LIBRARY_TABLE_CHANCE;
		shell(blocks);
		blocks.put(DESK, table ? Blocks.ENCHANTING_TABLE.getDefaultState() : Blocks.LECTERN.getDefaultState().with(LecternBlock.FACING, Direction.NORTH));
		Map<BlockPos, List<Book>> shelves = shelves(blocks, random);
		boolean poems = !table && random.nextFloat() < Rf.LIBRARY_POEMS_CHANCE;
		if (poems) blocks.computeIfPresent(DESK, (p, lectern) -> lectern.with(LecternBlock.HAS_BOOK, true));
		return new Plan(blocks, shelves, table, poems);
	}

	private static void put(Map<BlockPos, BlockState> to, int x, int y, int z, BlockState state) { to.put(new BlockPos(x, y, z), state); }
	private static void put(Map<BlockPos, BlockState> to, int x, int y, int z, Block block) { put(to, x, y, z, block.getDefaultState()); }

	private static void shell(Map<BlockPos, BlockState> b) {
		for (int x = -X; x <= X; x++) for (int z = Z0; z <= Z1; z++) for (int y = 1; y <= TOP; y++) put(b, x, y, z, Blocks.AIR);
		for (int x = -4; x <= 4; x++) for (int z = 0; z <= 10; z++) {
			put(b, x, 0, z, Math.abs(x) <= 2 && z >= 1 && z <= 8 ? Blocks.BROWN_WOOL : Blocks.DARK_OAK_PLANKS);
			boolean side = Math.abs(x) == 4, end = z == 0 || z == 10;
			if (side || end) for (int y = 1; y <= 4; y++) put(b, x, y, z, side && (end || z == 5) ? Blocks.STRIPPED_BIRCH_LOG : y == 1 ? Blocks.DARK_OAK_PLANKS : Blocks.BIRCH_PLANKS);
			if (end) for (int y = 5; y <= 7; y++) if (Math.abs(x) <= 8 - y) put(b, x, y, z, Blocks.BIRCH_PLANKS);
		}
		for (int x = -1; x <= 1; x++) put(b, x, 0, Z0, Blocks.DARK_OAK_PLANKS);
		// a gable roof, its eaves one block out all round
		for (int z = Z0; z <= Z1; z++) {
			for (int i = 0; i < 5; i++) {
				put(b, i - 5, 4 + i, z, Blocks.DARK_OAK_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.EAST));
				put(b, 5 - i, 4 + i, z, Blocks.DARK_OAK_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.WEST));
			}
			put(b, 0, 8, z, Blocks.DARK_OAK_PLANKS);
			put(b, 0, 9, z, Blocks.DARK_OAK_SLAB);
		}
		BlockState pane = Blocks.GLASS_PANE.getDefaultState().with(PaneBlock.EAST, true).with(PaneBlock.WEST, true);
		for (int y = 2; y <= 3; y++) for (int x : new int[]{-2, 2}) put(b, x, y, 0, pane);
		for (int z : new int[]{0, 10}) put(b, 0, 6, z, pane);
		BlockState door = Blocks.BIRCH_DOOR.getDefaultState().with(DoorBlock.FACING, Direction.SOUTH);
		put(b, 0, 1, 0, door);
		put(b, 0, 2, 0, door.with(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		BlockState lantern = Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true);
		for (int z : new int[]{2, 7}) {
			for (int x = -3; x <= 3; x++) put(b, x, 5, z, Blocks.STRIPPED_BIRCH_LOG.getDefaultState().with(PillarBlock.AXIS, Direction.Axis.X));
			put(b, 0, 4, z, lantern);
		}
		put(b, 0, 7, Z0, lantern);
		for (int x : new int[]{-3, 3}) {
			for (int y = 1; y <= 3; y++) put(b, x, y, 9, Blocks.BIRCH_PLANKS);
			for (int z = 2; z <= 9; z++) put(b, x, 4, z, Blocks.DARK_OAK_SLAB);
			put(b, x, 1, 1, Blocks.POTTED_BIRCH_SAPLING);
		}
		for (int x = -2; x <= 2; x++) put(b, x, 4, 9, Blocks.DARK_OAK_SLAB);
	}

	/** Where the shelves stand and which way each faces: along both sides, across the back, and a low row in the middle. */
	private static Map<BlockPos, Direction> places(Random random) {
		Map<BlockPos, Direction> at = new java.util.LinkedHashMap<>(); // in order, so a seed always gives the same library
		for (int y = 1; y <= 3; y++) {
			for (int z = 2; z <= 8; z++) { at.put(new BlockPos(-3, y, z), Direction.EAST); at.put(new BlockPos(3, y, z), Direction.WEST); }
			for (int x = -2; x <= 2; x++) at.put(new BlockPos(x, y, 9), Direction.NORTH);
			if (y <= 2) for (int z = 3; z <= 5; z++) at.put(new BlockPos(0, y, z), random.nextBoolean() ? Direction.EAST : Direction.WEST);
		}
		return at;
	}

	/** Some of the shelves are chiseled; one slot among all of theirs has the Guide, a few have enchanted books, and about half the rest plain ones. */
	private static Map<BlockPos, List<Book>> shelves(Map<BlockPos, BlockState> blocks, Random random) {
		Map<BlockPos, Direction> places = places(random);
		List<BlockPos> order = Util.copyShuffled(places.keySet().stream(), random);
		int chiseled = random.nextBetween(Rf.LIBRARY_CHISELED_MIN, Rf.LIBRARY_CHISELED_MAX), enchanted = random.nextBetween(Rf.LIBRARY_ENCHANTED_MIN, Rf.LIBRARY_ENCHANTED_MAX);
		List<Book> books = new ArrayList<>();
		books.add(Book.GUIDE);
		for (int i = 1; i < chiseled * SLOTS; i++) books.add(i <= enchanted ? Book.ENCHANTED : random.nextFloat() < Rf.LIBRARY_BOOK_CHANCE ? Book.PLAIN : Book.NONE);
		Util.shuffle(books, random);
		Map<BlockPos, List<Book>> shelves = new HashMap<>();
		for (int i = 0; i < order.size(); i++) {
			BlockPos p = order.get(i);
			if (i >= chiseled) { blocks.put(p, Blocks.BOOKSHELF.getDefaultState()); continue; }
			List<Book> slots = List.copyOf(books.subList(i * SLOTS, (i + 1) * SLOTS));
			BlockState state = Blocks.CHISELED_BOOKSHELF.getDefaultState().with(net.minecraft.state.property.Properties.HORIZONTAL_FACING, places.get(p));
			for (int s = 0; s < SLOTS; s++) state = state.with(ChiseledBookshelfBlock.SLOT_OCCUPIED_PROPERTIES.get(s), slots.get(s) != Book.NONE);
			blocks.put(p, state);
			shelves.put(p, slots);
		}
		return shelves;
	}

	private LibraryLayout() {}
}
