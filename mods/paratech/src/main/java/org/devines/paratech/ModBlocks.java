package org.devines.paratech;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import org.devines.paratech.machine.AlloyFurnaceBlock;
import org.devines.paratech.machine.AlloyFurnaceBlockEntity;
import org.devines.paratech.machine.BatteryBankBlockEntity;
import org.devines.paratech.machine.CrafterBlockEntity;
import org.devines.paratech.machine.FacingPoweredBlock;
import org.devines.paratech.machine.MachineBlock;
import org.devines.paratech.machine.PerpetualMotionBlockEntity;
import org.devines.paratech.machine.PoweredBlock;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.devines.paratech.machine.SpawnerGeneratorBlock;
import org.devines.paratech.machine.SpawnerGeneratorBlockEntity;
import org.devines.paratech.storage.StorageBlock;
import org.devines.paratech.storage.StorageBlockEntity;
import org.devines.paratech.tube.TubeBlock;
import org.devines.paratech.tube.TubeBlockEntity;
import org.devines.paratech.world.SpatialLoopBlock;

import java.util.function.Function;

public final class ModBlocks {
	// ---- drones: diamond tier (tag), shell slow to mine and components quicker ----
	public static final Block DRONE_SHELL = register("drone_shell", Block::new, metal(MapColor.PALE_YELLOW).strength(25f, 1200f));
	public static final Block DRONE_COMPONENT = register("drone_component", Block::new, metal(MapColor.BROWN).strength(6f, 600f));
	public static final Block ELECTRONUM_BLOCK = register("electronum_block", Block::new, metal(MapColor.YELLOW).strength(5f, 6f));

	public static final Block ALLOY_FURNACE = register("alloy_furnace", s -> new AlloyFurnaceBlock(s, () -> ModBlocks.ALLOY_FURNACE_BE), metal(MapColor.GRAY).strength(3.5f).luminance(s -> s.get(AlloyFurnaceBlock.LIT) ? 13 : 0));
	public static final Block RECONSTITUTION_TABLE = register("reconstitution_table", s -> new MachineBlock(s, () -> ModBlocks.RECONSTITUTION_TABLE_BE), metal(MapColor.IRON_GRAY).strength(3.5f));
	public static final Block CRAFTING_MACHINE = register("crafting_machine", s -> new FacingPoweredBlock(s, () -> ModBlocks.CRAFTING_MACHINE_BE), metal(MapColor.GRAY).strength(3.5f));
	public static final Block RECONSTITUTION_MACHINE = register("reconstitution_machine", s -> new FacingPoweredBlock(s, () -> ModBlocks.RECONSTITUTION_MACHINE_BE), metal(MapColor.GRAY).strength(3.5f));

	public static final Block ELECTRONUM_BATTERY_BANK = register("electronum_battery_bank", s -> new PoweredBlock(s, () -> ModBlocks.ELECTRONUM_BATTERY_BANK_BE), metal(MapColor.YELLOW).strength(3.5f));
	public static final Block PERPETUAL_MOTION_GENERATOR_1 = register("perpetual_motion_generator_1", s -> new PoweredBlock(s, () -> ModBlocks.PERPETUAL_MOTION_GENERATOR_1_BE), metal(MapColor.STONE_GRAY).strength(3.5f));
	public static final Block SPAWNER_GENERATOR = register("spawner_generator", s -> new SpawnerGeneratorBlock(s, () -> ModBlocks.SPAWNER_GENERATOR_BE), metal(MapColor.GRAY).strength(3.5f).luminance(s -> s.get(SpawnerGeneratorBlock.ACTIVE) ? 7 : 0));

	public static final Block SLOT_CONTAINER = register("slot_container", s -> new StorageBlock(s, StorageBlock.Kind.SLOT), metal(MapColor.BROWN).strength(2.5f));
	public static final Block CATALOG_CONTAINER = register("catalog_container", s -> new StorageBlock(s, StorageBlock.Kind.CATALOG), metal(MapColor.BROWN).strength(3f));
	public static final Block BARREL_CONTAINER = register("barrel_container", s -> new StorageBlock(s, StorageBlock.Kind.BARREL), metal(MapColor.IRON_GRAY).strength(3f));
	public static final Block ITEM_TUBE = register("item_tube", TubeBlock::new, metal(MapColor.LIGHT_GRAY).strength(0.6f).nonOpaque().solidBlock((s, w, p) -> false));

	/** The invisible, looping stretch of a paraspatial staircase. No item: it exists only there. */
	public static final Block SPATIAL_LOOP = Registry.register(Registries.BLOCK, key("spatial_loop"), new SpatialLoopBlock(AbstractBlock.Settings.create()
		.registryKey(key("spatial_loop")).strength(-1f, 3_600_000f).noCollision().nonOpaque().dropsNothing().allowsSpawning((s, w, p, t) -> false).pistonBehavior(PistonBehavior.BLOCK)));

	public static final BlockEntityType<?> ALLOY_FURNACE_BE = be("alloy_furnace", AlloyFurnaceBlockEntity::new, ALLOY_FURNACE);
	public static final BlockEntityType<?> RECONSTITUTION_TABLE_BE = be("reconstitution_table", ReconstitutionTableBlockEntity::new, RECONSTITUTION_TABLE);
	public static final BlockEntityType<?> CRAFTING_MACHINE_BE = be("crafting_machine", CrafterBlockEntity::crafting, CRAFTING_MACHINE);
	public static final BlockEntityType<?> RECONSTITUTION_MACHINE_BE = be("reconstitution_machine", CrafterBlockEntity::reconstitution, RECONSTITUTION_MACHINE);
	public static final BlockEntityType<?> ELECTRONUM_BATTERY_BANK_BE = be("electronum_battery_bank", BatteryBankBlockEntity::new, ELECTRONUM_BATTERY_BANK);
	public static final BlockEntityType<?> PERPETUAL_MOTION_GENERATOR_1_BE = be("perpetual_motion_generator_1", PerpetualMotionBlockEntity::new, PERPETUAL_MOTION_GENERATOR_1);
	public static final BlockEntityType<?> SPAWNER_GENERATOR_BE = be("spawner_generator", SpawnerGeneratorBlockEntity::new, SPAWNER_GENERATOR);
	public static final BlockEntityType<StorageBlockEntity> STORAGE_BE = be("storage", StorageBlockEntity::new, SLOT_CONTAINER, CATALOG_CONTAINER, BARREL_CONTAINER);
	public static final BlockEntityType<TubeBlockEntity> ITEM_TUBE_BE = be("item_tube", TubeBlockEntity::new, ITEM_TUBE);

	private static AbstractBlock.Settings metal(MapColor color) { return AbstractBlock.Settings.create().mapColor(color).sounds(BlockSoundGroup.METAL).requiresTool(); }

	private static RegistryKey<Block> key(String name) { return RegistryKey.of(RegistryKeys.BLOCK, Paratech.id(name)); }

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

	public static void register() { ItemStorage.SIDED.registerForBlockEntity((be, side) -> be.storage, STORAGE_BE); }

	private ModBlocks() {}
}
