package org.devines.paratech.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.block.enums.Orientation;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.storage.StorageBlock;
import org.devines.paratech.tube.TubeBlock;
import org.devines.paratech.tube.TubeEnd;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The micro-factory, as a function of position: a sealed room with one iron door, y = 0 its floor, z into it. On the right the
 * line runs from a barrel through two crafters to the processing experiment; on the left stands the stock, with a tube
 * overhead from the catalog to the second crafter. Nothing runs: no tube takes anything out.
 */
public final class MicroFactoryLayout {
	/** The walls, and the roof. In front of the door (z = -1) one more row is kept clear. */
	public static final int WIDE = 5, Z1 = 16, ROOF = 5;
	public static final BlockPos DOOR = new BlockPos(0, 1, 0), EXPERIMENT = new BlockPos(2, 2, 12), CATALOG = new BlockPos(-3, 2, 9);
	public static final List<BlockPos> BARRELS = List.of(new BlockPos(2, 2, 3), new BlockPos(-3, 1, 5), new BlockPos(-3, 1, 12));
	private static final BlockPos SLOT = new BlockPos(-3, 1, 14);
	/** The crafters on the line. */
	private static final int[] STATIONS = {6, 9};

	private static final BlockState AIR = Blocks.AIR.getDefaultState(), COPPER = Blocks.WAXED_WEATHERED_CUT_COPPER.getDefaultState(), BRICKS = Blocks.STONE_BRICKS.getDefaultState(),
		LAMP = Blocks.WAXED_WEATHERED_COPPER_BULB.getDefaultState().with(Properties.LIT, true);

	/** The block at a spot, not turned yet; null to leave what is there. */
	@Nullable
	public static BlockState at(int x, int y, int z) {
		if (Math.abs(x) > WIDE || y < 0 || y > ROOF || z < -1 || z > Z1) return null;
		if (z == -1) return Math.abs(x) > 1 || y > 2 ? null : y == 0 ? Blocks.POLISHED_DEEPSLATE.getDefaultState() : x == 1 && y == 2 ? button(Direction.NORTH) : AIR;
		if (y == 0) return x == 0 || x == -1 ? Blocks.POLISHED_ANDESITE.getDefaultState() : Math.abs(x) == WIDE || z == 0 || z == Z1 ? Blocks.POLISHED_DEEPSLATE.getDefaultState() : Blocks.SMOOTH_STONE.getDefaultState();
		if (y == ROOF) return Math.abs(x) == 2 && z % 3 == 2 ? LAMP : Blocks.SMOOTH_STONE.getDefaultState();
		if (Math.abs(x) == WIDE || z == 0 || z == Z1) {
			if (x == 0 && z == 0 && y <= 2) return Blocks.IRON_DOOR.getDefaultState().with(DoorBlock.FACING, Direction.SOUTH).with(DoorBlock.HALF, y == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
			return y == ROOF - 1 || (Math.abs(x) == WIDE ? z % 4 == 0 : Math.abs(x) == 2) ? COPPER : y == 1 ? Blocks.POLISHED_DEEPSLATE.getDefaultState() : BRICKS;
		}
		return inside(x, y, z);
	}

	private static BlockState inside(int x, int y, int z) {
		BlockPos at = new BlockPos(x, y, z);
		if (at.equals(EXPERIMENT)) return ModBlocks.PROCESSING_EXPERIMENT.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.WEST);
		if (at.equals(CATALOG)) return ModBlocks.CATALOG_CONTAINER.getDefaultState();
		if (BARRELS.contains(at)) return ModBlocks.BARREL_CONTAINER.getDefaultState();
		if (at.equals(SLOT)) return ModBlocks.SLOT_CONTAINER.getDefaultState();
		if (x == 1 && y == 2 && z == 1) return button(Direction.SOUTH);
		if (x == 2 && z >= 3 && z <= 12) { // the line, on its bench
			boolean station = z == STATIONS[0] || z == STATIONS[1];
			if (y == 1) return station || z == 3 || z == 12 ? COPPER : Blocks.POLISHED_ANDESITE.getDefaultState();
			if (y == 2) return station ? Blocks.CRAFTER.getDefaultState().with(Properties.ORIENTATION, Orientation.WEST_UP) : ModBlocks.ITEM_TUBE.getDefaultState();
		}
		if (z == CATALOG.getZ()) { // up from the catalog, across, and down
			if (x == CATALOG.getX() && y == 1) return COPPER;
			if (y == 4 && x >= CATALOG.getX() && x <= 2 || y == 3 && (x == CATALOG.getX() || x == 2)) return ModBlocks.OPAQUE_ITEM_TUBE.getDefaultState();
		}
		return y == ROOF - 1 && (x == -4 && z == 1 || x == 4 && z == Z1 - 1) ? Blocks.COBWEB.getDefaultState() : AIR;
	}

	private static BlockState button(Direction facing) { return Blocks.STONE_BUTTON.getDefaultState().with(ButtonBlock.FACING, facing); }

	/** The block at a spot in a turned factory. Tubes are joined up here, since worldgen doesn't tell them of their neighbors. */
	@Nullable
	public static BlockState at(BlockPos p, BlockRotation rotation) {
		BlockState state = at(p.getX(), p.getY(), p.getZ());
		if (state == null) return null;
		if (!(state.getBlock() instanceof TubeBlock)) return state.rotate(rotation);
		for (Direction d : Direction.values()) {
			BlockPos n = p.offset(d);
			BlockState next = at(n.getX(), n.getY(), n.getZ());
			state = state.with(TubeBlock.ENDS.get(rotation.rotate(d)), next == null ? TubeEnd.NONE : next.getBlock() instanceof TubeBlock ? TubeEnd.TUBE : holdsItems(next.getBlock()) ? TubeEnd.INSERT : TubeEnd.NONE);
		}
		return state;
	}

	private static boolean holdsItems(Block block) { return block instanceof StorageBlock || block == Blocks.CRAFTER || block == ModBlocks.PROCESSING_EXPERIMENT; }

	// ---- what the containers hold --------------------------------------------------------------------------------------

	/** Everything that can be in the catalog, with the least and most of it: parts anyone who gets this far can make. No scrantonum. */
	private static final Object[][] STOCK = {
		{ModItems.CARBON_STEEL_COG, 2, 6}, {ModItems.CARBON_STEEL_INGOT, 4, 12}, {ModItems.ELECTRONUM_INGOT, 2, 8}, {ModItems.COPPER_COIL, 1, 4}, {ModItems.GOLD_COIL, 1, 3}, {ModItems.IRON_GEARBOX, 1, 2},
		{Items.REDSTONE, 8, 32}, {Items.COAL, 8, 32}, {Items.GLASS, 8, 24}, {Items.GOLD_INGOT, 2, 8}, {ModBlocks.ITEM_TUBE, 8, 24}, {ModItems.TUBE_FILTER, 1, 3}, {Items.STICK, 8, 32}, {Items.LAPIS_LAZULI, 4, 16}};

	/** What a container holds, an entry each; {@code count} may be over a stack. The same seed always gives the same. */
	public static List<Stock> contents(BlockPos p, long seed) {
		Random random = Random.create(seed ^ p.asLong() * 0x9E3779B97F4A7C15L);
		List<Stock> all = new ArrayList<>();
		if (p.equals(BARRELS.get(0))) all.add(new Stock(Items.IRON_INGOT, random.nextBetween(24, 64)));
		else if (p.equals(BARRELS.get(1))) all.add(new Stock(ModItems.IRON_COG, random.nextBetween(16, 40)));
		else if (p.equals(BARRELS.get(2))) all.add(new Stock(Items.COPPER_INGOT, random.nextBetween(48, 128)));
		else if (p.equals(SLOT)) all.add(new Stock(Items.COBBLESTONE, random.nextBetween(16, 64)));
		else if (p.equals(CATALOG)) for (Object[] s : STOCK)
			if (random.nextInt(4) > 0) all.add(new Stock(((net.minecraft.item.ItemConvertible) s[0]).asItem(), random.nextBetween((int) s[1], (int) s[2])));
		return all;
	}

	public record Stock(Item item, int count) {}

	private MicroFactoryLayout() {}
}
