package org.devines.paratech.command;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.ChiseledBookshelfBlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.BlockRotation;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModComponents;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.Tuning;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.heart.IronHeartCoreBlockEntity;
import org.devines.paratech.heart.IronHeartStructure;
import org.devines.paratech.heart.IronSheetFrameBlock;
import org.devines.paratech.machine.BreakingMachineBlock;
import org.devines.paratech.machine.CrafterBlockEntity;
import org.devines.paratech.machine.GatewayBlockEntity;
import org.devines.paratech.machine.Mekhanite;
import org.devines.paratech.machine.Processed;
import org.devines.paratech.machine.ProcessingExperiment2Block;
import org.devines.paratech.machine.ProcessingStructure;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.ProcessingExperimentBlockEntity;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.devines.paratech.storage.StorageBlockEntity;
import org.devines.paratech.tube.TubeBlock;
import org.devines.paratech.tube.TubeBlockEntity;
import org.devines.paratech.tube.TubeEnd;
import org.devines.paratech.world.BuiltPiece;
import org.devines.paratech.world.BuiltStructure;
import org.devines.paratech.world.ChamberLayout;
import org.devines.paratech.world.LargeDroneFeature;
import org.devines.paratech.world.LibraryLayout;
import org.devines.paratech.world.SealedChamber;
import org.devines.paratech.world.SmallDroneFeature;
import org.devines.paratech.world.StaircaseLayout;

import java.util.List;

/** Working setups shared by {@code /paratech rig}, the tutorials and the self test. The player stands at (0, 0, 0) looking forward. */
public final class Rigs {
	public static final List<String> NAMES = List.of("alloy", "table", "data", "power", "spawner", "crafting", "machine", "storage", "tubes", "drones", "staircase", "obelisk", "wire", "monsters", "gateway",
		"generators", "upgrade", "creative", "alloy_machine", "breaking", "processing", "processing_recipes", "compression", "encoding",
		"library", "handiwork", "furnace_machine", "placing", "placing_breaking", "breaking_full", "placing_buckets", "library_poems",
		"glyphs", "worms", "micro_factory", "fastfoot", "fastfoot_swim", "fastfoot_pool", "glance", "drug", "glyphs_e", "sealed_chamber", "glyph_experiment", "glyphs_mobs", "glyph_machine", "quantum_recipes", "item_bridge", "item_bridge_shared", "item_bridge_empty", "item_bridge_drain", "power_bridge", "thaumaturgy", "thaumaturgy_vault", "thaumaturgy_2", "models", "models_connected", "armor", "tools", "blocker", "paintings", "gearbox_frames", "damage", "processing_2", "processing_2_built", "containment", "iron_heart", "iron_heart_active", "iron_heart_calling", "iron_heart_rusting", "bank_2", "breaking_filter", "handiwork_blocks", "handiwork_mobs");

	/** Grid cells of the Perpetual Motion Generator 1 recipe (then its corners), and of the spawner generator's. */
	private static final String MOTION = "kEkE EkEkW  W", SPAWNER = "#T#TST#T#EEEE";
	/** The same for Perpetual Motion Generators 2 to 4. */
	static final String[] UPGRADES = {"grgrvrgrgTTTT", "vbvc2cvbvRGGR", "BsGn3nGsBbbbb"};
	/** The same for the Processing Experiment, the Hyper-Compression Machine and the Material Encoding Machine. */
	static final String[] PROCESSING = {"XsXsCsXsXvvvv", "IoIMsMIvIbbbb", "odovlvuMuITTI"};
	/** The same for the Glyph Experiment, and the data it needs. */
	private static final String GLYPHS = "hihfdfhihaaaa";
	static final AnomalyData[] GLYPH_DATA = {AnomalyData.MEMETICS_1, AnomalyData.THAUMATURGY_1};
	/** The same for the Quantum Coil and what follows from it, and the data each needs. */
	static final String[] QUANTUM = {"oOoowooOoeeee", "pqpS4Spqpssss", "yQeD5DeQyzwwz", "xRxt6txRxwwww", "jQjL7LjQjxxxx", "jpjpKpjpjQQQQ"};
	static final AnomalyData[] QUANTUM_DATA = {AnomalyData.PROCESSING_1, AnomalyData.PERPETUAL_MOTION_5, AnomalyData.PERPETUAL_MOTION_6, AnomalyData.PERPETUAL_MOTION_7, AnomalyData.PERPETUAL_MOTION_8, AnomalyData.PROCESSING_1};
	/** Perpetual Motion Generators 1 to 8. */
	public static final List<Block> GENERATORS = List.of(ModBlocks.PERPETUAL_MOTION_GENERATOR_1, ModBlocks.PERPETUAL_MOTION_GENERATOR_2, ModBlocks.PERPETUAL_MOTION_GENERATOR_3, ModBlocks.PERPETUAL_MOTION_GENERATOR_4, ModBlocks.PERPETUAL_MOTION_GENERATOR_5, ModBlocks.PERPETUAL_MOTION_GENERATOR_6, ModBlocks.PERPETUAL_MOTION_GENERATOR_7, ModBlocks.PERPETUAL_MOTION_GENERATOR_8);

	/** All that is made of Scrantonum. */
	static final List<Block> SCRANTONUM = List.of(ModBlocks.SCRANTONUM_BLOCK, ModBlocks.DRONE_SHELL, ModBlocks.DRONE_SHELL_RIDGE, ModBlocks.VENTED_DRONE_SHELL, ModBlocks.SCORCHED_DRONE_SHELL, ModBlocks.DEEPSLATE_EMBEDDED_DRONE_SHELL,
		ModBlocks.DRONE_COMPONENT, ModBlocks.DRONE_COMPONENT_CORE, ModBlocks.DRONE_COMPONENT_CONDUIT, ModBlocks.DEEPSLATE_EMBEDDED_DRONE_COMPONENT);

	/** Where the "generators" rig has the i-th of them. */
	public static int lane(int i) { return 2 * i + 1 - GENERATORS.size(); }

	/** Where the "quantum_recipes" rig has the i-th table. */
	static int table(int i) { return 2 * i + 1 - QUANTUM.length; }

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
				lay(table, MOTION, AnomalyData.PERPETUAL_MOTION_1);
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
				rig.fill(1, 24, -10, 14, -3, -1, Blocks.STONE);
				LargeDroneFeature.place(rig.world, rig.at(12, 0, -1), 5);
				SmallDroneFeature.place(rig.world, rig.at(5, 10, 0), 6);
				return List.of(stack(Items.DIAMOND_PICKAXE, 1), stack(Items.BLAST_FURNACE, 1), stack(Items.COAL, 16));
			}
			case "obelisk" -> {
				rig.clear(1, 28, -13, 13, 1);
				new BuiltPiece(BuiltStructure.Kind.BASALT_OBELISK, rig.at(15, 0, -1), BlockRotation.NONE, 0).build(rig.world, everywhere());
				return List.of();
			}
			case "gateway" -> {   // a charged gateway beside a bank that can charge it twice more, and what someone who used it left
				rig.clear(1, 6, -3, 3, 4);
				rig.machine(3, 0, 0, ModBlocks.GATEWAY_EXPERIMENT, Rf.GATEWAY_COST);
				rig.machine(4, 0, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				GatewayBlockEntity.leaveResidue(rig.world, rig.at(3, 0, 1));
				return List.of(stack(ModItems.ANOMALOUS_DATA_TOOL, 1));
			}
			case "generators" -> {   // each in front of its own bank
				rig.clear(1, 6, -8, 8, 4);
				for (int i = 0; i < GENERATORS.size(); i++) {
					rig.set(3, lane(i), 0, GENERATORS.get(i));
					rig.set(4, lane(i), 0, ModBlocks.ELECTRONUM_BATTERY_BANK);
				}
				return List.of(stack(ModItems.ANOMALOUS_DATA_TOOL, 1));
			}
			case "upgrade" -> {   // generator 2 laid out on the table, 2 and 3 to record from, and what goes round them in the next two recipes
				rig.clear(1, 6, -3, 6, 4);
				ReconstitutionTableBlockEntity table = (ReconstitutionTableBlockEntity) rig.machine(4, 0, 0, ModBlocks.RECONSTITUTION_TABLE, 0);
				lay(table, UPGRADES[0], AnomalyData.PERPETUAL_MOTION_2);
				rig.set(4, 3, 0, ModBlocks.PERPETUAL_MOTION_GENERATOR_2);
				rig.set(4, 5, 0, ModBlocks.PERPETUAL_MOTION_GENERATOR_3);
				return List.of(stack(ModItems.ANOMALOUS_DATA_TOOL, 1), stack(ModItems.ELECTRONUM_COIL, 4), stack(ModItems.IRON_GEARBOX, 6), stack(ModItems.CARBON_STEEL_COG, 2),
					stack(ModItems.REDSTONE_JEWEL, 2), stack(ModItems.GOLD_JEWEL, 4), stack(ModItems.STEEL_GEARBOX, 2), stack(ModItems.SCRANTONUM_NUGGET, 2),
					stack(ModItems.ELECTRONUM_BATTERY, 1), stack(ModItems.ELECTRONUM_BATTERY, 1));
			}
			case "creative" -> {   // seven banks along a wire
				rig.clear(1, 6, -5, 5, 4);
				rig.set(4, -4, 0, ModBlocks.CREATIVE_GENERATOR);
				for (int r = -3; r <= 3; r++) {
					rig.set(4, r, 0, ModBlocks.ELECTRONUM_WIRE);
					rig.set(5, r, 0, ModBlocks.ELECTRONUM_BATTERY_BANK);
				}
				return List.of(stack(ModBlocks.CREATIVE_GENERATOR, 1), stack(ModBlocks.ELECTRONUM_WIRE, 32), stack(ModBlocks.ALLOY_MACHINE, 1), stack(ModBlocks.GATEWAY_EXPERIMENT, 1));
			}
			case "alloy_machine" -> {   // two charged banks: enough for five alloys
				rig.clear(1, 6, -3, 3, 4);
				rig.machine(4, 0, 0, ModBlocks.ALLOY_MACHINE, Rf.ALLOY_MAX, stack(Items.COPPER_INGOT, 8), stack(Items.IRON_INGOT, 8), stack(Items.GOLD_INGOT, 8));
				rig.machine(5, 0, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				rig.machine(4, 1, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				return List.of(stack(Items.IRON_INGOT, 16), stack(Items.COAL, 16), stack(Items.OBSIDIAN, 8), stack(Items.LAPIS_LAZULI, 8), stack(Items.REDSTONE, 8),
					stack(ModItems.SCRANTONUM_INGOT, 4), stack(Items.NETHERITE_INGOT, 4));
			}
			case "breaking" -> {   // chest <- tube <- machine facing a stone on its right, and a charged bank behind
				rig.clear(1, 6, -4, 4, 4);
				rig.set(4, 0, 0, ModBlocks.BREAKING_MACHINE.getDefaultState().with(BreakingMachineBlock.FACING, rig.right));
				rig.set(4, 1, 0, Blocks.STONE);
				rig.machine(5, 0, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				chest(rig, 4, -2);
				rig.set(4, -1, 0, ModBlocks.ITEM_TUBE);
				extract(rig, 4, -1, false);
				return List.of(stack(Items.STONE, 64), stack(Items.DIAMOND_ORE, 8), stack(Items.OBSIDIAN, 8), stack(Items.GLASS, 8), stack(Items.OAK_LOG, 8),
					stack(Items.CHEST, 1), stack(Items.BEDROCK, 1), stack(Items.LEVER, 1));
			}
			case "breaking_filter" -> {
				build(rig, "breaking");
				rig.be(4, 0, 0, MachineBlockEntity.class).setStack(org.devines.paratech.machine.BreakingMachineBlockEntity.SLOT_FILTER, FilterChecks.filter(Items.DIRT, Items.COBBLESTONE));
				return List.of(stack(Items.DIRT, 16), stack(Items.COBBLESTONE, 16), stack(Items.STONE, 16), stack(Items.TORCH, 16), stack(ModItems.TUBE_FILTER, 2));
			}
			case "processing" -> {   // chest with more than enough cogs -> tube -> an experiment; a finished one on the right; a creative generator behind each
				rig.clear(1, 6, -5, 4, 4);
				chest(rig, 4, -4, stack(ModItems.IRON_COG, 64), stack(ModItems.IRON_COG, 64), stack(ModItems.CARBON_STEEL_COG, 16), stack(ModItems.SCRANTONUM_COG, 4));
				rig.set(4, -2, 0, ModBlocks.PROCESSING_EXPERIMENT);
				rig.set(4, -3, 0, ModBlocks.ITEM_TUBE);
				extract(rig, 4, -3, true);
				rig.set(5, -2, 0, ModBlocks.CREATIVE_GENERATOR);
				rig.machine(4, 2, 0, ModBlocks.PROCESSING_EXPERIMENT, Rf.EXPERIMENT_MAX);
				rig.be(4, 2, 0, ProcessingExperimentBlockEntity.class).setProcessed(Processed.ALL);
				rig.set(5, 2, 0, ModBlocks.CREATIVE_GENERATOR);
				return List.of(stack(ModItems.ANOMALOUS_DATA_TOOL, 1));
			}
			case "processing_recipes" -> {   // a table each; the first needs no data tool
				rig.clear(1, 6, -4, 4, 4);
				for (int i = 0; i < 3; i++) {
					ReconstitutionTableBlockEntity table = (ReconstitutionTableBlockEntity) rig.machine(4, 2 * i - 2, 0, ModBlocks.RECONSTITUTION_TABLE, 0);
					if (i == 0) lay(table, PROCESSING[i]); else lay(table, PROCESSING[i], AnomalyData.PROCESSING_1);
				}
				return List.of();
			}
			case "compression" -> {   // chest of iron -> tube -> machine -> tube -> chest, a tank behind it and a creative generator on top (a sheet is more than a bank holds)
				converter(rig, ModBlocks.HYPER_COMPRESSION_MACHINE, stack(Items.IRON_INGOT, 64));
				for (int[] g : new int[][]{{5, -1}, {5, 1}, {6, 0}}) rig.set(g[0], g[1], 0, Blocks.GLASS);
				rig.set(5, 0, 0, Blocks.WATER);
				rig.set(4, 0, 1, ModBlocks.CREATIVE_GENERATOR);
				return List.of(stack(Items.COPPER_INGOT, 8), stack(Items.GOLD_INGOT, 8), stack(Items.NETHERITE_INGOT, 8), stack(ModItems.ELECTRONUM_INGOT, 8), stack(ModItems.CARBON_STEEL_INGOT, 8),
					stack(ModItems.SCRANTONUM_INGOT, 8), stack(ModItems.BALANCE_INGOT, 8), stack(Items.BUCKET, 1));
			}
			case "encoding" -> {   // the same with diamonds, no water, and the generator behind
				converter(rig, ModBlocks.MATERIAL_ENCODING_MACHINE, stack(Items.DIAMOND, 16));
				rig.set(5, 0, 0, ModBlocks.CREATIVE_GENERATOR);
				return List.of(stack(Items.COPPER_INGOT, 4), stack(Items.IRON_INGOT, 4), stack(Items.GOLD_INGOT, 4), stack(ModItems.ELECTRONUM_INGOT, 4), stack(ModItems.CARBON_STEEL_INGOT, 4),
					stack(ModItems.BLURITE_INGOT, 4), stack(Items.OBSIDIAN, 4), stack(Items.EMERALD, 4));
			}
			case "glyphs" -> {   // one of each on a wall, in the enum's order, with nothing straight ahead; stone on the left, deepslate on the right
				rig.clear(1, 7, -7, 7, 5);
				rig.fill(7, 7, -7, 0, 0, 3, Blocks.STONE);
				rig.fill(7, 7, 1, 7, 0, 3, Blocks.DEEPSLATE);
				for (int i = 0; i < GLYPH_SPOTS.length; i++) rig.set(6, GLYPH_SPOTS[i], 1, ModBlocks.GLYPHS.get(i));
				return List.of(stack(ModItems.ANOMALOUS_DATA_TOOL, 1), stack(ModItems.AMNESIA_WORM_ESSENCE, 16), stack(Items.MILK_BUCKET, 1), stack(Items.RED_BED, 1));
			}
			case "blocker" -> {   // glyphs of both classes to look at, and everything that would clear them
				rig.clear(1, 7, -7, 7, 5);
				rig.fill(7, 7, -7, 7, 0, 3, Blocks.DEEPSLATE_BRICKS);
				for (int i = 0; i < GLYPH_SPOTS.length; i++) rig.set(6, GLYPH_SPOTS[i], 1, ModBlocks.glyphs('F').get(i));
				for (int i = 0; i < GLYPH_SPOTS_E.length; i++) rig.set(6, GLYPH_SPOTS_E[i], 2, ModBlocks.glyphs('E').get(i));
				return List.of(stack(ModItems.COGNITOHAZARD_BLOCKER, 1), stack(ModItems.CREATIVE_AMNESTICS, 1), stack(ModItems.CLASS_E_AMNESTICS, 4), stack(ModItems.AMNESIA_WORM_ESSENCE, 16), stack(Items.RED_BED, 1));
			}
			case "glyphs_e" -> {   // the class E ones, and ways to cool down: a pool, powder snow and a cauldron
				rig.clear(1, 7, -7, 7, 5);
				rig.fill(7, 7, -7, 7, 0, 3, Blocks.DEEPSLATE_BRICKS);
				for (int i = 0; i < GLYPH_SPOTS_E.length; i++) rig.set(6, GLYPH_SPOTS_E[i], 1, ModBlocks.glyphs('E').get(i));
				rig.set(2, -7, -1, Blocks.WATER);
				rig.set(3, -7, 0, Blocks.POWDER_SNOW);
				rig.set(4, -7, 0, Blocks.WATER_CAULDRON.getDefaultState().with(net.minecraft.block.LeveledCauldronBlock.LEVEL, 3));
				return List.of(stack(ModItems.ANOMALOUS_DATA_TOOL, 1), stack(ModItems.CLASS_E_AMNESTICS, 4), stack(ModItems.CLASS_F_AMNESTICS, 4), stack(ModItems.AMNESIA_WORM_ESSENCE, 16), stack(Items.RED_BED, 1));
			}
			case "glyphs_mobs" -> {   // an iron golem before a glyph in each of four lanes; the glass roof keeps rain out
				for (var golem : rig.world.getEntitiesByType(EntityType.IRON_GOLEM, new net.minecraft.util.math.Box(rig.at(4, 0, 0)).expand(9, 3, 9), g -> g.isAiDisabled())) golem.discard();
				rig.clear(1, 9, -8, 8, 6);
				rig.fill(9, 9, -8, 8, 0, 3, Blocks.DEEPSLATE_BRICKS);
				for (int r = -8; r <= 8; r += 4) rig.fill(3, 8, r, r, 0, 3, Blocks.DEEPSLATE_BRICKS);
				rig.fill(3, 8, -3, -1, 3, 3, Blocks.GLASS);
				for (int i = 0; i < MOB_LANES.length; i++) {
					rig.set(8, MOB_LANES[i], 2, ModBlocks.glyphs('E').get(i == 3 ? 2 : 0)); // Overheating three times, Speed Increase
					MobEntity golem = monster(rig, EntityType.IRON_GOLEM, 4, MOB_LANES[i]);
					golem.setYaw(rig.forward.getPositiveHorizontalDegrees());
					golem.setBodyYaw(golem.getYaw());
					golem.setHeadYaw(golem.getYaw());
					if (i == 2) golem.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, StatusEffectInstance.INFINITE));
				}
				return List.of(stack(ModItems.CLASS_E_AMNESTICS, 4));
			}
			case "sealed_chamber" -> {   // above ground, end on; no way in
				BuiltPiece piece = new BuiltPiece(BuiltStructure.Kind.SEALED_CHAMBER, rig.at(13, 0, 0), turn(rig), rig.world.getRandom().nextLong());
				rig.clear(1, 24, -9, 9, ChamberLayout.TOP + 2);
				piece.build(rig.world, everywhere());
				SealedChamber.track(rig.world, piece);
				return List.of(stack(Items.DIAMOND_PICKAXE, 1), stack(ModItems.ANOMALOUS_DATA_TOOL, 1), stack(ModItems.CLASS_E_AMNESTICS, 4));
			}
			case "glyph_experiment" -> {   // its recipe on the left, one to use on the right
				rig.clear(1, 6, -4, 4, 4);
				lay((ReconstitutionTableBlockEntity) rig.machine(4, -1, 0, ModBlocks.RECONSTITUTION_TABLE, 0), GLYPHS, GLYPH_DATA);
				rig.set(4, 1, 0, ModBlocks.GLYPH_EXPERIMENT);
				return List.of(stack(Items.ENDER_PEARL, 16), stack(ModItems.CLASS_E_AMNESTICS, 4), ModItems.tool(AnomalyData.MEMETICS_1), ModItems.tool(AnomalyData.THAUMATURGY_1));
			}
			case "quantum_recipes" -> {   // a table each
				rig.clear(1, 6, -6, 6, 4);
				for (int i = 0; i < QUANTUM.length; i++) lay((ReconstitutionTableBlockEntity) rig.machine(4, table(i), 0, ModBlocks.RECONSTITUTION_TABLE, 0), QUANTUM[i], QUANTUM_DATA[i]);
				return List.of(stack(ModItems.ANOMALOUS_DATA_TOOL, 1));
			}
			case "gearbox_frames" -> {   // both of them, a crafting table, and what two of each are made of
				rig.clear(1, 6, -3, 3, 4);
				rig.set(4, 0, 0, Blocks.CRAFTING_TABLE);
				rig.set(4, -2, 0, ModBlocks.IRON_GEARBOX_FRAME);
				rig.set(4, 2, 0, ModBlocks.STEEL_GEARBOX_FRAME);
				return List.of(named("encoded_iron_ingot", 8), stack(ModItems.IRON_GEARBOX, 8), named("hyper_compressed_iron_sheet", 2), named("encoded_carbon_steel_ingot", 8), stack(ModItems.STEEL_GEARBOX, 8), named("hyper_compressed_carbon_steel_sheet", 2));
			}
			case "glyph_machine" -> {   // chest -> tube -> reconstitution machine set to glyph experiments -> tube -> chest, a creative generator behind it
				rig.clear(1, 6, -4, 4, 4);
				chest(rig, 4, -2, stack(ModItems.BLURITE_INGOT, 12), stack(Items.INK_SAC, 6), stack(Items.FEATHER, 6), stack(Items.DIAMOND, 3), stack(Items.BOOK, 12));
				rig.set(4, 0, 0, ModBlocks.RECONSTITUTION_MACHINE);
				CrafterBlockEntity m = rig.be(4, 0, 0, CrafterBlockEntity.class);
				m.setStack(m.slotData, ModItems.tool(GLYPH_DATA));
				for (int i = 0; i < m.cells; i++) m.setPattern(i, ingredient(GLYPHS.charAt(i), 1));
				chest(rig, 4, 2);
				rig.set(4, -1, 0, ModBlocks.ITEM_TUBE);
				rig.set(4, 1, 0, ModBlocks.ITEM_TUBE);
				extract(rig, 4, -1, true);
				extract(rig, 4, 1, true);
				rig.set(5, 0, 0, ModBlocks.CREATIVE_GENERATOR);
				return List.of(ModItems.tool(AnomalyData.MEMETICS_1), ModItems.tool(AnomalyData.THAUMATURGY_1));
			}
			case "thaumaturgy", "thaumaturgy_vault" -> { return BeingCommands.rig(rig, name.equals("thaumaturgy_vault")); }
			case "thaumaturgy_2" -> {   // its recipe on the left, a charged one on the right
				rig.clear(1, 6, -4, 4, 4);
				lay((ReconstitutionTableBlockEntity) rig.machine(4, -1, 0, ModBlocks.RECONSTITUTION_TABLE, 0), "mmmmPmmmmUUUU", AnomalyData.THAUMATURGY_2);
				rig.machine(4, 1, 0, ModBlocks.THAUMATURGY_EXPERIMENT_2, Rf.THAUMATURGY_2_COST);
				for (int i = 0; i < SCRANTONUM.size(); i++) rig.set(6, i % 5 - 2, i / 5, SCRANTONUM.get(i));
				return List.of(stack(ModItems.ANOMALOUS_DATA_TOOL, 1), stack(ModItems.CLASS_E_AMNESTICS, 4));
			}
			case "drug" -> {   // class F amnestics, and class E ones from either of two things; a charged bank behind each
				rig.clear(1, 6, -4, 4, 4);
				ItemStack none = ItemStack.EMPTY, essence = stack(ModItems.AMNESIA_WORM_ESSENCE, 1), data = ModItems.tool(AnomalyData.MEMETICS_1);
				rig.machine(4, -2, 0, ModBlocks.DRUG_MACHINE, Rf.DRUG_MAX, stack(ModItems.AMNESIA_WORM_ESSENCE, 8), none, none, stack(Items.WATER_BUCKET, 1), stack(Items.GLASS_BOTTLE, 8));
				rig.machine(4, 0, 0, ModBlocks.DRUG_MACHINE, Rf.DRUG_MAX, stack(ModItems.CLASS_F_AMNESTICS, 3), none, none, stack(Items.WATER_BUCKET, 1), stack(Items.GLASS_BOTTLE, 8), data);
				rig.machine(4, 2, 0, ModBlocks.DRUG_MACHINE, Rf.DRUG_MAX, essence, essence.copy(), essence.copy(), stack(Items.WATER_BUCKET, 1), stack(Items.GLASS_BOTTLE, 8), data.copy());
				for (int r = -2; r <= 2; r += 2) rig.machine(5, r, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				return List.of(stack(Items.WATER_BUCKET, 1), stack(ModItems.AMNESIA_WORM_ESSENCE, 16), stack(Items.GLASS_BOTTLE, 16));
			}
			case "models" -> { return ModelChecks.rig(rig); }
			case "paintings" -> { PaintingChecks.rig(rig); return List.of(stack(Items.PAINTING, 16)); }
			case "armor" -> { return ArmorChecks.rig(rig); }
			case "handiwork_blocks" -> { return ClickChecks.blocks(rig); }
			case "handiwork_mobs" -> { return ClickChecks.mobs(rig); }
			case "bank_2" -> { return BankChecks.rig(rig); }
			case "tools" -> { return ToolChecks.rig(rig); }
			case "models_connected" -> { return ModelChecks.connected(rig); }
			case "glance" -> {   // one glyph far off, ahead and well to the right: just outside the view of someone looking straight ahead
				rig.clear(1, 24, -3, 21, 5);
				rig.fill(25, 25, GLANCE - 1, GLANCE + 1, 0, 3, Blocks.STONE);
				rig.set(24, GLANCE, 1, ModBlocks.GLYPHS.getFirst());
				return List.of(stack(Items.RED_BED, 1));
			}
			case "worms" -> {   // dirt to dig, and a chest that keeps worms
				rig.clear(1, 7, -4, 4, 4);
				rig.fill(4, 6, -1, 3, 0, 2, Blocks.DIRT);
				chest(rig, 4, -3, stack(ModItems.AMNESIA_WORM, 16));
				return List.of(stack(Items.IRON_SHOVEL, 1), stack(ModItems.AMNESIA_WORM, 6), stack(Items.CRAFTING_TABLE, 1));
			}
			case "micro_factory" -> {   // on the ground for once, its door facing the player
				rig.clear(1, 21, -6, 6, 7);
				microFactory(rig, rig.at(3, 0, -1), 0);
				return List.of(stack(ModBlocks.CREATIVE_GENERATOR, 1), stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_1, 1), stack(ModItems.ANOMALOUS_DATA_TOOL, 1));
			}
			case "fastfoot" -> {   // one that stands still to be looked at, and a live one behind a wall at the far end
				rig.clear(1, 28, -6, 6, 6);
				float back = rig.forward.getOpposite().getPositiveHorizontalDegrees();
				FastfootCommands.at(rig.world, Vec3d.ofBottomCenter(rig.at(7, -3, 0)), back, true);
				rig.fill(20, 20, 0, 6, 0, 4, Blocks.SMOOTH_STONE);
				FastfootCommands.at(rig.world, Vec3d.ofBottomCenter(rig.at(23, 4, 0)), back, false);
				return List.of(stack(org.devines.paratech.mob.ModMobs.FASTFOOT_SPAWN_EGG, 4));
			}
			case "fastfoot_swim" -> {   // a long tank, two deep, with one at the near end
				rig.clear(1, 28, -4, 4, 6);
				rig.fill(3, 28, -3, 3, 0, 1, Blocks.GLASS);
				rig.fill(4, 27, -2, 2, 0, 1, Blocks.WATER);
				FastfootCommands.at(rig.world, Vec3d.ofBottomCenter(rig.at(5, 0, 0)), rig.forward.getPositiveHorizontalDegrees(), false);
				return List.of(stack(org.devines.paratech.mob.ModMobs.FASTFOOT_SPAWN_EGG, 4));
			}
			case "fastfoot_pool" -> {   // ground, a pool three deep level with it, and a shore: one about to run at it, and one floating still at the side
				rig.clear(1, 56, -7, 7, 6);
				rig.fill(12, 42, -7, 7, -4, -1, Blocks.SMOOTH_STONE);
				rig.fill(13, 41, -6, 6, -3, -1, Blocks.WATER);
				FastfootCommands.at(rig.world, Vec3d.ofBottomCenter(rig.at(16, -5, -1)).add(0, 0.889 - org.devines.paratech.mob.Fastfoot.DRAFT, 0), rig.right.getPositiveHorizontalDegrees(), true);
				FastfootCommands.at(rig.world, Vec3d.ofBottomCenter(rig.at(5, 0, 0)), rig.forward.getPositiveHorizontalDegrees(), false);
				return List.of(stack(org.devines.paratech.mob.ModMobs.FASTFOOT_SPAWN_EGG, 4));
			}
			case "wire" -> {   // a full bank, ten blocks of wire up and over, and an empty crafting machine and battery bank at the end
				rig.clear(1, 6, -6, 6, 5);
				rig.machine(4, -5, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				rig.set(4, -4, 0, ModBlocks.ELECTRONUM_WIRE);
				rig.set(4, -4, 1, ModBlocks.ELECTRONUM_WIRE);
				for (int r = -4; r <= 4; r++) rig.set(4, r, 2, ModBlocks.ELECTRONUM_WIRE);
				rig.set(4, 4, 1, ModBlocks.ELECTRONUM_WIRE);
				rig.set(4, 4, 0, ModBlocks.CRAFTING_MACHINE);
				rig.set(4, 0, 1, ModBlocks.ELECTRONUM_WIRE);
				rig.set(4, 0, 0, ModBlocks.RECONSTITUTION_MACHINE);
				return List.of(stack(ModBlocks.ELECTRONUM_WIRE, 32), stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_1, 4), stack(ModBlocks.ELECTRONUM_BATTERY_BANK, 2));
			}
			case "item_bridge", "item_bridge_shared", "item_bridge_empty", "item_bridge_drain", "power_bridge" -> { return BridgeSelftest.build(rig, name); }
			case "library" -> {
				library(rig, rig.world.getRandom().nextLong());
				return List.of(stack(ModItems.GUIDE_TO_HIDE_TANNING, 1));
			}
			case "library_poems" -> {   // one with a lectern and the book of poems
				long seed = rig.world.getRandom().nextLong();
				while (!LibraryLayout.plan(seed).poems()) seed++;
				library(rig, seed);
				return List.of();
			}
			case "handiwork" -> {   // chest <- tube <- machine with the book in it, and a charged bank behind
				rig.clear(1, 6, -4, 4, 4);
				rig.set(4, 0, 0, ModBlocks.HANDIWORK_MACHINE.getDefaultState().with(BreakingMachineBlock.FACING, rig.forward.getOpposite()));
				rig.be(4, 0, 0, MachineBlockEntity.class).setEnergy(Rf.HANDIWORK_MAX);
				rig.be(4, 0, 0, MachineBlockEntity.class).setStack(0, stack(ModItems.GUIDE_TO_HIDE_TANNING, 1));
				rig.machine(5, 0, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				chest(rig, 4, -2);
				rig.set(4, -1, 0, ModBlocks.ITEM_TUBE);
				extract(rig, 4, -1, false);
				return List.of(stack(ModItems.GUIDE_TO_HIDE_TANNING, 1));
			}
			case "furnace_machine" -> {   // chest -> tube -> machine -> tube -> chest, and a charged bank behind
				rig.clear(1, 6, -4, 4, 4);
				chest(rig, 4, -2, stack(Items.RAW_IRON, 4), stack(ModBlocks.DRONE_SHELL, 4));
				rig.set(4, 0, 0, ModBlocks.FURNACE_MACHINE);
				rig.machine(5, 0, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				chest(rig, 4, 2);
				rig.set(4, -1, 0, ModBlocks.ITEM_TUBE);
				rig.set(4, 1, 0, ModBlocks.ITEM_TUBE);
				extract(rig, 4, -1, true);
				extract(rig, 4, 1, true);
				return List.of(stack(Items.RAW_GOLD, 16), stack(Items.BEEF, 16), stack(Items.SAND, 16), stack(Items.DIRT, 1));
			}
			case "placing" -> {   // chest -> tube -> machine facing right, and a charged bank behind
				rig.clear(1, 6, -4, 5, 4);
				chest(rig, 4, -2, stack(Items.COBBLESTONE, 16));
				rig.set(4, 0, 0, ModBlocks.PLACING_MACHINE.getDefaultState().with(BreakingMachineBlock.FACING, rig.right));
				rig.machine(5, 0, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				rig.set(4, -1, 0, ModBlocks.ITEM_TUBE);
				extract(rig, 4, -1, true);
				return List.of(stack(Items.OAK_LOG, 8), stack(Items.STONE_SLAB, 8), stack(Items.TORCH, 8), stack(Items.WHEAT_SEEDS, 8), packed(), charged(), stack(Items.LEVER, 1));
			}
			case "placing_breaking" -> {   // chest -> tube -> placer, the spot they share, breaker -> tube -> chest
				rig.clear(1, 6, -5, 6, 4);
				chest(rig, 4, -4, stack(Items.OAK_LOG, 16));
				rig.set(4, -2, 0, ModBlocks.PLACING_MACHINE.getDefaultState().with(BreakingMachineBlock.FACING, rig.right));
				rig.set(4, 0, 0, ModBlocks.BREAKING_MACHINE.getDefaultState().with(BreakingMachineBlock.FACING, rig.right.getOpposite()));
				for (int r : new int[]{-2, 0}) rig.machine(5, r, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				chest(rig, 4, 2);
				rig.set(4, -3, 0, ModBlocks.ITEM_TUBE);
				rig.set(4, 1, 0, ModBlocks.ITEM_TUBE);
				extract(rig, 4, -3, true);
				extract(rig, 4, 1, true);
				return List.of(stack(Items.STONE_SLAB, 16), stack(Items.SNOW, 16), packed());
			}
			case "breaking_full" -> {   // a full chest in front of a breaking machine that still has something in it, and a charged bank behind
				rig.clear(1, 6, -4, 4, 4);
				rig.set(4, 0, 0, ModBlocks.BREAKING_MACHINE.getDefaultState().with(BreakingMachineBlock.FACING, rig.right));
				rig.be(4, 0, 0, MachineBlockEntity.class).setStack(4, stack(Items.DIRT, 1));
				ItemStack[] full = new ItemStack[27];
				java.util.Arrays.setAll(full, i -> stack(Items.COBBLESTONE, 64));
				chest(rig, 4, 1, full);
				rig.machine(5, 0, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				return List.of(stack(Items.CHEST, 2), stack(Items.DIAMOND, 5), packed(), stack(Items.SPAWNER, 1), stack(Items.BEE_NEST, 1), stack(ModBlocks.BARREL_CONTAINER, 1), charged());
			}
			case "damage" -> {   // a damage machine facing a glass cage of six blazes, a charged bank behind it, and a tube that takes the drops to a chest
				rig.clear(1, 6, -4, 4, 5);
				chest(rig, 4, -2);
				rig.set(4, 0, 0, ModBlocks.DAMAGE_MACHINE.getDefaultState().with(BreakingMachineBlock.FACING, rig.right));
				rig.machine(5, 0, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				rig.set(4, -1, 0, ModBlocks.ITEM_TUBE);
				extract(rig, 4, -1, false);
				for (int[] g : new int[][]{{3, 1, 0}, {5, 1, 0}, {4, 2, 0}, {3, 1, 1}, {5, 1, 1}, {4, 2, 1}, {4, 0, 1}, {4, 1, 2}}) rig.set(g[0], g[1], g[2], Blocks.GLASS);
				for (int i = 0; i < 6; i++) monster(rig, EntityType.BLAZE, 4, 1);
				return List.of(stack(Items.PIG_SPAWN_EGG, 8), stack(Items.ZOMBIE_SPAWN_EGG, 8), stack(Items.WOLF_SPAWN_EGG, 1), stack(Items.BONE, 16), stack(Items.ARMOR_STAND, 1), stack(Items.LEVER, 1));
			}
			case "containment" -> {   // a wall of each with TNT right behind it, out of reach of the other, and a crafting table with what one of each is made of
				rig.clear(1, 12, -11, 11, 6);
				rig.set(3, 0, 0, Blocks.CRAFTING_TABLE);
				rig.fill(7, 7, -10, -6, 0, 2, ModBlocks.LIGHT_CONTAINMENT_BLOCK);
				rig.fill(7, 7, 6, 10, 0, 2, ModBlocks.HEAVY_CONTAINMENT_BLOCK);
				for (int side : new int[]{-8, 8}) rig.set(8, side, 1, Blocks.TNT);
				return List.of(named("encoded_iron_ingot", 4), stack(Items.QUARTZ, 4), stack(Items.GLASS, 1), named("encoded_carbon_steel_ingot", 4), stack(ModItems.DURABLE_PLATING, 1), named("encoded_obsidian", 2),
					named("hyper_compressed_scrantonum_sheet", 1), stack(Items.FLINT_AND_STEEL, 1), stack(Items.IRON_PICKAXE, 1), stack(Items.WITHER_SPAWN_EGG, 1));
			}
			case "processing_2" -> {
				rig.clear(1, 7, -3, 3, 5);
				rig.set(4, 0, 0, ModBlocks.PROCESSING_EXPERIMENT_2);
				return List.of(stack(Blocks.CUT_COPPER, 20), stack(ModBlocks.STEEL_GEARBOX_FRAME, 4), stack(Blocks.COPPER_TRAPDOOR, 1), stack(Blocks.DIRT, 1), stack(Items.IRON_PICKAXE, 1));
			}
			case "processing_2_built" -> {   // its trapdoor toward the player, open; a creative generator in the floor under it; one of each block that could be the right one
				rig.clear(1, 7, -3, 3, 5);
				rig.set(4, 0, -1, ModBlocks.CREATIVE_GENERATOR);
				processing2(rig.world, rig.at(4, 0, 0), rig.forward.getOpposite());
				ProcessingExperiment2Block.form(rig.world, rig.at(4, 0, 0), rig.forward.getOpposite());
				List<ItemStack> hand = new java.util.ArrayList<>(List.of(stack(Items.NETHERITE_PICKAXE, 1), stack(ModItems.ANOMALOUS_DATA_TOOL, 1), stack(Blocks.DIRT, 4)));
				Mekhanite.POOL.forEach(b -> hand.add(stack(b, 2)));
				return hand;
			}
			case "iron_heart" -> {   // the core in midair, where it belongs, everything else in hand, and a table about to make another core
				rig.clear(1, 11, -5, 5, 8);
				rig.set(7, 0, 2, ModBlocks.IRON_HEART_CORE);
				rig.set(3, 4, 0, ModBlocks.RECONSTITUTION_TABLE);
				ReconstitutionTableBlockEntity table = rig.be(3, 4, 0, ReconstitutionTableBlockEntity.class);
				for (int i = 0; i < 13; i++) table.setStack(i, i > 8 ? named("hyper_compressed_iron_sheet", 1) : i == 4 ? stack(ModBlocks.IRON_GEARBOX_FRAME, 1) : i % 2 == 0 ? named("encoded_iron_ingot", 1) : stack(ModItems.IRON_GEARBOX, 1));
				table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, ModItems.tool(AnomalyData.PROCESSING_2, AnomalyData.THAUMATURGY_3));
				return List.of(stack(ModBlocks.IRON_SHEET_FRAME, 62), stack(ModBlocks.IRON_GEARBOX_FRAME, 40), stack(Blocks.IRON_BARS, 20), stack(Blocks.DIRT, 1), stack(Items.WATER_BUCKET, 1), stack(Items.IRON_PICKAXE, 1));
			}
			case "iron_heart_active" -> {   // a damage machine at its right side, held off by a lever, and a charged bank behind it
				heart(rig, 0);
				rig.set(7, 3, 0, ModBlocks.DAMAGE_MACHINE.getDefaultState().with(BreakingMachineBlock.FACING, rig.right.getOpposite()));
				rig.machine(7, 4, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				rig.set(7, 3, 1, Blocks.LEVER.getDefaultState().with(Properties.BLOCK_FACE, net.minecraft.block.enums.BlockFace.FLOOR).with(Properties.POWERED, true));
				return List.of(stack(Items.IRON_SWORD, 1), stack(Items.BOW, 1), stack(Items.ARROW, 64), stack(Items.NETHERITE_PICKAXE, 1), stack(Blocks.TNT, 8), stack(Items.FLINT_AND_STEEL, 1), stack(Items.WATER_BUCKET, 1));
			}
			case "iron_heart_calling" -> {
				heart(rig, 0);
				rig.be(7, 0, 2, IronHeartCoreBlockEntity.class).setQuiet(Tuning.HEART_PATIENCE - 100);
				return List.of(stack(Items.IRON_SWORD, 1), stack(Items.BOW, 1), stack(Items.ARROW, 64));
			}
			case "iron_heart_rusting" -> {
				heart(rig, 46);
				return List.of(stack(Items.WATER_BUCKET, 1), stack(Items.BUCKET, 1), stack(Items.IRON_SWORD, 1));
			}
			case "placing_buckets" -> {   // chest of buckets -> tube -> machine facing a glass basin; the empties go by tube to the chest behind
				rig.clear(1, 7, -4, 5, 4);
				chest(rig, 4, -2, stack(Items.WATER_BUCKET, 1), stack(Items.WATER_BUCKET, 1), stack(Items.SALMON_BUCKET, 1));
				rig.set(4, 0, 0, ModBlocks.PLACING_MACHINE.getDefaultState().with(BreakingMachineBlock.FACING, rig.right));
				for (int[] g : new int[][]{{3, 1}, {5, 1}, {4, 2}}) rig.set(g[0], g[1], 0, Blocks.GLASS);
				rig.machine(4, 0, 1, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
				chest(rig, 6, 0);
				rig.set(4, -1, 0, ModBlocks.ITEM_TUBE);
				rig.set(5, 0, 0, ModBlocks.ITEM_TUBE);
				extract(rig, 4, -1, true);
				rig.world.setBlockState(rig.at(5, 0, 0), rig.get(5, 0, 0).with(TubeBlock.ENDS.get(rig.forward.getOpposite()), TubeEnd.EXTRACT));
				return List.of(stack(Items.LAVA_BUCKET, 1), stack(Items.POWDER_SNOW_BUCKET, 1), stack(Items.AXOLOTL_BUCKET, 1), stack(Items.WATER_BUCKET, 1), stack(Items.BUCKET, 16));
			}
			case "monsters" -> {   // one monster of each tier that keeps still, and a table and a stand
				rig.clear(1, 12, -6, 6, 5);
				monster(rig, EntityType.HUSK, 9, -3);
				monster(rig, EntityType.BLAZE, 9, 0);
				monster(rig, EntityType.WITHER, 9, 3);
				rig.set(5, -5, 0, Blocks.ENCHANTING_TABLE);
				rig.set(5, 5, 0, Blocks.BREWING_STAND);
				return List.of(stack(ModItems.ANOMALOUS_DATA_TOOL, 1));
			}
			case "staircase" -> {
				staircase(rig, rig.at(8, 0, -1));
				return List.of(stack(Items.IRON_PICKAXE, 1), stack(ModItems.ANOMALOUS_DATA_TOOL, 1), stack(Items.TORCH, 16));
			}
			default -> throw new IllegalArgumentException(name);
		}
	}

	/** How far right the glyph of the glance rig hangs. */
	static final int GLANCE = 20;

	/** How far right each lane for mobs is: in the open, under a roof, blinded, and with Speed Increase. */
	static final int[] MOB_LANES = {-6, -2, 2, 6};

	/** How far right each glyph hangs. */
	static final int[] GLYPH_SPOTS = {-6, -3, 3, 6};
	/** The same for class E. */
	static final int[] GLYPH_SPOTS_E = {-6, -3, 0, 3, 6};

	/** Layouts that go into z, turned to go the rig's way. */
	static BlockRotation turn(Rig rig) { return switch (rig.forward) { case WEST -> BlockRotation.CLOCKWISE_90; case NORTH -> BlockRotation.CLOCKWISE_180; case EAST -> BlockRotation.COUNTERCLOCKWISE_90; default -> BlockRotation.NONE; }; }

	static BuiltPiece microFactory(Rig rig, BlockPos floor, long seed) {
		BuiltPiece piece = new BuiltPiece(BuiltStructure.Kind.MICRO_FACTORY, floor, turn(rig), seed);
		piece.build(rig.world, everywhere());
		return piece;
	}

	/** A staircase whose door looks back at the rig's origin; {@code ground} is its ground floor block. */
	static BlockRotation staircase(Rig rig, BlockPos ground) {
		BlockRotation turn = switch (rig.forward) { case WEST -> BlockRotation.CLOCKWISE_90; case NORTH -> BlockRotation.CLOCKWISE_180; case EAST -> BlockRotation.COUNTERCLOCKWISE_90; default -> BlockRotation.NONE; };
		BuiltPiece piece = new BuiltPiece(BuiltStructure.Kind.PARASPATIAL_STAIRCASE, ground, turn, 0);
		piece.build(rig.world, everywhere());
		return turn;
	}

	static net.minecraft.util.math.BlockBox everywhere() { return net.minecraft.util.math.BlockBox.infinite(); }

	/** A Quiet Library with its door toward the rig's origin, emptying the shelves of one that is there already. */
	static BuiltPiece library(Rig rig, long seed) {
		BlockRotation turn = java.util.Arrays.stream(BlockRotation.values()).filter(t -> t.rotate(net.minecraft.util.math.Direction.SOUTH) == rig.forward).findFirst().orElseThrow();
		for (BlockPos p : BlockPos.iterate(rig.at(1, -7, 0), rig.at(17, 7, LibraryLayout.TOP))) if (rig.world.getBlockEntity(p) instanceof ChiseledBookshelfBlockEntity shelf) shelf.clear();
		rig.clear(1, 17, -7, 7, LibraryLayout.TOP + 1);
		BuiltPiece piece = new BuiltPiece(BuiltStructure.Kind.QUIET_LIBRARY, rig.at(4, 0, -1), turn, seed);
		piece.build(rig.world, everywhere());
		return piece;
	}

	/** A shulker box and a battery bank with something in them, to see that it stays there. */
	static ItemStack packed() {
		ItemStack box = stack(Items.SHULKER_BOX, 1);
		box.set(net.minecraft.component.DataComponentTypes.CONTAINER, net.minecraft.component.type.ContainerComponent.fromStacks(List.of(stack(Items.DIAMOND, 5))));
		return box;
	}

	static ItemStack charged() {
		ItemStack bank = stack(ModBlocks.ELECTRONUM_BATTERY_BANK, 1);
		bank.set(ModComponents.ENERGY, 12_345);
		return bank;
	}

	/** The deepest a staircase goes under its ground floor. */
	public static final int STAIRCASE_DEPTH = StaircaseLayout.BOTTOM + 1;

	public static ItemStack stack(ItemConvertible item, int count) { return new ItemStack(item, count); }
	private static ItemStack battery() { return org.devines.paratech.power.BatteryItem.setEnergy(stack(ModItems.ELECTRONUM_BATTERY, 1), Rf.BATTERY_MAX); }

	/** Lay a recipe out on a table: its 13 cells, and a tool with all of this data, if any. */
	static void lay(ReconstitutionTableBlockEntity table, String cells, AnomalyData... data) {
		for (int i = 0; i < ReconstitutionTableBlockEntity.CELLS; i++) table.setStack(i, ingredient(cells.charAt(i), 1));
		table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, data.length == 0 ? ItemStack.EMPTY : ModItems.tool(data));
	}

	/** A chest, a tube into a machine, and a tube out of it to a second chest, left to right. */
	private static void converter(Rig rig, Block machine, ItemStack material) {
		rig.clear(1, 6, -4, 4, 4);
		chest(rig, 4, -2, material);
		rig.set(4, 0, 0, machine);
		chest(rig, 4, 2);
		rig.set(4, -1, 0, ModBlocks.ITEM_TUBE);
		rig.set(4, 1, 0, ModBlocks.ITEM_TUBE);
		extract(rig, 4, -1, true);
		extract(rig, 4, 1, true);
	}

	static ItemStack ingredient(char c, int count) {
		return switch (c) {
			case 'k' -> stack(Items.COBBLESTONE, count);
			case 'E' -> stack(ModItems.ELECTRONUM_INGOT, count);
			case 'W' -> stack(Items.WATER_BUCKET, 1);
			case '#' -> stack(Items.IRON_BARS, count);
			case 'T' -> stack(ModItems.CARBON_STEEL_INGOT, count);
			case 'S' -> stack(ModItems.SCRANTONUM_INGOT, count);
			case 'g' -> stack(ModItems.IRON_COG, count);
			case 'r' -> stack(Items.REDSTONE, count);
			case 'v' -> stack(ModItems.ELECTRONUM_COIL, count);
			case 'b' -> stack(ModItems.IRON_GEARBOX, count);
			case 'c' -> stack(ModItems.CARBON_STEEL_COG, count);
			case 's' -> stack(ModItems.STEEL_GEARBOX, count);
			case 'n' -> stack(ModItems.SCRANTONUM_NUGGET, count);
			case 'R' -> stack(ModItems.REDSTONE_JEWEL, count);
			case 'G' -> stack(ModItems.GOLD_JEWEL, count);
			case 'B' -> stack(ModItems.ELECTRONUM_BATTERY, 1);
			case 'I' -> stack(Items.IRON_INGOT, count);
			case 'X' -> stack(Items.IRON_BLOCK, count);
			case 'C' -> stack(ModItems.SCRANTONUM_COG, count);
			case 'o' -> stack(ModItems.GOLD_COIL, count);
			case 'u' -> stack(ModItems.COPPER_COIL, count);
			case 'M' -> stack(ModItems.BASIC_MACHINE_CORE, count);
			case 'd' -> stack(Items.DIAMOND, count);
			case 'l' -> stack(Items.GLASS, count);
			case 'h' -> stack(ModItems.BLURITE_INGOT, count);
			case 'i' -> stack(Items.INK_SAC, count);
			case 'f' -> stack(Items.FEATHER, count);
			case 'a' -> stack(Items.BOOK, count);
			case 'm' -> stack(ModItems.BLUE_ENERGY_MOTE, count);
			case 'P' -> stack(ModItems.COMPLEX_MACHINE_CORE, count);
			case 'U' -> named("encoded_blurite_ingot", count);
			case '2' -> stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_2, count);
			case '3' -> stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_3, count);
			case '4' -> stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_4, count);
			case 'p' -> named("encoded_copper_ingot", count);
			case 'q' -> named("hyper_compressed_iron_sheet", count);
			case '5' -> stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_5, count);
			case 'D' -> stack(ModItems.DIAMOND_JEWEL, count);
			case 'Q' -> stack(ModItems.QUANTUM_COIL, count);
			case 'y' -> named("encoded_gold_ingot", count);
			case 'z' -> named("hyper_compressed_scrantonum_sheet", count);
			case 'O' -> named("encoded_obsidian", count);
			case '6' -> stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_6, count);
			case '7' -> stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_7, count);
			case 'L' -> stack(Items.LAVA_BUCKET, 1);
			case 'j' -> stack(ModItems.ELECTRONIC_PLATING, count);
			case 't' -> stack(Items.TNT, count);
			case 'x' -> stack(ModItems.DURABLE_PLATING, count);
			case 'e' -> named("encoded_electronum_ingot", count);
			case 'K' -> named("hyper_compressed_copper_sheet", count);
			case 'w' -> named("hyper_compressed_carbon_steel_sheet", count);
			default -> ItemStack.EMPTY;
		};
	}

	/** The sheets and encoded items have no constants. */
	static ItemStack named(String item, int count) { return stack(net.minecraft.registry.Registries.ITEM.get(org.devines.paratech.Paratech.id(item)), count); }

	/** Awake or not, it does nothing: only something to record. */
	static MobEntity monster(Rig rig, EntityType<? extends MobEntity> type, int f, int r) {
		BlockPos at = rig.at(f, r, 0);
		MobEntity mob = type.create(rig.world, SpawnReason.COMMAND);
		mob.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, rig.forward.getOpposite().getPositiveHorizontalDegrees(), 0);
		mob.setAiDisabled(true);
		mob.setSilent(true);
		mob.setPersistent();
		rig.world.spawnEntity(mob);
		return mob;
	}

	/** A Processing Experiment 2 and all that belongs round it, not yet taken into use. */
	static void processing2(net.minecraft.server.world.ServerWorld world, BlockPos at, net.minecraft.util.math.Direction door) {
		world.setBlockState(at, ModBlocks.PROCESSING_EXPERIMENT_2.getDefaultState());
		for (ProcessingStructure.Spot s : ProcessingStructure.spots(door)) {
			BlockState state = ProcessingStructure.example(s.part(), door);
			world.setBlockState(at.add(s.offset()), s.part() == ProcessingStructure.Part.TRAPDOOR ? state.with(net.minecraft.block.TrapdoorBlock.OPEN, true) : state);
		}
	}

	/** An Iron Heart Core at {@code at} and all that belongs round it, not yet running; the first so many of its frames rusted. */
	static void ironHeart(net.minecraft.server.world.ServerWorld world, BlockPos at, net.minecraft.util.math.Direction.Axis axis, int rusted) {
		world.setBlockState(at, ModBlocks.IRON_HEART_CORE.getDefaultState());
		for (IronHeartStructure.Spot s : IronHeartStructure.spots(axis)) {
			BlockState state = IronHeartStructure.example(s.part());
			world.setBlockState(at.add(s.offset()), s.part() == IronHeartStructure.Part.FRAME ? state.with(IronSheetFrameBlock.RUSTED, rusted-- > 0) : state, Block.NOTIFY_LISTENERS);
		}
		for (IronHeartStructure.Spot s : IronHeartStructure.spots(axis)) if (s.part() == IronHeartStructure.Part.BARS) world.setBlockState(at.add(s.offset()), Block.postProcessState(world.getBlockState(at.add(s.offset())), world, at.add(s.offset())), Block.NOTIFY_LISTENERS);
	}

	/** A running one, a hollow toward the player. */
	private static void heart(Rig rig, int rusted) {
		rig.clear(1, 11, -5, 5, 8);
		ironHeart(rig.world, rig.at(7, 0, 2), rig.forward.getAxis(), rusted);
		rig.be(7, 0, 2, IronHeartCoreBlockEntity.class).activate(rig.world, rig.forward.getAxis());
	}

	/** A pig spawner, so nobody gets hurt. */
	private static void spawner(Rig rig, int f, int r) {
		rig.set(f, r, 0, Blocks.SPAWNER);
		rig.be(f, r, 0, MobSpawnerBlockEntity.class).setEntityType(EntityType.PIG, rig.world.getRandom());
	}

	static void chest(Rig rig, int f, int r, ItemStack... stacks) {
		rig.set(f, r, 0, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, rig.forward.getOpposite()));
		for (int i = 0; i < stacks.length; i++) rig.be(f, r, 0, ChestBlockEntity.class).setStack(i, stacks[i]);
	}

	/** Make the tube's left (or right) end extract. */
	static void extract(Rig rig, int f, int r, boolean left) {
		rig.world.setBlockState(rig.at(f, r, 0), rig.get(f, r, 0).with(TubeBlock.ENDS.get(left ? rig.right.getOpposite() : rig.right), TubeEnd.EXTRACT));
	}

	private Rigs() {}
}
