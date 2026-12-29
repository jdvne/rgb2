package org.devines.paratech.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.ConnectingBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Tuning;
import org.devines.paratech.machine.CrafterBlockEntity;
import org.devines.paratech.machine.FacingPoweredBlock;
import org.devines.paratech.power.ElectronumWire;
import org.devines.paratech.power.ElectronumWireBlock;
import org.devines.paratech.storage.StorageBlock;
import org.devines.paratech.tube.TubeBlock;
import org.devines.paratech.tube.TubeEnd;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The micro-factory, as a function of position: a sealed room with one iron door, y = 0 its floor, z into it. On the left stands
 * the stock. On the right the line runs through two crafting machines, each fed by a tube overhead from the stock, to the
 * processing experiment: iron nuggets into ingots, ingots into cogs. Electronum wire behind it joins the machines and a battery bank, and ends at
 * an empty stand where the generator was. Nothing holds power, and nothing moves: the first machine is as full as its tube can make it.
 */
public final class MicroFactoryLayout {
	/** The walls, and the roof. In front of the door (z = -1) one more row is kept clear. */
	public static final int WIDE = 5, Z1 = 16, ROOF = 5;
	public static final BlockPos DOOR = new BlockPos(0, 1, 0), EXPERIMENT = new BlockPos(2, 2, 12);
	/** The crafting machines, in the order things go through them. */
	public static final BlockPos INGOTS = new BlockPos(2, 2, 4), COGS = new BlockPos(2, 2, 8);
	/** The bank, under the wire, and the spot on the stand where a generator powers it all. */
	public static final BlockPos BANK = new BlockPos(2, 1, 14), GENERATOR = new BlockPos(0, 2, 14);
	/** What feeds the two machines, each straight across from its own. */
	public static final BlockPos NUGGETS = new BlockPos(-3, 2, INGOTS.getZ()), CATALOG = new BlockPos(-3, 2, COGS.getZ());
	public static final List<BlockPos> BARRELS = List.of(NUGGETS, new BlockPos(-3, 1, 6), new BlockPos(-3, 1, 12));
	private static final BlockPos SLOT = new BlockPos(-3, 1, 14);

	private static final BlockState AIR = Blocks.AIR.getDefaultState(), COPPER = Blocks.WAXED_WEATHERED_CUT_COPPER.getDefaultState(), BRICKS = Blocks.STONE_BRICKS.getDefaultState(),
		STAND = Blocks.WAXED_WEATHERED_CHISELED_COPPER.getDefaultState(),
		LAMP = Blocks.WAXED_WEATHERED_COPPER_BULB.getDefaultState().with(Properties.LIT, true);

	/** The block at a spot, not turned yet; null to leave what is there. */
	@Nullable
	public static BlockState at(int x, int y, int z) {
		if (Math.abs(x) > WIDE || y < 0 || y > ROOF || z < -1 || z > Z1) return null;
		if (z == -1) return Math.abs(x) > 1 || y > 2 ? null : y == 0 ? Blocks.POLISHED_DEEPSLATE.getDefaultState() : x == 1 && y == 2 ? button(Direction.NORTH) : AIR;
		if (y == 0) return x == 0 || x == -1 ? Blocks.POLISHED_ANDESITE.getDefaultState() : Math.abs(x) == WIDE || z == 0 || z == Z1 ? Blocks.POLISHED_DEEPSLATE.getDefaultState() : Blocks.SMOOTH_STONE.getDefaultState();
		if (y == ROOF && x == GENERATOR.getX() && z == GENERATOR.getZ()) return LAMP.with(Properties.LIT, false);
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
		if (at.equals(BANK)) return ModBlocks.ELECTRONUM_BATTERY_BANK.getDefaultState();
		if (at.equals(GENERATOR.down())) return STAND;
		if (x == 2 && z >= INGOTS.getZ() && z <= EXPERIMENT.getZ()) { // the line, on its bench
			boolean machine = at.withY(2).equals(INGOTS) || at.withY(2).equals(COGS);
			if (y == 1) return machine || z == EXPERIMENT.getZ() ? COPPER : Blocks.POLISHED_ANDESITE.getDefaultState();
			if (y == 2) return machine ? ModBlocks.CRAFTING_MACHINE.getDefaultState().with(FacingPoweredBlock.FACING, Direction.WEST) : ModBlocks.ITEM_TUBE.getDefaultState();
		}
		if (x == 3 && z >= INGOTS.getZ() && z <= BANK.getZ() && y == 1) return Blocks.POLISHED_ANDESITE.getDefaultState();
		if (y == 2 && (x == 3 && z >= INGOTS.getZ() && z <= BANK.getZ() || z == BANK.getZ() && x > GENERATOR.getX() && x < 3)) return ModBlocks.ELECTRONUM_WIRE.getDefaultState();
		if (z == CATALOG.getZ() || z == NUGGETS.getZ()) { // up from the stock, across, and down
			if (x == CATALOG.getX() && y == 1) return COPPER;
			if (y == 4 && x >= CATALOG.getX() && x <= 2 || y == 3 && (x == CATALOG.getX() || x == 2)) return ModBlocks.OPAQUE_ITEM_TUBE.getDefaultState();
		}
		return y == ROOF - 1 && (x == -4 && z == 1 || x == 4 && z == Z1 - 1) ? Blocks.COBWEB.getDefaultState() : AIR;
	}

	private static BlockState button(Direction facing) { return Blocks.STONE_BUTTON.getDefaultState().with(ButtonBlock.FACING, facing); }

	/** The block at a spot in a turned factory. Tubes and wires are joined up here, since worldgen doesn't tell them of their neighbors. */
	@Nullable
	public static BlockState at(BlockPos p, BlockRotation rotation) {
		BlockState state = at(p.getX(), p.getY(), p.getZ());
		if (state == null) return null;
		boolean tube = state.getBlock() instanceof TubeBlock;
		if (!tube && !(state.getBlock() instanceof ElectronumWireBlock)) return state.rotate(rotation);
		for (Direction d : Direction.values()) {
			BlockPos n = p.offset(d);
			BlockState next = at(n.getX(), n.getY(), n.getZ());
			state = tube ? state.with(TubeBlock.ENDS.get(rotation.rotate(d)), next == null ? TubeEnd.NONE : end(next.getBlock(), d))
				: state.with(ConnectingBlock.FACING_PROPERTIES.get(rotation.rotate(d)), next != null && ElectronumWire.joins(next));
		}
		return state;
	}

	/** Tubes take from the stock and out of the far side of each crafting machine, and put into everything else. */
	private static TubeEnd end(Block next, Direction toward) {
		if (next instanceof TubeBlock) return TubeEnd.TUBE;
		if (next instanceof StorageBlock) return TubeEnd.EXTRACT;
		if (next == ModBlocks.CRAFTING_MACHINE) return toward == Direction.NORTH ? TubeEnd.EXTRACT : TubeEnd.INSERT;
		return next == ModBlocks.PROCESSING_EXPERIMENT ? TubeEnd.INSERT : TubeEnd.NONE;
	}

	// ---- what the containers hold --------------------------------------------------------------------------------------

	/**
	 * Everything that can be in the catalog, with the least and most of it: parts anyone who gets this far can make, and rarely (last) a scrantonum ingot. No iron
	 * ingots: the tube would take them to the second machine at once.
	 */
	private static final Object[][] STOCK = {
		{ModItems.CARBON_STEEL_COG, 2, 6}, {ModItems.CARBON_STEEL_INGOT, 4, 12}, {ModItems.ELECTRONUM_INGOT, 2, 8}, {ModItems.COPPER_COIL, 1, 4}, {ModItems.GOLD_COIL, 1, 3}, {ModItems.IRON_GEARBOX, 1, 2},
		{Items.REDSTONE, 8, 32}, {Items.COAL, 8, 32}, {Items.GLASS, 8, 24}, {Items.GOLD_INGOT, 2, 8}, {ModBlocks.ITEM_TUBE, 8, 24}, {ModItems.TUBE_FILTER, 1, 3}, {Items.STICK, 8, 32}, {Items.LAPIS_LAZULI, 4, 16}};

	/** What a container holds, an entry each; {@code count} may be over a stack. The same seed always gives the same. */
	public static List<Stock> contents(BlockPos p, long seed) {
		Random random = Random.create(seed ^ p.asLong() * 0x9E3779B97F4A7C15L);
		List<Stock> all = new ArrayList<>();
		if (p.equals(BARRELS.get(0))) all.add(new Stock(Items.IRON_NUGGET, random.nextBetween(64, 192)));
		else if (p.equals(BARRELS.get(1))) all.add(new Stock(ModItems.IRON_COG, random.nextBetween(16, 40)));
		else if (p.equals(BARRELS.get(2))) all.add(new Stock(Items.COPPER_INGOT, random.nextBetween(48, 128)));
		else if (p.equals(SLOT)) all.add(new Stock(Items.COBBLESTONE, random.nextBetween(16, 64)));
		else if (p.equals(CATALOG)) {
			for (Object[] s : STOCK) if (random.nextInt(4) > 0) all.add(new Stock(((net.minecraft.item.ItemConvertible) s[0]).asItem(), random.nextBetween((int) s[1], (int) s[2])));
			if (random.nextFloat() < Tuning.FACTORY_SCRANTONUM_CHANCE) all.add(new Stock(ModItems.SCRANTONUM_INGOT, 1));
		}
		return all;
	}

	/** Set a crafting machine's pattern. The first is full of nuggets, so that its tube has nothing left to do; the second waits for its ingots. */
	public static void fit(CrafterBlockEntity machine, BlockPos p) {
		if (p.equals(INGOTS)) for (int cell = 0; cell < 9; cell++) {
			machine.setPattern(cell, new ItemStack(Items.IRON_NUGGET));
			machine.setStack(cell, new ItemStack(Items.IRON_NUGGET, 64));
		}
		if (p.equals(COGS)) for (int cell = 1; cell < 9; cell += 2) machine.setPattern(cell, new ItemStack(Items.IRON_INGOT)); // as a cog is laid out
	}

	public record Stock(Item item, int count) {}

	private MicroFactoryLayout() {}
}
