package org.devines.paratech.command;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModComponents;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.machine.CrafterBlockEntity;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.devines.paratech.storage.StorageBlockEntity;
import org.devines.paratech.tube.TubeBlock;
import org.devines.paratech.tube.TubeBlockEntity;
import org.devines.paratech.tube.TubeEnd;
import org.devines.paratech.world.BuiltPiece;
import org.devines.paratech.world.BuiltStructure;
import org.devines.paratech.world.SmallDroneFeature;
import org.devines.paratech.world.StaircaseLayout;

import java.util.List;

/** Working setups shared by {@code /paratech rig}, the tutorials and the self test. The player stands at (0, 0, 0) looking forward. */
public final class Rigs {
	public static final List<String> NAMES = List.of("alloy", "table", "data", "power", "spawner", "crafting", "machine", "storage", "tubes", "drones", "staircase");

	/** Grid cells of the Perpetual Motion Generator 1 recipe (then its corners), and of the spawner generator's. */
	private static final String MOTION = "kEkE EkEkW  W", SPAWNER = "#T#TST#T#EEEE";

	/** Build one; returns what to hand the player. */
	public static List<ItemStack> build(Rig rig, String name) {
		switch (name) {
			case "alloy" -> {
				rig.clear(1, 6, -3, 3, 4);
				rig.machine(4, 0, 0, ModBlocks.ALLOY_FURNACE, 0, stack(Items.COPPER_INGOT, 8), stack(Items.IRON_INGOT, 8), stack(Items.GOLD_INGOT, 8), stack(Items.LAVA_BUCKET, 1));
				return List.of(stack(Items.LAVA_BUCKET, 1), stack(Items.IRON_INGOT, 16), stack(Items.COAL, 16), stack(Items.OBSIDIAN, 8), stack(Items.LAPIS_LAZULI, 8),
					stack(Items.REDSTONE, 8), stack(ModItems.SCRANTONUM_INGOT, 4), stack(Items.NETHERITE_INGOT, 4), stack(Items.COPPER_INGOT, 8), stack(Items.GOLD_INGOT, 8));
			}
			case "table" -> {
				rig.clear(1, 6, -3, 3, 4);
				ReconstitutionTableBlockEntity table = (ReconstitutionTableBlockEntity) rig.machine(4, 0, 0, ModBlocks.RECONSTITUTION_TABLE, 0);
				for (int i = 0; i < ReconstitutionTableBlockEntity.CELLS; i++) table.setStack(i, ingredient(MOTION.charAt(i), 1));
				table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, ModItems.tool(AnomalyData.PERPETUAL_MOTION_1));
				return List.of(stack(Items.IRON_BARS, 4), stack(ModItems.CARBON_STEEL_INGOT, 4), stack(ModItems.SCRANTONUM_INGOT, 1), stack(ModItems.ELECTRONUM_INGOT, 4), ModItems.tool(AnomalyData.FORMATION_1));
			}
			case "data" -> {   // left to right: flowing water, a spawner, a loop block, a perpetual motion generator
				rig.clear(1, 9, -7, 7, 4);
				rig.fill(5, 5, -6, -4, 0, 0, Blocks.STONE); // a short channel
				rig.fill(7, 7, -6, -4, 0, 0, Blocks.STONE);
				rig.set(6, -7, 0, Blocks.STONE);
				rig.set(6, -3, 0, Blocks.STONE);
				rig.set(6, -6, 0, Blocks.WATER);
				for (int i = 1; i <= 2; i++) rig.world.setBlockState(rig.at(6, -6 + i, 0), net.minecraft.fluid.Fluids.WATER.getFlowing(8 - i, false).getBlockState(), Block.NOTIFY_LISTENERS);
				spawner(rig, 6, -1);
				rig.set(6, 2, 0, ModBlocks.SPATIAL_LOOP);
				rig.set(6, 5, 0, ModBlocks.PERPETUAL_MOTION_GENERATOR_1);
				return List.of(stack(ModItems.ANOMALOUS_DATA_TOOL, 1), stack(ModItems.ANOMALOUS_DATA_TOOL, 1));
			}
			case "power" -> {   // generator beside a bank, a full battery to drain and an empty one to charge
				rig.clear(1, 6, -3, 3, 4);
				rig.set(4, -1, 0, ModBlocks.PERPETUAL_MOTION_GENERATOR_1);
				rig.machine(4, 0, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, 0, stack(ModItems.ELECTRONUM_BATTERY, 1), battery());
				return List.of(battery(), stack(ModItems.ELECTRONUM_BATTERY, 1), stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_1, 4), stack(ModBlocks.ELECTRONUM_BATTERY_BANK, 2));
			}
			case "spawner" -> {   // a spawner with a row of four beside it running into a bank; the fifth block is out of the spawner's space
				rig.clear(1, 10, -3, 7, 4);
				spawner(rig, 5, 0);
				for (int r = 1; r <= 5; r++) rig.set(6, r, 0, ModBlocks.SPAWNER_GENERATOR);
				rig.machine(6, 6, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, 0);
				return List.of(stack(ModBlocks.SPAWNER_GENERATOR, 16), stack(ModBlocks.ELECTRONUM_BATTERY_BANK, 2));
			}
			case "crafting" -> {   // chest of planks -> tube -> crafting machine (sticks) -> tube -> chest, run by a charged bank
				rig.clear(1, 6, -4, 4, 4);
				chest(rig, 4, -3, stack(Items.OAK_PLANKS, 64));
				rig.set(4, -1, 0, ModBlocks.CRAFTING_MACHINE);
				CrafterBlockEntity m = rig.be(4, -1, 0, CrafterBlockEntity.class);
				m.setPattern(0, stack(Items.OAK_PLANKS, 1));
				m.setPattern(3, stack(Items.OAK_PLANKS, 1));
				rig.machine(5, -1, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				chest(rig, 4, 1);
				rig.set(4, -2, 0, ModBlocks.ITEM_TUBE);
				rig.set(4, 0, 0, ModBlocks.ITEM_TUBE);
				extract(rig, 4, -2, true);
				extract(rig, 4, 0, true);
				return List.of(stack(Items.IRON_INGOT, 64), stack(Items.OAK_PLANKS, 64), stack(ModBlocks.CRAFTING_MACHINE, 1), battery());
			}
			case "machine" -> {   // a reconstitution machine set to spawner generators
				rig.clear(1, 6, -3, 3, 4);
				rig.set(4, 0, 0, ModBlocks.RECONSTITUTION_MACHINE);
				CrafterBlockEntity m = rig.be(4, 0, 0, CrafterBlockEntity.class);
				m.setStack(m.slotData, ModItems.tool(AnomalyData.FORMATION_1));
				for (int i = 0; i < m.cells; i++) {
					m.setPattern(i, ingredient(SPAWNER.charAt(i), 1));
					m.setStack(i, ingredient(SPAWNER.charAt(i), 4));
				}
				rig.machine(5, 0, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				return List.of(ModItems.tool(AnomalyData.values()), stack(Items.COBBLESTONE, 32), stack(ModItems.ELECTRONUM_INGOT, 32), stack(Items.WATER_BUCKET, 1), stack(Items.WATER_BUCKET, 1));
			}
			case "storage" -> {
				rig.clear(1, 6, -4, 4, 4);
				rig.set(4, -2, 0, ModBlocks.SLOT_CONTAINER);
				rig.set(4, 0, 0, ModBlocks.CATALOG_CONTAINER);
				rig.set(4, 2, 0, ModBlocks.BARREL_CONTAINER);
				rig.be(4, -2, 0, StorageBlockEntity.class).entries.getFirst().put(stack(Items.COBBLESTONE, 40), 40);
				StorageBlockEntity barrel = rig.be(4, 2, 0, StorageBlockEntity.class), catalog = rig.be(4, 0, 0, StorageBlockEntity.class);
				for (int i = 0; i < 20; i++) barrel.entries.getFirst().put(stack(Items.COBBLESTONE, 64), 64);
				Item[] some = {Items.OAK_LOG, Items.IRON_INGOT, Items.GOLD_INGOT, Items.REDSTONE, Items.DIAMOND, Items.WHEAT};
				for (int i = 0; i < some.length; i++) catalog.entries.get(i).put(stack(some[i], 10 * (i + 1)), 10 * (i + 1));
				return List.of(stack(Items.COBBLESTONE, 64), stack(Items.COBBLESTONE, 64), stack(Items.DIRT, 64), stack(Items.IRON_INGOT, 64), stack(Items.ENDER_PEARL, 16));
			}
			case "tubes" -> {   // a mixed chest pulled into a line of tubes: iron only to the slot container, the rest to a chest
				rig.clear(1, 8, -4, 4, 4);
				chest(rig, 4, -3, stack(Items.IRON_INGOT, 32), stack(Items.DIRT, 32), stack(Items.GOLD_INGOT, 32));
				rig.set(6, 0, 0, ModBlocks.SLOT_CONTAINER);
				chest(rig, 4, 2);
				for (int r = -2; r <= 1; r++) rig.set(4, r, 0, ModBlocks.ITEM_TUBE);
				rig.set(5, 0, 0, ModBlocks.ITEM_TUBE);
				ItemStack iron = stack(ModItems.TUBE_FILTER, 1);
				iron.set(ModComponents.FILTER, List.of(Items.IRON_INGOT));
				rig.be(5, 0, 0, TubeBlockEntity.class).setFilter(null, iron);
				extract(rig, 4, -2, true);
				return List.of(stack(ModBlocks.ITEM_TUBE, 32), stack(ModItems.TUBE_FILTER, 4), stack(Items.IRON_INGOT, 32), stack(Items.GOLD_INGOT, 32));
			}
			case "drones" -> {
				rig.clear(1, 24, -10, 14, 16);
				new BuiltPiece(BuiltStructure.Kind.DEAD_LARGE_DRONE, rig.at(12, 0, -1), BlockRotation.NONE, 5).build(rig.world, everywhere());
				SmallDroneFeature.place(rig.world, rig.at(5, 10, 0), 6);
				return List.of(stack(Items.DIAMOND_PICKAXE, 1), stack(Items.BLAST_FURNACE, 1), stack(Items.COAL, 16));
			}
			case "staircase" -> {
				staircase(rig, rig.at(8, 0, -1));
				return List.of(stack(Items.IRON_PICKAXE, 1), stack(ModItems.ANOMALOUS_DATA_TOOL, 1), stack(Items.TORCH, 16));
			}
			default -> throw new IllegalArgumentException(name);
		}
	}

	/** A staircase whose door looks back at the rig's origin; {@code ground} is its ground floor block. */
	static BlockRotation staircase(Rig rig, BlockPos ground) {
		BlockRotation turn = switch (rig.forward) { case WEST -> BlockRotation.CLOCKWISE_90; case NORTH -> BlockRotation.CLOCKWISE_180; case EAST -> BlockRotation.COUNTERCLOCKWISE_90; default -> BlockRotation.NONE; };
		new BuiltPiece(BuiltStructure.Kind.PARASPATIAL_STAIRCASE, ground, turn, 0).build(rig.world, everywhere());
		return turn;
	}

	static net.minecraft.util.math.BlockBox everywhere() { return net.minecraft.util.math.BlockBox.infinite(); }

	/** The deepest a staircase goes under its ground floor. */
	public static final int STAIRCASE_DEPTH = StaircaseLayout.BOTTOM + 1;

	public static ItemStack stack(ItemConvertible item, int count) { return new ItemStack(item, count); }
	private static ItemStack battery() { return org.devines.paratech.power.BatteryItem.setEnergy(stack(ModItems.ELECTRONUM_BATTERY, 1), Rf.BATTERY_MAX); }

	static ItemStack ingredient(char c, int count) {
		return switch (c) {
			case 'k' -> stack(Items.COBBLESTONE, count);
			case 'E' -> stack(ModItems.ELECTRONUM_INGOT, count);
			case 'W' -> stack(Items.WATER_BUCKET, 1);
			case '#' -> stack(Items.IRON_BARS, count);
			case 'T' -> stack(ModItems.CARBON_STEEL_INGOT, count);
			case 'S' -> stack(ModItems.SCRANTONUM_INGOT, count);
			default -> ItemStack.EMPTY;
		};
	}

	/** A pig spawner, so nobody gets hurt. */
	private static void spawner(Rig rig, int f, int r) {
		rig.set(f, r, 0, Blocks.SPAWNER);
		rig.be(f, r, 0, MobSpawnerBlockEntity.class).setEntityType(EntityType.PIG, rig.world.getRandom());
	}

	private static void chest(Rig rig, int f, int r, ItemStack... stacks) {
		rig.set(f, r, 0, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, rig.forward.getOpposite()));
		for (int i = 0; i < stacks.length; i++) rig.be(f, r, 0, ChestBlockEntity.class).setStack(i, stacks[i]);
	}

	/** Make the tube's left (or right) end extract. */
	static void extract(Rig rig, int f, int r, boolean left) {
		rig.world.setBlockState(rig.at(f, r, 0), rig.get(f, r, 0).with(TubeBlock.ENDS.get(left ? rig.right.getOpposite() : rig.right), TubeEnd.EXTRACT));
	}

	private Rigs() {}
}
