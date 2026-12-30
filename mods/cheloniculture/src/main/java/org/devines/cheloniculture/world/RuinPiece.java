package org.devines.cheloniculture.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.entity.BrushableBlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.block.enums.SlabType;
import net.minecraft.loot.LootTable;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.state.property.Properties;
import net.minecraft.structure.StructureContext;
import net.minecraft.structure.StructurePiece;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.ModBlocks;
import org.devines.cheloniculture.automation.ModAutomation;
import org.devines.cheloniculture.automation.TubeBlock;

import java.util.ArrayList;
import java.util.List;

/**
 * The one piece of a {@link RuinStructure}. Layouts are written in local coordinates (x across the width, z across the
 * depth, y = 0 the ground layer, which the floor replaces) and turned by the piece's rotation.
 * <p>
 * A piece is generated chunk by chunk, so every random choice comes from the piece's own seed ({@link #noise} for
 * per-block decay, a fresh {@link Random} for whole-structure choices), never from the per-chunk random.
 */
public class RuinPiece extends StructurePiece {
	public static final RegistryKey<LootTable> NEST_LOOT = loot("archaeology/turtle_nest");
	public static final RegistryKey<LootTable> GRAVEL_NEST_LOOT = loot("archaeology/gravel_nest");
	public static final RegistryKey<LootTable> GRAVEL_FINDS_LOOT = loot("archaeology/gravel_nest_finds");
	public static final RegistryKey<LootTable> SOUL_NEST_LOOT = loot("archaeology/soul_nest");
	public static final RegistryKey<LootTable> END_NEST_LOOT = loot("archaeology/end_nest");
	public static final RegistryKey<LootTable> LAB_DIG_LOOT = loot("archaeology/ruined_lab");
	public static final RegistryKey<LootTable> LAB_CHEST_LOOT = loot("chests/ruined_lab");
	public static final RegistryKey<LootTable> GATE_DIG_LOOT = loot("archaeology/tide_gate_ruins");
	public static final RegistryKey<LootTable> GATE_CHEST_LOOT = loot("chests/tide_gate_ruins");

	/** How far below the floor the foundation may reach, and how high each kind builds. */
	private static final int BELOW = 8, ABOVE = 8;

	private final RuinStructure.Kind kind;
	private final BlockPos origin;
	private final BlockRotation rotation;
	private final long seed;

	public RuinPiece(RuinStructure.Kind kind, BlockPos origin, BlockRotation rotation, long seed) {
		super(ModStructures.RUIN_PIECE, 0, box(kind, origin, rotation));
		this.kind = kind;
		this.origin = origin;
		this.rotation = rotation;
		this.seed = seed;
	}

	public RuinPiece(NbtCompound nbt) {
		super(ModStructures.RUIN_PIECE, nbt);
		this.kind = RuinStructure.Kind.valueOf(nbt.getString("Kind"));
		this.origin = NbtHelper.toBlockPos(nbt, "Origin").orElse(BlockPos.ORIGIN);
		this.rotation = BlockRotation.values()[nbt.getInt("Rot")];
		this.seed = nbt.getLong("Seed");
	}

	@Override
	protected void writeNbt(StructureContext context, NbtCompound nbt) {
		nbt.putString("Kind", kind.name());
		nbt.put("Origin", NbtHelper.fromBlockPos(origin));
		nbt.putInt("Rot", rotation.ordinal());
		nbt.putLong("Seed", seed);
	}

	private static BlockBox box(RuinStructure.Kind kind, BlockPos origin, BlockRotation rotation) {
		boolean turned = rotation == BlockRotation.CLOCKWISE_90 || rotation == BlockRotation.COUNTERCLOCKWISE_90;
		int sx = turned ? kind.depth : kind.width, sz = turned ? kind.width : kind.depth;
		return new BlockBox(origin.getX(), origin.getY() - BELOW, origin.getZ(), origin.getX() + sx - 1, origin.getY() + ABOVE, origin.getZ() + sz - 1);
	}

	private static RegistryKey<LootTable> loot(String path) {
		return RegistryKey.of(RegistryKeys.LOOT_TABLE, Identifier.of(Cheloniculture.MOD_ID, path));
	}

	@Override
	public void generate(StructureWorldAccess world, StructureAccessor structures, ChunkGenerator generator, Random chunkRandom,
			BlockBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
		Canvas c = new Canvas(world, chunkBox, generator.getSeaLevel());
		switch (kind) {
			case NEST -> nest(c);
			case GRAVEL_NEST -> gravelNest(c);
			case SOUL_NEST -> soulNest(c);
			case END_NEST -> endNest(c);
			case LAB -> lab(c);
			case TIDE_GATE -> tideGate(c, false);
			case BURIED_TIDE_GATE -> tideGate(c, true);
		}
		c.connectTubes();
	}

	// ---- turtle nest ---------------------------------------------------------------------------------------------

	/** A low sand mound on the beach with one or two clutches buried in it (suspicious sand: brush the eggs out). */
	private void nest(Canvas c) {
		// only on open sand: the structure start can't see surface blocks, so check the built world. Another chunk may
		// already have built its half of the nest here (sand mound on suspicious sand), which must give the same answer.
		BlockState ground = c.get(2, 0, 2), above = c.get(2, 1, 2);
		if (!ground.isIn(BlockTags.SAND) || !(above.isAir() || above.isOf(Blocks.SAND))) return;
		Random r = Random.create(seed);
		boolean second = r.nextBoolean();
		int sx = r.nextBoolean() ? 1 : 3;
		// a dome that slopes off in sand layers: full blocks in a plus at the middle, thick layers in its corners and on
		// top, thin ones around the rim
		for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) {
			int ring = Math.max(Math.abs(x - 2), Math.abs(z - 2)); // 0 middle, 1 inner square, 2 rim
			boolean plus = x == 2 || z == 2;
			if (ring <= 1 && !c.get(x, 0, z).isIn(BlockTags.SAND)) c.set(x, 0, z, Blocks.SAND.getDefaultState());
			if (!c.get(x, 0, z).isIn(BlockTags.SAND) || !c.get(x, 1, z).isAir()) continue;
			float n = c.noise(x, 1, z, 1);
			if (ring <= 1 && plus) {
				c.set(x, 1, z, Blocks.SAND.getDefaultState());
				int top = ring == 0 ? 3 + (int) (n * 2) : 1 + (int) (n * 2); // 3-4 on the crown, 1-2 on the arms
				c.set(x, 2, z, layers(top));
			} else if (ring == 1) {
				c.set(x, 1, z, layers(5 + (int) (n * 2))); // 5-6 in the inner corners
			} else if (plus || Math.abs(x - 2) + Math.abs(z - 2) == 3) {
				c.set(x, 1, z, layers(2 + (int) (n * 2))); // 2-3 on the rim
			} else if (n < 0.5f) {
				c.set(x, 1, z, layers(1)); // the rim's own corners, now and then
			}
		}
		c.brushable(2, 0, 2, Blocks.SUSPICIOUS_SAND, NEST_LOOT);
		if (second) c.brushable(sx, 0, 2, Blocks.SUSPICIOUS_SAND, NEST_LOOT);
	}

	/**
	 * A gravel nest on a stony shore: a heap of gravel sloping off in gravel layers, with loose stones in the rim, one or two clutches buried under it
	 * (suspicious gravel) and, now and then, other finds in the rim.
	 */
	private void gravelNest(Canvas c) {
		// on bare stone or gravel only; another chunk may already have built its half (the heap on suspicious gravel)
		BlockState ground = c.get(2, 0, 2), above = c.get(2, 1, 2);
		boolean stony = ground.isIn(BlockTags.BASE_STONE_OVERWORLD) || ground.isOf(Blocks.GRAVEL) || ground.isOf(Blocks.SUSPICIOUS_GRAVEL);
		if (!stony || !(above.isAir() || above.isOf(Blocks.GRAVEL))) return;
		// and solid ground under the whole heap: never at a cliff edge, where the gravel would hang in the air
		for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) {
			BlockState g = c.get(x, 0, z), under = c.get(x, -1, z);
			if (g.isAir() || g.isLiquid() || under.isAir() || under.isLiquid()) return;
		}
		Random r = Random.create(seed);
		boolean second = r.nextBoolean();
		int sx = r.nextBoolean() ? 1 : 3;
		// a heap that slopes off in gravel layers, like the sand nest, with loose stones round the rim
		for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) {
			int ring = Math.max(Math.abs(x - 2), Math.abs(z - 2));
			boolean plus = x == 2 || z == 2;
			float n = c.noise(x, 1, z, 25), stone = c.noise(x, 1, z, 26);
			if (ring <= 1) c.set(x, 0, z, Blocks.GRAVEL.getDefaultState()); // the bed the eggs are buried in
			if (!c.get(x, 1, z).isAir()) continue;
			if (ring <= 1 && plus) {
				c.set(x, 1, z, Blocks.GRAVEL.getDefaultState());
				c.set(x, 2, z, gravelLayers(ring == 0 ? 3 + (int) (n * 2) : 1 + (int) (n * 2))); // 3-4 on the crown, 1-2 on the arms
			} else if (ring == 1) {
				c.set(x, 1, z, gravelLayers(5 + (int) (n * 2))); // 5-6 in the inner corners
			} else if (plus || Math.abs(x - 2) + Math.abs(z - 2) == 3) {
				if (stone < 0.2f) c.set(x, 1, z, Blocks.COBBLESTONE.getDefaultState());
				else if (stone < 0.35f) c.set(x, 1, z, Blocks.MOSSY_COBBLESTONE.getDefaultState());
				else c.set(x, 1, z, gravelLayers(2 + (int) (n * 2))); // 2-3 on the rim
			} else if (n < 0.5f) {
				c.set(x, 1, z, stone < 0.5f ? gravelLayers(1)
					: Blocks.STONE_BUTTON.getDefaultState().with(Properties.BLOCK_FACE, net.minecraft.block.enums.BlockFace.FLOOR)); // the rim's corners, now and then
			}
		}
		c.brushable(2, 0, 2, Blocks.SUSPICIOUS_GRAVEL, GRAVEL_NEST_LOOT, Blocks.STONE);
		if (second) c.brushable(sx, 0, 2, Blocks.SUSPICIOUS_GRAVEL, GRAVEL_NEST_LOOT, Blocks.STONE);
		// finds in the rim: flint, a nugget, a scute, now and then a stray egg
		int[][] rim = {{2, 0}, {0, 2}, {4, 2}, {2, 4}};
		int finds = 1 + (r.nextFloat() < 0.4f ? 1 : 0);
		for (int i = 0, start = r.nextInt(rim.length); i < finds; i++) {
			int[] f = rim[(start + i) % rim.length];
			c.brushable(f[0], 0, f[1], Blocks.SUSPICIOUS_GRAVEL, GRAVEL_FINDS_LOOT, Blocks.STONE);
		}
	}

	/** A mound of soul sand on a cavern floor of a soul sand valley, sloping off in soul sand layers, with one or two Nether clutches buried under it. */
	private void soulNest(Canvas c) {
		// caves are carved after the spot was chosen, and basalt pillars grown: look again. The neighboring chunk may have built its half already.
		BlockState above = c.get(2, 1, 2);
		if (!(above.isAir() || above.isOf(Blocks.SOUL_SAND) && c.get(2, 0, 2).isOf(ModBlocks.SUSPICIOUS_SOUL_SAND))) return;
		for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) if (hollow(c.get(x, -2, z)) || c.get(x, 0, z).isLiquid() || c.get(x, 1, z).isLiquid()) return;
		Random r = Random.create(seed);
		boolean second = r.nextBoolean();
		int sx = r.nextBoolean() ? 1 : 3;
		for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) {
			int ring = Math.max(Math.abs(x - 2), Math.abs(z - 2));
			if (ring <= 1) { // the bed the eggs are buried in
				if (hollow(c.get(x, -1, z))) c.set(x, -1, z, Blocks.SOUL_SOIL.getDefaultState());
				c.set(x, 0, z, Blocks.SOUL_SAND.getDefaultState());
			}
			if (hollow(c.get(x, 0, z)) || !c.get(x, 1, z).isAir()) continue;
			boolean heap = ring <= 1 && (x == 2 || z == 2);
			if (heap) c.set(x, 1, z, Blocks.SOUL_SAND.getDefaultState());
			int n = slope(c, x, z, 27);
			if (n > 0 && c.get(x, heap ? 2 : 1, z).isAir()) c.set(x, heap ? 2 : 1, z, ModBlocks.SOUL_SAND_LAYER.getDefaultState().with(net.minecraft.block.SnowBlock.LAYERS, n));
		}
		c.brushable(2, 0, 2, ModBlocks.SUSPICIOUS_SOUL_SAND, SOUL_NEST_LOOT, Blocks.SOUL_SOIL);
		if (second) c.brushable(sx, 0, 2, ModBlocks.SUSPICIOUS_SOUL_SAND, SOUL_NEST_LOOT, Blocks.SOUL_SOIL);
	}

	/**
	 * The sand nest upside down, under an outer End island: y = 0 is the lowest rock of the island, the clutches sit in it, and the mound of
	 * crushed end stone hangs below them, sloping off in layers that hang too.
	 */
	private void endNest(Canvas c) {
		BlockState below = c.get(2, -1, 2);
		if (!(below.isAir() || below.isOf(ModBlocks.CRUSHED_END_STONE))) return;
		for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) for (int y = 1; y <= 3; y++) if (hollow(c.get(x, y, z))) return; // an island over all of it
		Random r = Random.create(seed);
		boolean second = r.nextBoolean();
		int sx = r.nextBoolean() ? 1 : 3;
		for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) {
			int ring = Math.max(Math.abs(x - 2), Math.abs(z - 2));
			if (ring <= 1) c.set(x, 0, z, ModBlocks.CRUSHED_END_STONE.getDefaultState());
			if (hollow(c.get(x, 0, z)) || !c.get(x, -1, z).isAir()) continue;
			boolean heap = ring <= 1 && (x == 2 || z == 2);
			if (heap) c.set(x, -1, z, ModBlocks.CRUSHED_END_STONE.getDefaultState());
			int n = slope(c, x, z, 28);
			if (n > 0 && c.get(x, heap ? -2 : -1, z).isAir()) c.set(x, heap ? -2 : -1, z, ModBlocks.CRUSHED_END_STONE_LAYER.getDefaultState()
				.with(org.devines.cheloniculture.block.HangingLayerBlock.HANGING, true).with(net.minecraft.block.SnowBlock.LAYERS, n));
		}
		c.find(2, 0, 2, ModBlocks.SUSPICIOUS_CRUSHED_END_STONE, END_NEST_LOOT);
		if (second) c.find(sx, 0, 2, ModBlocks.SUSPICIOUS_CRUSHED_END_STONE, END_NEST_LOOT);
	}

	private static boolean hollow(BlockState s) { return s.isAir() || s.isLiquid() || s.isReplaceable(); }

	/** How many layers a nest's mound has at (x, z), as the sand nest's: 3-4 on the crown, 1-2 on the arms, 5-6 in the inner corners, 2-3 round the rim. */
	private static int slope(Canvas c, int x, int z, int salt) {
		int dx = Math.abs(x - 2), dz = Math.abs(z - 2), more = (int) (c.noise(x, 1, z, salt) * 2);
		if (dx + dz == 0) return 3 + more;
		if (dx <= 1 && dz <= 1) return (dx + dz == 1 ? 1 : 5) + more;
		return dx + dz < 4 ? 2 + more : more; // the rim's own corners, now and then
	}

	private static BlockState gravelLayers(int n) {
		return ModBlocks.GRAVEL_LAYER.getDefaultState().with(net.minecraft.block.SnowBlock.LAYERS, Math.max(1, Math.min(8, n)));
	}

	private static BlockState layers(int n) {
		return ModBlocks.SAND_LAYER.getDefaultState().with(net.minecraft.block.SnowBlock.LAYERS, Math.max(1, Math.min(8, n)));
	}

	// ---- ruined lab ----------------------------------------------------------------------------------------------

	/**
	 * A collapsed copper lab on the sea floor: a broken tank, a broken nursery and an incubator joined by tubes, a
	 * chest, and finds buried in the silt (suspicious sand and gravel).
	 */
	private void lab(Canvas c) {
		Random r = Random.create(seed);
		int w = kind.width, d = kind.depth;
		boolean controller = r.nextFloat() < 0.5f, incubator = r.nextFloat() < 0.4f, nurseryController = r.nextFloat() < 0.35f;
		boolean stand = r.nextFloat() < 0.6f;

		for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
			c.foundation(x, z, Blocks.GRAVEL.getDefaultState());
			boolean edge = x == 0 || z == 0 || x == w - 1 || z == d - 1;
			if (edge && c.noise(x, 0, z, 3) < 0.25f) continue; // the sea floor shows through at the broken edges
			c.set(x, 0, z, (x + z) % 2 == 0 ? Blocks.POLISHED_ANDESITE.getDefaultState() : Blocks.SMOOTH_STONE.getDefaultState());
			for (int y = 1; y <= 5; y++) {
				if (!edge) { c.clear(x, y, z); continue; }
				// walls crumble more the higher they go; a doorway in the middle of the front
				boolean door = z == 0 && x == w / 2 && y <= 2;
				boolean window = (y == 2 || y == 3) && ((z == 0 || z == d - 1) ? x % 3 == 1 : z % 3 == 1) && x != 0 && x != w - 1;
				float keep = 1.0f - 0.18f * (y - 1);
				if (door || c.noise(x, y, z, 4) > keep) { c.clear(x, y, z); continue; }
				BlockState wall = y == 1 ? (c.noise(x, y, z, 5) < 0.5f ? Blocks.MOSSY_STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS).getDefaultState()
					: window ? Blocks.GLASS.getDefaultState()
					: (c.noise(x, y, z, 5) < 0.35f ? Blocks.WEATHERED_CUT_COPPER : Blocks.OXIDIZED_CUT_COPPER).getDefaultState();
				c.set(x, y, z, wall);
			}
		}
		// what is left of the roof: a few copper slabs on top of the walls' inner ring
		for (int x = 1; x < w - 1; x++) for (int z = 1; z < d - 1; z++) {
			if ((x == 1 || z == 1 || x == w - 2 || z == d - 2) && c.noise(x, 5, z, 6) < 0.2f) {
				c.set(x, 5, z, Blocks.OXIDIZED_CUT_COPPER_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
			}
		}

		// broken tank: 2x2 inside, shell x/z 1..4, floor y = 1, bed y = 2, roof y = 4
		for (int x = 1; x <= 4; x++) for (int z = 1; z <= 4; z++) for (int y = 1; y <= 4; y++) {
			boolean ex = x == 1 || x == 4, ez = z == 1 || z == 4, ey = y == 1 || y == 4;
			int edges = (ex ? 1 : 0) + (ez ? 1 : 0) + (ey ? 1 : 0);
			if (edges == 0) {
				c.set(x, y, z, y == 2 && (x + z) % 2 == 0 ? Blocks.SAND.getDefaultState() : c.empty(x, y, z));
				continue;
			}
			if (x == 4 && z == 2 && y == 2) {
				if (controller) c.set(x, y, z, ModAutomation.TANK.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.EAST));
				else c.clear(x, y, z);
				continue;
			}
			float keep = y == 4 ? 0.35f : edges >= 2 ? 0.8f : 0.55f;
			if (c.noise(x, y, z, 7) > keep) { c.clear(x, y, z); continue; }
			c.set(x, y, z, (edges >= 2 ? ModAutomation.TANK_FRAME : ModAutomation.TANK_GLASS).getDefaultState());
		}

		// broken nursery: a 2x2x2 cube at x 9..10, z 1..2, floors below and frames on top
		for (int i = 0; i < 8; i++) {
			int x = 9 + (i & 1), y = 1 + (i >> 1 & 1), z = 1 + (i >> 2 & 1);
			boolean top = y == 2;
			Block block = !top ? (x == 9 ? ModAutomation.NURSERY_DRY : ModAutomation.NURSERY_WET)
				: i == 3 ? (nurseryController ? ModAutomation.NURSERY_CONTROLLER : null) : ModAutomation.NURSERY_FRAME;
			if (block == null || c.noise(x, y, z, 8) > (top ? 0.55f : 0.85f)) c.clear(x, y, z);
			else c.set(x, y, z, block.getDefaultState());
		}

		// tubes: tank controller -> nursery along y = 2, nursery -> incubator along the floor
		// each run is snapped in one place (sometimes two)
		int gapA = 5 + r.nextInt(4), gapB = 3 + r.nextInt(4), gapC = r.nextFloat() < 0.4f ? 3 + r.nextInt(4) : -1;
		for (int x = 5; x <= 8; x++) if (x != gapA) c.set(x, 2, 2, ModAutomation.SMALL_TUBE.getDefaultState());
		for (int z = 3; z <= 6; z++) if (z != gapB && z != gapC) c.set(10, 1, z, ModAutomation.SMALL_TUBE.getDefaultState());
		if (incubator) c.set(10, 1, 7, ModBlocks.INCUBATOR.getDefaultState());
		else c.set(10, 1, 7, Blocks.SMOOTH_STONE_SLAB.getDefaultState());

		// the bench along the back wall: a brewing stand (where the potions were made) and the chest
		if (stand) c.set(4, 1, 9, Blocks.BREWING_STAND.getDefaultState());
		c.set(5, 1, 9, Blocks.SMOOTH_STONE_SLAB.getDefaultState());
		c.chest(2, 1, 9, Direction.NORTH, LAB_CHEST_LOOT);

		// silt drifted in, with finds buried in it
		for (int x = 1; x < w - 1; x++) for (int z = 5; z < d - 1; z++) {
			if (c.get(x, 1, z).getBlock() == Blocks.WATER && c.noise(x, 1, z, 10) < 0.3f) {
				c.set(x, 1, z, (c.noise(x, 1, z, 11) < 0.5f ? Blocks.SAND : Blocks.GRAVEL).getDefaultState());
			} else if (c.get(x, 1, z).getBlock() == Blocks.WATER && c.noise(x, 1, z, 12) < 0.15f) {
				c.set(x, 1, z, Blocks.SEAGRASS.getDefaultState());
			}
		}
		int[][] finds = {{2, 7}, {5, 7}, {7, 5}, {8, 8}, {11, 9}, {6, 9}};
		int placed = 0;
		for (int[] f : finds) {
			if (placed >= 4 || r.nextFloat() < 0.35f) continue;
			c.brushable(f[0], 1, f[1], r.nextBoolean() ? Blocks.SUSPICIOUS_SAND : Blocks.SUSPICIOUS_GRAVEL, LAB_DIG_LOOT);
			placed++;
		}
	}

	// ---- tide gate ruins -----------------------------------------------------------------------------------------

	/**
	 * A wrecked tide gate portal between two stone pillars under a fallen arch: the 4x4 frame ring (see
	 * {@link org.devines.cheloniculture.automation.TidePortal}) with some frames gone and only a few pearls left, so it
	 * never opens by itself but can be restored (the chest and the finds hold spare frames and pearls). A broken large
	 * tube leads up to it from behind. The beach version is the same, silted up: only the pillar tops show.
	 */
	private void tideGate(Canvas c, boolean buried) {
		Random r = Random.create(seed);
		int w = kind.width, d = kind.depth;
		int sink = buried ? 5 : 0; // the beach version's floor sits this far under the sand, the whole ring below the surface
		int ground = 0; // local y of the beach surface: the buried version is filled with sand up to here
		Block dig = buried ? Blocks.SUSPICIOUS_SAND : Blocks.SUSPICIOUS_GRAVEL;
		int fy = -sink, gy = fy + 1; // floor, and the opening's bottom row

		for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
			c.foundation(x, fy, z, Blocks.STONE_BRICKS.getDefaultState());
			if (!buried && (x == 0 || x == w - 1) && z != d - 1 && c.noise(x, 0, z, 13) < 0.3f) continue; // the chest's row stays
			c.set(x, fy, z, stoneBrick(c, x, fy, z));
			for (int y = fy + 1; y <= 7; y++) {
				if (y <= ground) c.set(x, y, z, Blocks.SAND.getDefaultState());
				else c.clear(x, y, z);
			}
		}
		// pillars either side of the ring, the arch over it mostly fallen
		for (int px : new int[] {1, 6}) {
			int top = (buried ? 2 : gy + 4) - (c.noise(px, 0, 2, 14) < 0.4f ? 1 : 0);
			for (int y = gy; y <= top; y++) c.set(px, y, 2, stoneBrick(c, px, y, 2));
			if (!buried && c.noise(px, 1, 2, 15) < 0.5f) c.set(px, top + 1, 2, Blocks.STONE_BRICK_SLAB.getDefaultState());
		}
		if (!buried) for (int x = 2; x <= 5; x++) if (c.noise(x, 5, 2, 16) < 0.4f) c.set(x, gy + 4, 2, Blocks.STONE_BRICK_SLAB.getDefaultState().with(SlabBlock.TYPE, SlabType.TOP));
		// rubble from the arch
		for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
			int y = Math.max(gy, ground + 1);
			if (c.get(x, y, z).isAir() || c.get(x, y, z).isOf(Blocks.WATER)) {
				if (z != 2 && c.noise(x, y, z, 17) < 0.12f) c.set(x, y, z, Blocks.COBBLESTONE.getDefaultState());
				else if (!buried && z != 2 && c.noise(x, y, z, 18) < 0.2f) c.set(x, y, z, Blocks.SEAGRASS.getDefaultState());
			}
		}

		// the ring: standing on the floor, opening x 3..4, rows gy+1..gy+2, along local x; frames below, above and either
		// side, dark prismarine in the corners
		int[][] ring = gateRing(fy);
		boolean[] kept = new boolean[ring.length];
		int keptCount = 0;
		for (int i = 0; i < ring.length; i++) if (kept[i] = c.noise(ring[i][0], ring[i][1], 2, 23) < 0.7f) keptCount++;
		if (keptCount == ring.length) kept[r.nextInt(ring.length)] = false; // never whole: it must not open by itself
		// the sockets face out of the gate (along z); the frame's axis property does not turn with the structure
		BlockState frame = org.devines.cheloniculture.automation.ModAutomation.TIDE_FRAME.getDefaultState()
			.with(org.devines.cheloniculture.automation.TideFrameBlock.AXIS, c.axis(net.minecraft.util.math.Direction.Axis.Z));
		for (int i = 0; i < ring.length; i++) {
			int x = ring[i][0], y = ring[i][1];
			if (kept[i]) c.set(x, y, 2, frame.with(org.devines.cheloniculture.automation.TideFrameBlock.PEARLED, c.noise(x, y, 2, 24) < 0.3f));
			else if (!buried || y > ground) c.clear(x, y, 2);
		}
		for (int x : new int[] {2, 5}) for (int y : new int[] {gy, gy + 3}) {
			if (c.noise(x, y, 2, 25) < 0.75f) c.set(x, y, 2, Blocks.DARK_PRISMARINE.getDefaultState());
			else if (!buried || y > ground) c.clear(x, y, 2);
		}
		// the opening: water under the sea, silted sand on the beach (the column fill already put it there)
		for (int x = 3; x <= 4; x++) for (int y = gy + 1; y <= gy + 2; y++) if (!buried) c.clear(x, y, 2);

		// the large tube that fed it, from behind
		for (int z = 3; z <= 4; z++) if (c.noise(3, gy, z, 19) < 0.7f) c.set(3, gy, z, ModAutomation.LARGE_TUBE.getDefaultState());
		c.chest(r.nextBoolean() ? 0 : 7, gy, 4, Direction.NORTH, GATE_CHEST_LOOT);
		c.brushable(1, gy, 0, dig, GATE_DIG_LOOT);
		if (r.nextBoolean()) c.brushable(6, gy, 4, dig, GATE_DIG_LOOT);
		if (buried) c.brushable(5, gy, 3, dig, GATE_DIG_LOOT);
	}

	private static BlockState stoneBrick(Canvas c, int x, int y, int z) {
		float n = c.noise(x, y, z, 20);
		return (n < 0.4f ? Blocks.MOSSY_STONE_BRICKS : n < 0.65f ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).getDefaultState();
	}

	/** The low corner of its ground layer. */
	public BlockPos origin() { return origin; }

	/** Where a local position of this piece is in the world. */
	public BlockPos worldPos(int x, int y, int z) {
		int w = kind.width, d = kind.depth;
		return switch (rotation) {
			case NONE -> origin.add(x, y, z);
			case CLOCKWISE_90 -> origin.add(d - 1 - z, y, x);
			case CLOCKWISE_180 -> origin.add(w - 1 - x, y, d - 1 - z);
			case COUNTERCLOCKWISE_90 -> origin.add(z, y, w - 1 - x);
		};
	}

	/** The tide gate ring's eight frame positions (local x, y; all at z = 2), standing on a floor at {@code fy}. */
	public static int[][] gateRing(int fy) {
		int gy = fy + 1; // the bottom row; the opening is the two rows above it
		return new int[][] {{3, gy}, {4, gy}, {3, gy + 3}, {4, gy + 3}, {2, gy + 1}, {2, gy + 2}, {5, gy + 1}, {5, gy + 2}};
	}

		/** Pseudo-random 0..1 for a local position, the same in every chunk that sees it. */
	float noise(int x, int y, int z, int salt) {
		long h = seed ^ x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L ^ salt * 0xD6E8FEB86659FD93L;
		h ^= h >>> 33; h *= 0xff51afd7ed558ccdL; h ^= h >>> 33; h *= 0xc4ceb9fe1a85ec53L; h ^= h >>> 33;
		return (h >>> 40) / (float) (1 << 24);
	}

	/** Writes in local coordinates, only inside the chunk being generated. */
	final class Canvas {
		final StructureWorldAccess world;
		final BlockBox chunkBox;
		final int seaLevel;
		final List<BlockPos> tubes = new ArrayList<>();

		Canvas(StructureWorldAccess world, BlockBox chunkBox, int seaLevel) {
			this.world = world;
			this.chunkBox = chunkBox;
			this.seaLevel = seaLevel;
		}

		BlockPos at(int x, int y, int z) { return worldPos(x, y, z); }

		float noise(int x, int y, int z, int salt) { return RuinPiece.this.noise(x, y, z, salt); }

		/** A local horizontal axis as it lies in the world (blocks with an axis property don't turn it themselves). */
		net.minecraft.util.math.Direction.Axis axis(net.minecraft.util.math.Direction.Axis local) {
			boolean turned = rotation == BlockRotation.CLOCKWISE_90 || rotation == BlockRotation.COUNTERCLOCKWISE_90;
			if (!turned || local == net.minecraft.util.math.Direction.Axis.Y) return local;
			return local == net.minecraft.util.math.Direction.Axis.X ? net.minecraft.util.math.Direction.Axis.Z : net.minecraft.util.math.Direction.Axis.X;
		}

		BlockState get(int x, int y, int z) { return world.getBlockState(at(x, y, z)); }

		boolean underwater(int x, int y, int z) { return kind.underwater && at(x, y, z).getY() < seaLevel; }

		/** What an emptied space holds: water under the sea, air above it. */
		BlockState empty(int x, int y, int z) {
			return underwater(x, y, z) ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState();
		}

		void clear(int x, int y, int z) { set(x, y, z, empty(x, y, z)); }

		void set(int x, int y, int z, BlockState state) {
			BlockPos p = at(x, y, z);
			if (!chunkBox.contains(p)) return;
			if (state.contains(Properties.WATERLOGGED)) state = state.with(Properties.WATERLOGGED, underwater(x, y, z));
			if (state.getBlock() instanceof TubeBlock) state = state.with(TubeBlock.FILLED, underwater(x, y, z)); // flooded inside too
			world.setBlockState(p, state.rotate(rotation), Block.NOTIFY_LISTENERS);
			if (state.getBlock() instanceof TubeBlock) tubes.add(p);
		}

		/** Fills the column under local (x, y, z) down to solid ground (at most {@link #BELOW} blocks). */
		void foundation(int x, int y, int z, BlockState state) {
			for (int dy = 1; dy <= BELOW; dy++) {
				BlockPos p = at(x, y - dy, z);
				if (!chunkBox.contains(p)) return;
				BlockState s = world.getBlockState(p);
				if (!s.isAir() && !s.isLiquid() && !s.isReplaceable()) return;
				world.setBlockState(p, state, Block.NOTIFY_LISTENERS);
			}
		}

		void foundation(int x, int z, BlockState state) { foundation(x, 0, z, state); }

		/** Suspicious sand or gravel with a loot table, on something solid so it can't fall. */
		void brushable(int x, int y, int z, Block block, RegistryKey<LootTable> loot) { brushable(x, y, z, block, loot, Blocks.SANDSTONE); }

		void brushable(int x, int y, int z, Block block, RegistryKey<LootTable> loot, Block support) {
			BlockPos p = at(x, y, z);
			if (!chunkBox.contains(p)) return;
			BlockState below = world.getBlockState(p.down());
			if (below.isAir() || below.isLiquid() || below.isReplaceable()) world.setBlockState(p.down(), support.getDefaultState(), Block.NOTIFY_LISTENERS);
			find(x, y, z, block, loot);
		}

		/** A suspicious block with a loot table; {@link #brushable} for the kinds that fall. */
		void find(int x, int y, int z, Block block, RegistryKey<LootTable> loot) {
			BlockPos p = at(x, y, z);
			if (!chunkBox.contains(p)) return;
			world.setBlockState(p, block.getDefaultState(), Block.NOTIFY_LISTENERS);
			if (world.getBlockEntity(p) instanceof BrushableBlockEntity b) b.setLootTable(loot, (long) (noise(x, y, z, 21) * Long.MAX_VALUE));
		}

		void chest(int x, int y, int z, Direction facing, RegistryKey<LootTable> loot) {
			BlockPos p = at(x, y, z);
			if (!chunkBox.contains(p)) return;
			world.setBlockState(p, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, rotation.rotate(facing))
				.with(ChestBlock.WATERLOGGED, underwater(x, y, z)), Block.NOTIFY_LISTENERS);
			if (world.getBlockEntity(p) instanceof LootableContainerBlockEntity chest) chest.setLootTable(loot, (long) (noise(x, y, z, 22) * Long.MAX_VALUE));
		}

		/** Tubes are placed without neighbor updates, so join them to whatever ended up next to them. */
		void connectTubes() {
			for (BlockPos p : tubes) {
				BlockState s = world.getBlockState(p);
				if (s.getBlock() instanceof TubeBlock tube) world.setBlockState(p, tube.connected(world, p), Block.NOTIFY_LISTENERS);
			}
		}
	}
}
