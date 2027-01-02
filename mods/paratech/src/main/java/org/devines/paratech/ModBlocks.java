package org.devines.paratech;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.object.builder.v1.world.poi.PointOfInterestHelper;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.world.poi.PointOfInterestType;
import org.devines.paratech.bridge.BridgeBlock;
import org.devines.paratech.bridge.BridgeKind;
import org.devines.paratech.bridge.ItemBridgeBlockEntity;
import org.devines.paratech.bridge.PowerBridgeBlockEntity;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.heart.IronHeartCoreBlock;
import org.devines.paratech.heart.IronHeartCoreBlockEntity;
import org.devines.paratech.heart.IronSheetFrameBlock;
import org.devines.paratech.machine.AlloyFurnaceBlock;
import org.devines.paratech.machine.AlloyFurnaceBlockEntity;
import org.devines.paratech.machine.AlloyMachineBlockEntity;
import org.devines.paratech.machine.BatteryBankBlock;
import org.devines.paratech.machine.BatteryBankBlockEntity;
import org.devines.paratech.machine.BreakingMachineBlock;
import org.devines.paratech.machine.BreakingMachineBlockEntity;
import org.devines.paratech.machine.ConverterBlockEntity;
import org.devines.paratech.machine.CrafterBlockEntity;
import org.devines.paratech.machine.CreativeGeneratorBlockEntity;
import org.devines.paratech.machine.DamageMachineBlock;
import org.devines.paratech.machine.DamageMachineBlockEntity;
import org.devines.paratech.machine.DrugMachineBlock;
import org.devines.paratech.machine.DrugMachineBlockEntity;
import org.devines.paratech.machine.FacingPoweredBlock;
import org.devines.paratech.machine.FurnaceMachineBlock;
import org.devines.paratech.machine.FurnaceMachineBlockEntity;
import org.devines.paratech.machine.GatewayBlock;
import org.devines.paratech.machine.GatewayBlockEntity;
import org.devines.paratech.machine.LitPoweredBlock;
import org.devines.paratech.machine.HandiworkMachineBlock;
import org.devines.paratech.machine.HandiworkMachineBlockEntity;
import org.devines.paratech.machine.MachineBlock;
import org.devines.paratech.machine.PerpetualMotionBlock;
import org.devines.paratech.machine.PerpetualMotionBlockEntity;
import org.devines.paratech.machine.PlacingMachineBlockEntity;
import org.devines.paratech.machine.PoweredBlock;
import org.devines.paratech.machine.ProcessingExperiment2Block;
import org.devines.paratech.machine.ProcessingExperiment2BlockEntity;
import org.devines.paratech.machine.ProcessingExperimentBlock;
import org.devines.paratech.machine.ProcessingExperimentBlockEntity;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.devines.paratech.machine.SpawnerGeneratorBlock;
import org.devines.paratech.machine.SpawnerGeneratorBlockEntity;
import org.devines.paratech.memetic.Cognitohazard;
import org.devines.paratech.memetic.GlyphBlock;
import org.devines.paratech.memetic.GlyphExperimentBlock;
import org.devines.paratech.memetic.GlyphExperimentBlockEntity;
import org.devines.paratech.thaumaturgy.ThaumaturgyExperimentBlock;
import org.devines.paratech.thaumaturgy.ThaumaturgyExperimentBlockEntity;
import org.devines.paratech.storage.StorageBlock;
import org.devines.paratech.storage.StorageBlockEntity;
import org.devines.paratech.thaumaturgy.OrangeMote;
import org.devines.paratech.thaumaturgy.ResidueBlock;
import org.devines.paratech.thaumaturgy.ThaumaturgyExperiment2Block;
import org.devines.paratech.thaumaturgy.ThaumaturgyExperiment2BlockEntity;
import org.devines.paratech.tube.TubeBlock;
import org.devines.paratech.tube.TubeBlockEntity;
import org.devines.paratech.power.ElectronumWireBlock;
import org.devines.paratech.world.GatewayResidue;
import org.devines.paratech.world.ObeliskBlock;
import org.devines.paratech.world.SpatialLoopBlock;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

public final class ModBlocks {
	// ---- drones: diamond tier (tag); a diamond pickaxe takes 20 s to crack shell (30 h / 8 ticks), and about one for components ----
	private static final float SHELL = 320 / 3f;
	public static final Block DRONE_SHELL = register("drone_shell", Block::new, shell());
	public static final Block DRONE_SHELL_RIDGE = register("drone_shell_ridge", Block::new, shell()), VENTED_DRONE_SHELL = register("vented_drone_shell", Block::new, shell()),
		SCORCHED_DRONE_SHELL = register("scorched_drone_shell", Block::new, shell()), DEEPSLATE_EMBEDDED_DRONE_SHELL = register("deepslate_embedded_drone_shell", Block::new, shell());
	public static final Block DRONE_COMPONENT = register("drone_component", Block::new, component());
	public static final Block DRONE_COMPONENT_CORE = register("drone_component_core", Block::new, component()), DRONE_COMPONENT_CONDUIT = register("drone_component_conduit", Block::new, component()),
		DEEPSLATE_EMBEDDED_DRONE_COMPONENT = register("deepslate_embedded_drone_component", Block::new, component());
	public static final Block ELECTRONUM_BLOCK = register("electronum_block", Block::new, metal(MapColor.YELLOW).strength(5f, 6f));
	public static final Block CARBON_STEEL_BLOCK = register("carbon_steel_block", Block::new, metal(MapColor.GRAY).strength(5f, 6f));
	public static final Block BLURITE_BLOCK = register("blurite_block", Block::new, metal(MapColor.LIGHT_BLUE).strength(5f, 6f));
	public static final Block SCRANTONUM_BLOCK = register("scrantonum_block", Block::new, metal(MapColor.PALE_YELLOW).strength(5f, 6f));
	public static final Block BALANCE_BLOCK = register("balance_block", Block::new, metal(MapColor.WHITE).strength(5f, 6f));

	/** Ingredients that can be built with. */
	public static final Block IRON_GEARBOX_FRAME = register("iron_gearbox_frame", Block::new, metal(MapColor.IRON_GRAY).strength(5f, 6f)), STEEL_GEARBOX_FRAME = register("steel_gearbox_frame", Block::new, metal(MapColor.GRAY).strength(5f, 6f));

	/** To build with. The heavy one stands up to any explosion as obsidian does, and to withers (tag {@code minecraft:wither_immune}). */
	public static final Block LIGHT_CONTAINMENT_BLOCK = register("light_containment_block", Block::new, metal(MapColor.WHITE).strength(3f, 6f)), HEAVY_CONTAINMENT_BLOCK = register("heavy_containment_block", Block::new, metal(MapColor.GRAY).strength(25f, 1200f));

	/** The Iron Heart: its frames, which rust, and what goes in the middle ({@code heart/IronHeartStructure}). */
	public static final Block IRON_SHEET_FRAME = register("iron_sheet_frame", IronSheetFrameBlock::new, metal(MapColor.IRON_GRAY).strength(2f, 6f)), IRON_HEART_CORE = register("iron_heart_core", IronHeartCoreBlock::new, open(MapColor.IRON_GRAY).strength(5f, 6f));
	public static final BlockEntityType<IronHeartCoreBlockEntity> IRON_HEART_CORE_BE = be("iron_heart_core", IronHeartCoreBlockEntity::new, IRON_HEART_CORE);

	public static final Block ALLOY_FURNACE = register("alloy_furnace", s -> new AlloyFurnaceBlock(s, () -> ModBlocks.ALLOY_FURNACE_BE), metal(MapColor.GRAY).strength(3.5f).luminance(s -> s.get(AlloyFurnaceBlock.LIT) ? 13 : 0));
	public static final Block RECONSTITUTION_TABLE = register("reconstitution_table", s -> new MachineBlock(s, () -> ModBlocks.RECONSTITUTION_TABLE_BE), open(MapColor.IRON_GRAY).strength(3.5f));
	public static final Block CRAFTING_MACHINE = register("crafting_machine", s -> new FacingPoweredBlock(s, () -> ModBlocks.CRAFTING_MACHINE_BE), metal(MapColor.GRAY).strength(3.5f));
	public static final Block RECONSTITUTION_MACHINE = register("reconstitution_machine", s -> new FacingPoweredBlock(s, () -> ModBlocks.RECONSTITUTION_MACHINE_BE), open(MapColor.GRAY).strength(3.5f));

	public static final Block ALLOY_MACHINE = register("alloy_machine", s -> new LitPoweredBlock(s, () -> ModBlocks.ALLOY_MACHINE_BE), metal(MapColor.GRAY).strength(3.5f).luminance(s -> s.get(AlloyFurnaceBlock.LIT) ? 13 : 0));
	public static final Block BREAKING_MACHINE = register("breaking_machine", s -> new BreakingMachineBlock(s, () -> ModBlocks.BREAKING_MACHINE_BE), metal(MapColor.GRAY).strength(3.5f));

	public static final Block HYPER_COMPRESSION_MACHINE = register("hyper_compression_machine", s -> new LitPoweredBlock(s, () -> ModBlocks.HYPER_COMPRESSION_MACHINE_BE), metal(MapColor.GRAY).strength(3.5f).luminance(s -> s.get(AlloyFurnaceBlock.LIT) ? 7 : 0));
	public static final Block MATERIAL_ENCODING_MACHINE = register("material_encoding_machine", s -> new LitPoweredBlock(s, () -> ModBlocks.MATERIAL_ENCODING_MACHINE_BE), metal(MapColor.GRAY).strength(3.5f).luminance(s -> s.get(AlloyFurnaceBlock.LIT) ? 7 : 0));
	public static final Block PROCESSING_EXPERIMENT = register("processing_experiment", s -> new ProcessingExperimentBlock(s, () -> ModBlocks.PROCESSING_EXPERIMENT_BE), open(MapColor.IRON_GRAY).strength(3.5f)
		.luminance(s -> switch (s.get(ProcessingExperimentBlock.STAGE)) { case SOURCE -> 11; case WORKING -> 5; default -> 0; }));
	public static final Block PROCESSING_EXPERIMENT_2 = register("processing_experiment_2", s -> new ProcessingExperiment2Block(s, () -> ModBlocks.PROCESSING_EXPERIMENT_2_BE), open(MapColor.ORANGE).strength(3.5f)
		.luminance(s -> switch (s.get(ProcessingExperiment2Block.STAGE)) { case CHARGED -> 11; case FORMED -> 5; default -> 0; }));
	/** What the second processing experiment makes. A diamond pickaxe takes a minute for Mekhanite, a wooden one four. */
	public static final Block ENCODED_SCRAP = register("encoded_scrap", Block::new, metal(MapColor.GRAY).strength(3f, 6f)), MEKHANITE_BLOCK = register("mekhanite_block", Block::new, metal(MapColor.GOLD).strength(320f, 1200f));
	/** A signal stays in it: a button on it that has it click a door mustn't open that door too. */
	public static final Block HANDIWORK_MACHINE = register("handiwork_machine", s -> new HandiworkMachineBlock(s, () -> ModBlocks.HANDIWORK_MACHINE_BE), metal(MapColor.GRAY).strength(3.5f).solidBlock((state, view, pos) -> false).luminance(s -> s.get(AlloyFurnaceBlock.LIT) ? 7 : 0));
	public static final Block FURNACE_MACHINE = register("furnace_machine", s -> new FurnaceMachineBlock(s, () -> ModBlocks.FURNACE_MACHINE_BE), metal(MapColor.GRAY).strength(3.5f).luminance(s -> s.get(AlloyFurnaceBlock.LIT) ? 13 : 0));
	public static final Block DRUG_MACHINE = register("drug_machine", s -> new DrugMachineBlock(s, () -> ModBlocks.DRUG_MACHINE_BE), metal(MapColor.GRAY).strength(3.5f).luminance(s -> s.get(AlloyFurnaceBlock.LIT) ? 7 : 0));
	public static final Block GLYPH_EXPERIMENT = register("glyph_experiment", s -> new GlyphExperimentBlock(s, () -> ModBlocks.GLYPH_EXPERIMENT_BE), open(MapColor.BLACK).strength(3.5f).luminance(s -> s.get(GlyphExperimentBlock.LIT) ? 10 : 0));
	public static final Block THAUMATURGY_EXPERIMENT = register("thaumaturgy_experiment", s -> new ThaumaturgyExperimentBlock(s, () -> ModBlocks.THAUMATURGY_EXPERIMENT_BE), open(MapColor.DARK_AQUA).strength(3.5f).luminance(s -> s.get(ThaumaturgyExperimentBlock.LIT) ? 15 : 0));
	/** The same block as the breaking machine, around another block entity. */
	public static final Block PLACING_MACHINE = register("placing_machine", s -> new BreakingMachineBlock(s, () -> ModBlocks.PLACING_MACHINE_BE), metal(MapColor.GRAY).strength(3.5f));

	public static final Block DAMAGE_MACHINE = register("damage_machine", s -> new DamageMachineBlock(s, () -> ModBlocks.DAMAGE_MACHINE_BE), metal(MapColor.GRAY).strength(3.5f));

	public static final Block ELECTRONUM_BATTERY_BANK = register("electronum_battery_bank", s -> new BatteryBankBlock(s, () -> ModBlocks.ELECTRONUM_BATTERY_BANK_BE, Rf.BANK_MAX), open(MapColor.YELLOW).strength(3.5f));
	public static final Block ELECTRONUM_BATTERY_BANK_2 = register("electronum_battery_bank_2", s -> new BatteryBankBlock(s, () -> ModBlocks.ELECTRONUM_BATTERY_BANK_BE, Rf.BANK_2_MAX), open(MapColor.YELLOW).strength(3.5f));
	public static final Block ITEM_BRIDGE = register("item_bridge", s -> new BridgeBlock(s, () -> ModBlocks.ITEM_BRIDGE_BE, BridgeKind.ITEM), open(MapColor.LIGHT_BLUE).strength(3.5f));
	public static final Block POWER_BRIDGE = register("power_bridge", s -> new BridgeBlock(s, () -> ModBlocks.POWER_BRIDGE_BE, BridgeKind.POWER), open(MapColor.YELLOW).strength(3.5f));
	public static final Block PERPETUAL_MOTION_GENERATOR_1 = motion("perpetual_motion_generator_1", MapColor.STONE_GRAY, Rf.MOTION_PER_TICK, AnomalyData.PERPETUAL_MOTION_2);
	public static final Block PERPETUAL_MOTION_GENERATOR_2 = motion("perpetual_motion_generator_2", MapColor.IRON_GRAY, Rf.MOTION_2_PER_TICK, AnomalyData.PERPETUAL_MOTION_3);
	public static final Block PERPETUAL_MOTION_GENERATOR_3 = motion("perpetual_motion_generator_3", MapColor.GOLD, Rf.MOTION_3_PER_TICK, AnomalyData.PERPETUAL_MOTION_4);
	public static final Block PERPETUAL_MOTION_GENERATOR_4 = motion("perpetual_motion_generator_4", MapColor.BLACK, Rf.MOTION_4_PER_TICK, AnomalyData.PERPETUAL_MOTION_5);
	public static final Block PERPETUAL_MOTION_GENERATOR_5 = motion("perpetual_motion_generator_5", MapColor.ORANGE, Rf.MOTION_5_PER_TICK, AnomalyData.PERPETUAL_MOTION_6);
	public static final Block PERPETUAL_MOTION_GENERATOR_6 = motion("perpetual_motion_generator_6", MapColor.DARK_GREEN, Rf.MOTION_6_PER_TICK, AnomalyData.PERPETUAL_MOTION_7);
	public static final Block PERPETUAL_MOTION_GENERATOR_7 = motion("perpetual_motion_generator_7", MapColor.BRIGHT_RED, Rf.MOTION_7_PER_TICK, AnomalyData.PERPETUAL_MOTION_8);
	public static final Block PERPETUAL_MOTION_GENERATOR_8 = motion("perpetual_motion_generator_8", MapColor.SPRUCE_BROWN, Rf.MOTION_8_PER_TICK, AnomalyData.PERPETUAL_MOTION_9);
	/** For testing: no recipe, and in survival it can be neither broken nor picked up. */
	public static final Block CREATIVE_GENERATOR = register("creative_generator", s -> new FacingPoweredBlock(s, () -> ModBlocks.CREATIVE_GENERATOR_BE), open(MapColor.MAGENTA).strength(-1f, 3_600_000f).dropsNothing());
	public static final Block SPAWNER_GENERATOR = register("spawner_generator", s -> new SpawnerGeneratorBlock(s, () -> ModBlocks.SPAWNER_GENERATOR_BE), open(MapColor.GRAY).strength(3.5f).luminance(s -> s.get(SpawnerGeneratorBlock.ACTIVE) ? 7 : 0));

	public static final Block GATEWAY_EXPERIMENT = register("gateway_experiment", s -> new GatewayBlock(s, () -> ModBlocks.GATEWAY_EXPERIMENT_BE), AbstractBlock.Settings.create().mapColor(MapColor.OAK_TAN).sounds(BlockSoundGroup.WOOD).strength(2.5f).nonOpaque());

	public static final Block SLOT_CONTAINER = register("slot_container", s -> new StorageBlock(s, StorageBlock.Kind.SLOT), metal(MapColor.BROWN).strength(2.5f));
	public static final Block CATALOG_CONTAINER = register("catalog_container", s -> new StorageBlock(s, StorageBlock.Kind.CATALOG), metal(MapColor.BROWN).strength(3f));
	public static final Block BARREL_CONTAINER = register("barrel_container", s -> new StorageBlock(s, StorageBlock.Kind.BARREL), metal(MapColor.IRON_GRAY).strength(3f));
	public static final Block ITEM_TUBE = register("item_tube", TubeBlock::new, metal(MapColor.LIGHT_GRAY).strength(0.6f).nonOpaque().solidBlock((s, w, p) -> false));

	/** Hides what moves through it; crafted from an item tube and back. */
	public static final Block OPAQUE_ITEM_TUBE = register("opaque_item_tube", TubeBlock::new, metal(MapColor.GRAY).strength(0.6f).nonOpaque().solidBlock((s, w, p) -> false));
	public static final Block ELECTRONUM_WIRE = register("electronum_wire", ElectronumWireBlock::new, metal(MapColor.YELLOW).strength(0.6f).nonOpaque().solidBlock((s, w, p) -> false));

	// ---- the basalt obelisk: blocks that go unnoticed. No items; broken, they are ordinary basalt ----
	public static final Block OBELISK_BASALT = bare("obelisk_basalt", ObeliskBlock::new, unnoticed()), OBELISK_GLYPH = bare("obelisk_glyph", ObeliskBlock::new, unnoticed());
	public static final Block OBELISK_BASALT_STAIRS = bare("obelisk_basalt_stairs", ObeliskBlock.Stairs::new, unnoticed());
	/** Deep in the middle, so clients know where the obelisk is. */
	public static final Block OBELISK_HEART = bare("obelisk_heart", ObeliskBlock.Heart::new, unnoticed().strength(-1f, 3_600_000f).dropsNothing());

	/** The invisible, looping stretch of a paraspatial staircase. No item: it exists only there. */
	public static final Block SPATIAL_LOOP = Registry.register(Registries.BLOCK, key("spatial_loop"), new SpatialLoopBlock(AbstractBlock.Settings.create()
		.registryKey(key("spatial_loop")).strength(-1f, 3_600_000f).noCollision().nonOpaque().dropsNothing().allowsSpawning((s, w, p, t) -> false).pistonBehavior(PistonBehavior.BLOCK)));

	public static final Block THAUMATURGY_EXPERIMENT_2 = register("thaumaturgy_experiment_2", s -> new ThaumaturgyExperiment2Block(s, () -> ModBlocks.THAUMATURGY_EXPERIMENT_2_BE), open(MapColor.ORANGE).strength(3.5f).luminance(s -> s.get(ThaumaturgyExperiment2Block.LIT) ? 15 : 4));
	/** What its explosion leaves in the air. No items, and only creative players can break them. */
	public static final Block GLITCHED_RESIDUE = bare("glitched_residue", s -> new ResidueBlock(s, true), residue(MapColor.CYAN)), THAUMIC_RESIDUE = bare("thaumic_residue", s -> new ResidueBlock(s, false), residue(MapColor.PURPLE));

	/** One for each cognitohazard that has a glyph, in the enum's order. Only creative players can break them, or have them as items. */
	public static final List<Block> GLYPHS = Arrays.stream(Cognitohazard.values()).filter(h -> h.glyph).map(h -> register(h.glyphName(), s -> new GlyphBlock(s, h), AbstractBlock.Settings.create().mapColor(MapColor.CLEAR)
		.sounds(BlockSoundGroup.STONE).strength(-1f, 3_600_000f).noCollision().nonOpaque().dropsNothing().pistonBehavior(PistonBehavior.BLOCK))).toList();

	/** The glyphs of one class. */
	public static List<Block> glyphs(char hazardClass) { return GLYPHS.stream().filter(b -> ((GlyphBlock) b).hazard.hazardClass == hazardClass).toList(); }

	/** Makes the world keep a list of where glyphs are, so that nobody has to search for them. */
	public static final PointOfInterestType GLYPH_POI = PointOfInterestHelper.register(Paratech.id("glyph"), 0, 1, GLYPHS.toArray(Block[]::new));

	/** What is special enough to be seen into: a frame or a stand around something that glows or turns, not a painted cube (tools/gen_paratech_models.py). Never opaque. */
	public static final List<Block> OPENWORK = List.of(ITEM_BRIDGE, POWER_BRIDGE, PERPETUAL_MOTION_GENERATOR_1, PERPETUAL_MOTION_GENERATOR_2, PERPETUAL_MOTION_GENERATOR_3, PERPETUAL_MOTION_GENERATOR_4,
		PERPETUAL_MOTION_GENERATOR_5, PERPETUAL_MOTION_GENERATOR_6, PERPETUAL_MOTION_GENERATOR_7, PERPETUAL_MOTION_GENERATOR_8, ELECTRONUM_BATTERY_BANK, ELECTRONUM_BATTERY_BANK_2, CREATIVE_GENERATOR, GATEWAY_EXPERIMENT, RECONSTITUTION_TABLE, RECONSTITUTION_MACHINE,
		THAUMATURGY_EXPERIMENT, THAUMATURGY_EXPERIMENT_2, GLYPH_EXPERIMENT, PROCESSING_EXPERIMENT, PROCESSING_EXPERIMENT_2, SPAWNER_GENERATOR);

	public static final BlockEntityType<?> ALLOY_FURNACE_BE = be("alloy_furnace", AlloyFurnaceBlockEntity::new, ALLOY_FURNACE);
	public static final BlockEntityType<?> RECONSTITUTION_TABLE_BE = be("reconstitution_table", ReconstitutionTableBlockEntity::new, RECONSTITUTION_TABLE);
	public static final BlockEntityType<?> CRAFTING_MACHINE_BE = be("crafting_machine", CrafterBlockEntity::crafting, CRAFTING_MACHINE);
	public static final BlockEntityType<?> RECONSTITUTION_MACHINE_BE = be("reconstitution_machine", CrafterBlockEntity::reconstitution, RECONSTITUTION_MACHINE);
	public static final BlockEntityType<?> ELECTRONUM_BATTERY_BANK_BE = be("electronum_battery_bank", BatteryBankBlockEntity::new, ELECTRONUM_BATTERY_BANK, ELECTRONUM_BATTERY_BANK_2);
	public static final BlockEntityType<ItemBridgeBlockEntity> ITEM_BRIDGE_BE = be("item_bridge", ItemBridgeBlockEntity::new, ITEM_BRIDGE);
	public static final BlockEntityType<PowerBridgeBlockEntity> POWER_BRIDGE_BE = be("power_bridge", PowerBridgeBlockEntity::new, POWER_BRIDGE);
	/** All the generators; the name is from when there was one, and saved worlds have it. */
	public static final BlockEntityType<?> PERPETUAL_MOTION_BE = be("perpetual_motion_generator_1", PerpetualMotionBlockEntity::new,
		PERPETUAL_MOTION_GENERATOR_1, PERPETUAL_MOTION_GENERATOR_2, PERPETUAL_MOTION_GENERATOR_3, PERPETUAL_MOTION_GENERATOR_4, PERPETUAL_MOTION_GENERATOR_5, PERPETUAL_MOTION_GENERATOR_6, PERPETUAL_MOTION_GENERATOR_7, PERPETUAL_MOTION_GENERATOR_8);
	public static final BlockEntityType<?> CREATIVE_GENERATOR_BE = be("creative_generator", CreativeGeneratorBlockEntity::new, CREATIVE_GENERATOR);
	public static final BlockEntityType<?> ALLOY_MACHINE_BE = be("alloy_machine", AlloyMachineBlockEntity::new, ALLOY_MACHINE);
	public static final BlockEntityType<?> BREAKING_MACHINE_BE = be("breaking_machine", BreakingMachineBlockEntity::new, BREAKING_MACHINE);
	public static final BlockEntityType<?> HYPER_COMPRESSION_MACHINE_BE = be("hyper_compression_machine", ConverterBlockEntity::compression, HYPER_COMPRESSION_MACHINE);
	public static final BlockEntityType<?> MATERIAL_ENCODING_MACHINE_BE = be("material_encoding_machine", ConverterBlockEntity::encoding, MATERIAL_ENCODING_MACHINE);
	public static final BlockEntityType<ProcessingExperimentBlockEntity> PROCESSING_EXPERIMENT_BE = be("processing_experiment", ProcessingExperimentBlockEntity::new, PROCESSING_EXPERIMENT);
	public static final BlockEntityType<ProcessingExperiment2BlockEntity> PROCESSING_EXPERIMENT_2_BE = be("processing_experiment_2", ProcessingExperiment2BlockEntity::new, PROCESSING_EXPERIMENT_2);
	public static final BlockEntityType<?> SPAWNER_GENERATOR_BE = be("spawner_generator", SpawnerGeneratorBlockEntity::new, SPAWNER_GENERATOR);
	public static final BlockEntityType<?> GATEWAY_EXPERIMENT_BE = be("gateway_experiment", GatewayBlockEntity::new, GATEWAY_EXPERIMENT);
	public static final BlockEntityType<?> HANDIWORK_MACHINE_BE = be("handiwork_machine", HandiworkMachineBlockEntity::new, HANDIWORK_MACHINE);
	public static final BlockEntityType<?> FURNACE_MACHINE_BE = be("furnace_machine", FurnaceMachineBlockEntity::new, FURNACE_MACHINE);
	public static final BlockEntityType<?> PLACING_MACHINE_BE = be("placing_machine", PlacingMachineBlockEntity::new, PLACING_MACHINE);
	public static final BlockEntityType<DamageMachineBlockEntity> DAMAGE_MACHINE_BE = be("damage_machine", DamageMachineBlockEntity::new, DAMAGE_MACHINE);
	public static final BlockEntityType<DrugMachineBlockEntity> DRUG_MACHINE_BE = be("drug_machine", DrugMachineBlockEntity::new, DRUG_MACHINE);
	public static final BlockEntityType<GlyphExperimentBlockEntity> GLYPH_EXPERIMENT_BE = be("glyph_experiment", GlyphExperimentBlockEntity::new, GLYPH_EXPERIMENT);
	public static final BlockEntityType<ThaumaturgyExperimentBlockEntity> THAUMATURGY_EXPERIMENT_BE = be("thaumaturgy_experiment", ThaumaturgyExperimentBlockEntity::new, THAUMATURGY_EXPERIMENT);
	public static final BlockEntityType<ThaumaturgyExperiment2BlockEntity> THAUMATURGY_EXPERIMENT_2_BE = be("thaumaturgy_experiment_2", ThaumaturgyExperiment2BlockEntity::new, THAUMATURGY_EXPERIMENT_2);
	public static final EntityType<GatewayResidue> GATEWAY_RESIDUE = residue();
	public static final EntityType<OrangeMote> ORANGE_MOTE = orangeMote();
	public static final BlockEntityType<StorageBlockEntity> STORAGE_BE = be("storage", StorageBlockEntity::new, SLOT_CONTAINER, CATALOG_CONTAINER, BARREL_CONTAINER);
	public static final BlockEntityType<TubeBlockEntity> ITEM_TUBE_BE = be("item_tube", TubeBlockEntity::new, ITEM_TUBE, OPAQUE_ITEM_TUBE);
	public static final BlockEntityType<ObeliskBlock.HeartEntity> OBELISK_HEART_BE = be("obelisk_heart", ObeliskBlock.HeartEntity::new, OBELISK_HEART);

	private static AbstractBlock.Settings metal(MapColor color) { return AbstractBlock.Settings.create().mapColor(color).sounds(BlockSoundGroup.METAL).requiresTool(); }

	/** One of {@link #OPENWORK}: light and sight go through, but it stays a solid cube to redstone, wires, torches, mobs and whoever is stuck in it, as those go by its shape. */
	private static AbstractBlock.Settings open(MapColor color) { return metal(color).nonOpaque(); }

	private static AbstractBlock.Settings shell() { return metal(MapColor.PALE_YELLOW).strength(SHELL, 1200f); }
	private static AbstractBlock.Settings component() { return metal(MapColor.BROWN).strength(6f, 600f); }
	/** Not opaque, so the ground behind it is still drawn while it goes unnoticed; clear on maps. */
	private static AbstractBlock.Settings unnoticed() { return AbstractBlock.Settings.create().mapColor(MapColor.CLEAR).sounds(BlockSoundGroup.BASALT).requiresTool().strength(1.5f, 6f).nonOpaque(); }

	private static Block motion(String name, MapColor color, int perTick, AnomalyData data) { return register(name, s -> new PerpetualMotionBlock(s, () -> ModBlocks.PERPETUAL_MOTION_BE, perTick, data), open(color).strength(3.5f)); }

	private static RegistryKey<Block> key(String name) { return RegistryKey.of(RegistryKeys.BLOCK, Paratech.id(name)); }

	private static EntityType<GatewayResidue> residue() {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Paratech.id("gateway_residue"));
		return Registry.register(Registries.ENTITY_TYPE, key, EntityType.Builder.<GatewayResidue>create(GatewayResidue::new, SpawnGroup.MISC).dimensions(0.6f, 1.8f).makeFireImmune().dropsNothing().build(key));
	}

	private static EntityType<OrangeMote> orangeMote() {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Paratech.id("orange_mote"));
		return Registry.register(Registries.ENTITY_TYPE, key, EntityType.Builder.<OrangeMote>create(OrangeMote::new, SpawnGroup.MISC).dimensions(0.8f, 0.8f).maxTrackingRange(10).makeFireImmune().dropsNothing().build(key));
	}

	private static AbstractBlock.Settings residue(MapColor color) {
		return AbstractBlock.Settings.create().mapColor(color).sounds(BlockSoundGroup.SCULK_VEIN).strength(-1f, 3_600_000f).noCollision().nonOpaque().ticksRandomly().dropsNothing().pistonBehavior(PistonBehavior.BLOCK);
	}

	/** A block that has no item. */
	private static Block bare(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings) {
		return Registry.register(Registries.BLOCK, key(name), factory.apply(settings.registryKey(key(name))));
	}

	/** A block and its block item. */
	private static Block register(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings) {
		Block block = Registry.register(Registries.BLOCK, key(name), factory.apply(settings.registryKey(key(name))));
		RegistryKey<Item> itemKey = RegistryKey.of(RegistryKeys.ITEM, Paratech.id(name));
		Registry.register(Registries.ITEM, itemKey, new BlockItem(block, new Item.Settings().registryKey(itemKey).useBlockPrefixedTranslationKey()));
		return block;
	}

	private static <T extends BlockEntity> BlockEntityType<T> be(String name, FabricBlockEntityTypeBuilder.Factory<T> factory, Block... blocks) {
		return Registry.register(Registries.BLOCK_ENTITY_TYPE, Paratech.id(name), FabricBlockEntityTypeBuilder.create(factory, blocks).build());
	}

	public static void register() {
		ItemStorage.SIDED.registerForBlockEntity((be, side) -> be.storage, STORAGE_BE);
		FluidStorage.SIDED.registerForBlockEntity((be, side) -> be.tank, DRUG_MACHINE_BE);
		ItemStorage.SIDED.registerForBlockEntity(ProcessingExperimentBlockEntity::storage, PROCESSING_EXPERIMENT_BE);
	}

	private ModBlocks() {}
}
