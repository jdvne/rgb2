package org.devines.gunner.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.ConnectingBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.block.enums.SlabType;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * An Outpost as a pure function of its variant and seed: a fenced yard {@link #WIDE} blocks each way from the middle, its gate toward +z. y 0 is the ground itself,
 * y 1 what stands on it. Nothing here knows the world: {@link OutpostPiece} fits it in.
 */
public final class OutpostLayout {
	public enum Variant implements StringIdentifiable {
		/** A tall mast and the hut that listens to it. */
		RADIO,
		/** A road with a barrier across it. */
		CHECKPOINT,
		/** An open shed full of crates and the truck that brings them. */
		DEPOT;

		@Override public String asString() { return name().toLowerCase(Locale.ROOT); }
	}

	/** @param holds a lookout, who never leaves the spot */
	public record Post(BlockPos at, boolean holds) {}
	/** What is in a crate; each has a loot table of its own, {@code chests/outpost_<id>}. */
	public enum Stock { AMMO, WEAPONS, SNIPER }
	public record Crate(BlockPos at, Stock stock) {}
	public record Plan(Map<BlockPos, BlockState> blocks, List<Post> posts, List<Crate> crates) {}

	public static final int WIDE = 12, TOP = 19;
	/** How much of the corners is cut off. */
	private static final int CORNER = 20;
	private static final BlockState AIR = Blocks.AIR.getDefaultState();

	private final Map<BlockPos, BlockState> blocks = new HashMap<>();
	private final List<Post> posts = new ArrayList<>();
	private final List<Crate> crates = new ArrayList<>();
	private final Random random;
	private final Variant variant;

	private OutpostLayout(Variant variant, long seed) {
		this.variant = variant;
		this.random = Random.create(seed);
	}

	public static Variant variant(long seed) { return Variant.values()[(int) Math.floorMod(seed, 3L)]; }

	public static Plan plan(Variant variant, long seed) {
		OutpostLayout o = new OutpostLayout(variant, seed);
		o.yard();
		o.fence();
		switch (variant) {
			case RADIO -> o.radio();
			case CHECKPOINT -> o.checkpoint();
			case DEPOT -> o.depot();
		}
		o.join();
		return o.random.nextBoolean() ? o.mirrored() : new Plan(o.blocks, o.posts, o.crates);
	}

	/** Whether it is in the yard, the fence included. */
	public static boolean inside(int x, int z) { return Math.max(Math.abs(x), Math.abs(z)) <= WIDE && Math.abs(x) + Math.abs(z) <= CORNER; }

	// ---- the three ------------------------------------------------------------------------------------------------------------

	private void radio() {
		mast(6, -6);
		hut(-10, -9, 6, 5, Direction.SOUTH, Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_SPRUCE_LOG);
		set(-9, 1, -8, Blocks.JUKEBOX);                       // the radio, and a table of papers
		set(-8, 1, -8, Blocks.CARTOGRAPHY_TABLE);
		set(-9, 2, -8, Blocks.LIGHTNING_ROD);
		crate(-6, -8, Stock.WEAPONS);
		crate(-6, -7, Stock.AMMO);
		crate(-6, -6, Stock.WEAPONS);
		tower(-10, 4, false);
		tent(7, 1, 5, Blocks.GREEN_WOOL);
		crate(9, 7, Stock.AMMO);
		barrels(8, 8);
		jeep(-1, -2, Blocks.GREEN_TERRACOTTA);
		nest(-5, 9);
		nest(5, 9);
		crate(5, -3, Stock.AMMO);
		fire(2, 7);
		fire(-3, -9);
		posts(new int[][]{{-7, -7}, {3, 5}, {0, 9}, {-5, 8}, {4, -8}, {3, -2}, {-4, 1}});
	}

	private void checkpoint() {
		for (int z = -WIDE; z <= WIDE; z++) for (int x = -2; x <= 2; x++) put(x, 0, z, random.nextInt(5) == 0 ? Blocks.DIRT_PATH : Math.abs(x) == 1 ? Blocks.PACKED_MUD : Blocks.GRAVEL);
		for (int z : new int[]{9, -9}) { // the barriers, half open
			int side = z > 0 ? 1 : -1;
			set(3 * side, 1, z, Blocks.POLISHED_ANDESITE);
			set(3 * side, 2, z, Blocks.POLISHED_ANDESITE);
			for (int i = 0; i < 4; i++) set((2 - i) * side, 2, z, i % 2 == 0 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE);
			nest(-5 * side, z);
			barrier(-1 * side, z - 3 * side);
		}
		hut(5, 4, 5, 5, Direction.WEST, Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.STRIPPED_SPRUCE_LOG);
		set(8, 1, 7, Blocks.CARTOGRAPHY_TABLE);
		crate(8, 5, Stock.WEAPONS);
		hut(-10, -8, 6, 6, Direction.EAST, Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_SPRUCE_LOG);
		crate(-9, -7, Stock.AMMO);
		crate(-8, -7, Stock.AMMO);
		crate(-7, -7, Stock.WEAPONS);
		bedroll(-9, -4);
		bedroll(-7, -4);
		tower(6, -9, false);
		jeep(-8, 2, Blocks.BROWN_TERRACOTTA);
		tent(8, -3, 4, Blocks.BROWN_WOOL);
		barrels(-5, 7);
		crate(4, -5, Stock.AMMO);
		fire(4, 2);
		fire(-4, -10);
		posts(new int[][]{{0, 7}, {0, -6}, {7, 6}, {-7, -6}, {-5, 8}, {5, -8}, {-4, 1}});
	}

	private void depot() {
		// the shed: a back wall, posts, and a sheet-metal roof that rises toward the front
		for (int x = -10; x <= 0; x++) for (int y = 1; y <= 4; y++) put(x, y, -9, x % 5 == 0 ? Blocks.STRIPPED_SPRUCE_LOG : y == 4 ? Blocks.IRON_BARS : Blocks.WEATHERED_CUT_COPPER);
		for (int x = -10; x <= 0; x += 5) for (int y = 1; y <= 4; y++) put(x, y, -3, Blocks.STRIPPED_SPRUCE_LOG);
		for (int x = -11; x <= 1; x++) for (int z = -10; z <= -2; z++) if (inside(x, z)) put(x, 5, z, slab(roof(), z <= -6 ? SlabType.BOTTOM : SlabType.TOP));
		for (int x = -9; x <= -1; x++) for (int z = -8; z <= -3; z++) put(x, 0, z, Blocks.SMOOTH_STONE);
		put(-5, 4, -6, Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true));
		stack(-9, -8, 3);
		stack(-7, -8, 2);
		stack(-3, -8, 3);
		stack(-9, -5, 1);
		crate(-5, -8, Stock.WEAPONS);
		crate(-9, -6, Stock.WEAPONS);
		crate(-4, -6, Stock.AMMO);
		crate(-7, -6, Stock.AMMO);
		crate(-1, -8, Stock.AMMO);
		truck(4, -9);
		tower(6, 4, true);
		tank(-10, 2);
		tent(-5, 4, 5, Blocks.GRAY_WOOL);
		crate(-3, 9, Stock.AMMO);
		nest(0, 9);
		barrels(3, 2);
		for (int x = 8; x <= 10; x++) { // something to shoot at
			set(x, 1, -5, Blocks.HAY_BLOCK);
			set(x, 2, -5, x == 9 ? Blocks.TARGET : Blocks.HAY_BLOCK);
		}
		fire(1, 4);
		fire(2, -6);
		posts(new int[][]{{-6, -4}, {-2, -5}, {2, 6}, {9, 0}, {0, 8}, {-8, 6}, {1, -2}});
	}

	// ---- what they are made of --------------------------------------------------------------------------------------------------

	/** Packed earth in patches. Nothing a tree grows in. */
	private void yard() {
		int a = random.nextInt(64), b = random.nextInt(64);
		for (int x = -WIDE; x <= WIDE; x++) for (int z = -WIDE; z <= WIDE; z++) if (inside(x, z)) {
			double patch = Math.sin((x + a) * 0.45) + Math.cos((z + b) * 0.5) + random.nextDouble() * 1.2;
			put(x, 0, z, patch > 1.4 ? Blocks.GRAVEL : patch > -0.4 ? Blocks.PACKED_MUD : patch > -1.2 ? Blocks.DIRT_PATH : Blocks.BROWN_TERRACOTTA);
		}
	}

	/** Posts and whatever came to hand between them, fallen down here and there; open at the gate, and at a checkpoint behind too. */
	private void fence() {
		for (int x = -WIDE; x <= WIDE; x++) for (int z = -WIDE; z <= WIDE; z++) {
			if (!inside(x, z) || inside(x + 1, z) && inside(x - 1, z) && inside(x, z + 1) && inside(x, z - 1)) continue;
			boolean gateSide = z == WIDE || z == -WIDE && variant == Variant.CHECKPOINT;
			if (gateSide && Math.abs(x) <= 3) {
				if (Math.abs(x) == 3) {
					for (int y = 1; y <= 4; y++) set(x, y, z, Blocks.SPRUCE_LOG);
					set(x, 5, z, Blocks.LANTERN);
				}
				continue;
			}
			int along = Math.abs(x) + Math.abs(z) == CORNER ? Math.abs(x) : Math.abs(x) == WIDE ? z + WIDE : x + WIDE;
			if (along % 4 == 0) { for (int y = 1; y <= 3; y++) set(x, y, z, Blocks.SPRUCE_LOG); continue; }
			int fallen = random.nextInt(14);
			for (int y = 1; y <= (fallen == 0 ? 0 : fallen < 3 ? 1 : 2); y++) set(x, y, z, switch (variant) {
				case RADIO -> y == 1 ? Blocks.WEATHERED_CUT_COPPER : Blocks.IRON_BARS;
				case CHECKPOINT -> y == 1 ? Blocks.MUD_BRICKS : Blocks.IRON_BARS;
				case DEPOT -> along / 4 % 2 == 0 ? Blocks.SPRUCE_PLANKS : Blocks.SPRUCE_FENCE;
			});
		}
	}

	private Block roof() { return random.nextInt(4) == 0 ? Blocks.EXPOSED_CUT_COPPER_SLAB : random.nextInt(3) == 0 ? Blocks.OXIDIZED_CUT_COPPER_SLAB : Blocks.WEATHERED_CUT_COPPER_SLAB; }

	/** Four walls, barred windows, a door in the middle of one side, a lamp, and a patched metal roof that sticks out. */
	private void hut(int x0, int z0, int w, int d, Direction door, Block wall, Block post) {
		int x1 = x0 + w - 1, z1 = z0 + d - 1, mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
			boolean ex = x == x0 || x == x1, ez = z == z0 || z == z1;
			put(x, 0, z, Blocks.SPRUCE_PLANKS);
			for (int y = 1; y <= 3; y++) {
				if (!ex && !ez) { put(x, y, z, AIR); continue; }
				boolean window = y == 2 && (ex != ez) && (ex ? z == mz : x == mx);
				set(x, y, z, ex && ez ? post : window ? Blocks.IRON_BARS : wall);
			}
		}
		int dx = door == Direction.EAST ? x1 : door == Direction.WEST ? x0 : mx, dz = door == Direction.SOUTH ? z1 : door == Direction.NORTH ? z0 : mz;
		BlockState leaf = Blocks.SPRUCE_DOOR.getDefaultState().with(DoorBlock.FACING, door.getOpposite()).with(DoorBlock.OPEN, true); // doglins don't open doors
		put(dx, 1, dz, leaf.with(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		put(dx, 2, dz, leaf.with(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = z0 - 1; z <= z1 + 1; z++) if (inside(x, z)) put(x, 4, z, slab(roof(), SlabType.BOTTOM));
		put(mx, 4, mz, Blocks.WEATHERED_CUT_COPPER);
		put(mx, 3, mz, Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true));
	}

	/** Four legs, a ladder up one of them, and a roofed platform with sandbags round it: a lookout's post, and a crate for the rifle. Its corner is the lowest x and z. */
	private void tower(int x0, int z0, boolean high) {
		int floor = high ? 8 : 7, x1 = x0 + 3, z1 = z0 + 3;
		for (int x : new int[]{x0, x1}) for (int z : new int[]{z0, z1}) for (int y = 1; y <= floor + 3; y++) put(x, y, z, y <= floor ? Blocks.SPRUCE_LOG : Blocks.SPRUCE_FENCE);
		for (int i = 1; i <= 2; i++) for (int y = 3; y < floor; y += 3) { set(x0 + i, y, z0, Blocks.SPRUCE_FENCE); set(x0 + i, y, z1, Blocks.SPRUCE_FENCE); set(x1, y, z0 + i, Blocks.SPRUCE_FENCE); }
		for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = z0 - 1; z <= z1 + 1; z++) {
			boolean edge = x < x0 || x > x1 || z < z0 || z > z1;
			put(x, floor, z, Blocks.SPRUCE_PLANKS);
			if (edge) put(x, floor + 1, z, (x + z) % 3 == 0 ? Blocks.MUD_BRICKS : Blocks.PACKED_MUD);
			put(x, floor + 4, z, slab(roof(), SlabType.BOTTOM));
		}
		for (int y = 1; y <= floor; y++) put(x0 + 1, y, z0 + 1, AIR);
		// the ladder needs something behind it all the way
		for (int y = 1; y <= floor; y++) {
			put(x0, y, z0 + 1, Blocks.STRIPPED_SPRUCE_LOG);
			put(x0 + 1, y, z0 + 1, Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.EAST));
		}
		put(x1, floor + 1, z1, Blocks.SPRUCE_FENCE);
		put(x0 + 1, floor + 3, z1, AIR);
		crate(x1, floor + 1, z0 + 1, Stock.SNIPER);
		posts.add(new Post(new BlockPos(x0 + 2, floor + 1, z0 + 2), true));
	}

	/** A ridge of wool along z, with somebody's bed in it. */
	private void tent(int x, int z, int length, Block wool) {
		for (int i = 0; i < length; i++) {
			for (int s : new int[]{-1, 1}) {
				set(x + 2 * s, 1, z + i, wool);
				set(x + s, 2, z + i, wool);
			}
			set(x, 3, z + i, wool);
		}
		set(x, 1, z, Blocks.SPRUCE_FENCE);
		set(x, 2, z, Blocks.SPRUCE_FENCE);
		bedroll(x - 1, z + 2);
		if (length > 4) bedroll(x + 1, z + 2);
	}

	private void bedroll(int x, int z) {
		put(x, 1, z, Blocks.WHITE_CARPET);
		put(x, 1, z + 1, Blocks.GREEN_CARPET);
	}

	/** Sandbags, open toward the middle of the yard. */
	private void nest(int x, int z) {
		int out = z > 0 ? 1 : -1;
		for (int i = -2; i <= 2; i++) {
			set(x + i, 1, z + out, Blocks.MUD_BRICKS);
			if (Math.abs(i) < 2) put(x + i, 2, z + out, slab(Blocks.MUD_BRICK_SLAB, SlabType.BOTTOM));
		}
		for (int i : new int[]{-2, 2}) put(x + i, 1, z, slab(Blocks.MUD_BRICK_SLAB, SlabType.BOTTOM));
	}

	/** Something in the road to drive around. */
	private void barrier(int x, int z) {
		for (int i = 0; i < 2; i++) put(x + i, 1, z, Blocks.STONE_BRICKS);
	}

	private void fire(int x, int z) { set(x, 1, z, Blocks.LAVA_CAULDRON); }

	/** Empty ones, for looks. */
	private void barrels(int x, int z) {
		set(x, 1, z, Blocks.COMPOSTER);
		set(x + 1, 1, z, Blocks.HAY_BLOCK);
	}

	private void crate(int x, int z, Stock stock) { crate(x, 1, z, stock); }

	private void crate(int x, int y, int z, Stock stock) {
		put(x, y, z, Blocks.BARREL.getDefaultState().with(Properties.FACING, Direction.UP));
		crates.add(new Crate(new BlockPos(x, y, z), stock));
	}

	/** Boxes up to so many high, with nothing in them. */
	private void stack(int x, int z, int high) {
		for (int i = 0; i < 2; i++) for (int y = 1; y <= high - i; y++) put(x + i, y, z, (y + i) % 2 == 0 ? Blocks.STRIPPED_SPRUCE_WOOD : Blocks.SPRUCE_PLANKS);
	}

	private void mast(int x, int z) {
		for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
			set(x + i, 1, z + j, Blocks.POLISHED_ANDESITE);
			for (int y = 2; y <= 8; y++) if (i != 0 && j != 0 || y % 3 == 2 && (i != 0 || j != 0)) set(x + i, y, z + j, Blocks.IRON_BARS);
		}
		set(x, 8, z, Blocks.IRON_BLOCK);
		for (int y = 9; y <= 16; y++) set(x, y, z, Blocks.IRON_BARS);
		for (int y : new int[]{11, 14}) for (int i = -2; i <= 2; i++) if (i != 0) set(y == 11 ? x + i : x, y, y == 11 ? z : z + i, Blocks.IRON_BARS);
		set(x, 17, z, Blocks.RED_CONCRETE);
		set(x, 18, z, Blocks.LIGHTNING_ROD);
		set(x - 2, 2, z + 1, Blocks.WHITE_CONCRETE); // a dish on a stand
		set(x - 2, 1, z + 1, Blocks.SPRUCE_FENCE);
	}

	private static BlockState stairs(Block b, Direction up, BlockHalf half) { return b.getDefaultState().with(StairsBlock.FACING, up).with(StairsBlock.HALF, half); }

	/** Nose toward +z; burnt out years ago. */
	private void jeep(int x, int z, Block paint) {
		for (int i : new int[]{-1, 1}) for (int j : new int[]{0, 3}) set(x + i, 1, z + j, Blocks.COAL_BLOCK);
		for (int j = 0; j <= 4; j++) put(x, 1, z + j, slab(Blocks.POLISHED_BLACKSTONE_SLAB, SlabType.TOP));
		for (int i : new int[]{-1, 1}) for (int j : new int[]{1, 2, 4}) put(x + i, 1, z + j, j == 4 ? paint.getDefaultState() : slab(Blocks.POLISHED_BLACKSTONE_SLAB, SlabType.TOP));
		for (int i = -1; i <= 1; i++) {
			set(x + i, 2, z + 4, paint);
			set(x + i, 2, z + 3, paint);
			set(x + i, 2, z, paint);
			put(x + i, 3, z + 3, Blocks.IRON_BARS);
		}
		for (int i : new int[]{-1, 1}) put(x + i, 2, z + 1, stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH, BlockHalf.BOTTOM));
		put(x, 1, z + 4, Blocks.POLISHED_BLACKSTONE);
	}

	/** A cab toward +z, and a canvas over the load. */
	private void truck(int x, int z) {
		for (int j = 0; j <= 8; j++) for (int i = 0; i <= 2; i++) {
			boolean wheel = i != 1 && (j == 1 || j == 2 || j == 6);
			put(x + i, 1, z + j, wheel ? Blocks.COAL_BLOCK.getDefaultState() : slab(Blocks.POLISHED_BLACKSTONE_SLAB, SlabType.TOP));
			if (j <= 5) { // the bed
				if (i != 1) set(x + i, 2, z + j, Blocks.DARK_OAK_PLANKS);
				if (j < 2 || j == 5) continue; // the canvas leaves the tail open
				put(x + i, 3, z + j, Blocks.GREEN_WOOL);
				if (i == 1) put(x + i, 4, z + j, Blocks.GREEN_CARPET);
			} else {
				set(x + i, 2, z + j, Blocks.GREEN_TERRACOTTA);
				if (j < 8) put(x + i, 3, z + j, j == 7 ? Blocks.LIGHT_GRAY_STAINED_GLASS : Blocks.GREEN_TERRACOTTA);
				if (j < 8) put(x + i, 4, z + j, slab(Blocks.MOSSY_COBBLESTONE_SLAB, SlabType.BOTTOM));
			}
		}
		crate(x + 1, 2, z + 1, Stock.AMMO);
	}

	/** Fuel, lying on its side. */
	private void tank(int x, int z) {
		for (int j = 0; j < 5; j++) for (int i = 0; i < 2; i++) {
			if (j == 0 || j == 4) set(x + i, 1, z + j, Blocks.POLISHED_ANDESITE);
			for (int y = 2; y <= 3; y++) set(x + i, y, z + j, j == 2 ? Blocks.RED_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE);
		}
	}

	private void posts(int[][] at) { for (int[] p : at) posts.add(new Post(new BlockPos(p[0], 1, p[1]), false)); }

	// ---- blocks --------------------------------------------------------------------------------------------------------------

	private static BlockState slab(Block slab, SlabType type) { return slab.getDefaultState().with(SlabBlock.TYPE, type); }

	private void put(int x, int y, int z, BlockState state) { blocks.put(new BlockPos(x, y, z), state); }
	private void put(int x, int y, int z, Block block) { put(x, y, z, block.getDefaultState()); }
	private void set(int x, int y, int z, Block block) { put(x, y, z, block); }

	/** Fences and bars take hold of what is beside them, as the game would have them do. */
	private void join() {
		Map<BlockPos, BlockState> joined = new HashMap<>();
		blocks.forEach((p, state) -> {
			BlockState s = state;
			for (Direction d : Direction.Type.HORIZONTAL) {
				BlockState beside = blocks.getOrDefault(p.offset(d), AIR);
				boolean holds = beside.isOpaqueFullCube() || beside.getBlock().getClass() == state.getBlock().getClass();
				if (state.getBlock() instanceof FenceBlock || state.isOf(Blocks.IRON_BARS)) s = s.with(ConnectingBlock.FACING_PROPERTIES.get(d), holds);
			}
			if (s != state) joined.put(p, s);
		});
		blocks.putAll(joined);
	}

	private Plan mirrored() {
		Map<BlockPos, BlockState> out = new HashMap<>();
		blocks.forEach((p, s) -> out.put(flip(p), s.mirror(BlockMirror.FRONT_BACK)));
		return new Plan(out, posts.stream().map(p -> new Post(flip(p.at), p.holds)).toList(), crates.stream().map(c -> new Crate(flip(c.at), c.stock)).toList());
	}

	private static BlockPos flip(BlockPos p) { return new BlockPos(-p.getX(), p.getY(), p.getZ()); }
}
