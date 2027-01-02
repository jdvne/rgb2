package org.devines.rubies;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.ExperienceDroppingBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.intprovider.UniformIntProvider;
import org.devines.rubies.machine.AutoMachiningTableBlock;
import org.devines.rubies.machine.AutoMachiningTableBlockEntity;
import org.devines.rubies.machine.BatteryBufferBlock;
import org.devines.rubies.machine.BatteryBufferBlockEntity;
import org.devines.rubies.machine.BurrMillBlock;
import org.devines.rubies.machine.BurrMillBlockEntity;
import org.devines.rubies.machine.MachiningTableBlock;
import org.devines.rubies.machine.MachiningTableBlockEntity;
import org.devines.rubies.machine.SimpleGeneratorBlock;
import org.devines.rubies.machine.SimpleGeneratorBlockEntity;
import org.devines.rubies.power.CopperDustBlock;

import java.util.function.Function;

public final class ModBlocks {
	public static final Block LITHIUM_ORE = register("lithium_ore", s -> new ExperienceDroppingBlock(UniformIntProvider.create(2, 5), s),
		AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).strength(3f, 3f).sounds(BlockSoundGroup.STONE).requiresTool());
	public static final Block DEEPSLATE_LITHIUM_ORE = register("deepslate_lithium_ore", s -> new ExperienceDroppingBlock(UniformIntProvider.create(2, 5), s),
		AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).strength(4.5f, 3f).sounds(BlockSoundGroup.DEEPSLATE).requiresTool());
	/** Rubies: generated in dense patches (see {@link ModWorld#RUBY_ORE_PATCH}); needs an iron pickaxe, like diamond. */
	public static final Block RUBY_ORE = register("ruby_ore", s -> new ExperienceDroppingBlock(UniformIntProvider.create(3, 7), s),
		AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).strength(3f, 3f).sounds(BlockSoundGroup.STONE).requiresTool());
	public static final Block DEEPSLATE_RUBY_ORE = register("deepslate_ruby_ore", s -> new ExperienceDroppingBlock(UniformIntProvider.create(3, 7), s),
		AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).strength(4.5f, 3f).sounds(BlockSoundGroup.DEEPSLATE).requiresTool());
	/** Sapphires: the same in every way, except that their patches lie higher (see {@link ModWorld#SAPPHIRE_ORE_PATCH}). */
	public static final Block SAPPHIRE_ORE = register("sapphire_ore", s -> new ExperienceDroppingBlock(UniformIntProvider.create(3, 7), s),
		AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).strength(3f, 3f).sounds(BlockSoundGroup.STONE).requiresTool());
	public static final Block DEEPSLATE_SAPPHIRE_ORE = register("deepslate_sapphire_ore", s -> new ExperienceDroppingBlock(UniformIntProvider.create(3, 7), s),
		AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).strength(4.5f, 3f).sounds(BlockSoundGroup.DEEPSLATE).requiresTool());

	/** No block item: placed by the copper dust item (see {@link ModItems#COPPER_DUST}), like redstone. */
	public static final Block COPPER_DUST = Registry.register(Registries.BLOCK, key("copper_dust"), new CopperDustBlock(
		AbstractBlock.Settings.create().registryKey(key("copper_dust")).mapColor(MapColor.ORANGE).noCollision().breakInstantly()
			.sounds(BlockSoundGroup.COPPER).pistonBehavior(PistonBehavior.DESTROY).luminance(CopperDustBlock::light)));

	public static final Block MACHINING_TABLE = register("machining_table", MachiningTableBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.BLUE).strength(2.5f).sounds(BlockSoundGroup.WOOD));
	public static final Block AUTO_MACHINING_TABLE = register("auto_machining_table", AutoMachiningTableBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.BLUE).strength(3f).sounds(BlockSoundGroup.METAL).requiresTool());
	public static final Block SIMPLE_GENERATOR = register("simple_generator", SimpleGeneratorBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.ORANGE).strength(3.5f).sounds(BlockSoundGroup.METAL).requiresTool()
			.luminance(s -> s.get(SimpleGeneratorBlock.LIT) ? 13 : 0));
	public static final Block BURR_MILL = register("burr_mill", BurrMillBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.BROWN).strength(3f).sounds(BlockSoundGroup.STONE).requiresTool());
	public static final Block BATTERY_BUFFER = register("battery_buffer", BatteryBufferBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.BLUE).strength(3f).sounds(BlockSoundGroup.METAL).requiresTool()
			.luminance(s -> s.get(BatteryBufferBlock.CHARGE) * 2));

	public static final BlockEntityType<MachiningTableBlockEntity> MACHINING_TABLE_BE = be("machining_table", FabricBlockEntityTypeBuilder.create(MachiningTableBlockEntity::new, MACHINING_TABLE).build());
	public static final BlockEntityType<AutoMachiningTableBlockEntity> AUTO_MACHINING_TABLE_BE = be("auto_machining_table", FabricBlockEntityTypeBuilder.create(AutoMachiningTableBlockEntity::new, AUTO_MACHINING_TABLE).build());
	public static final BlockEntityType<SimpleGeneratorBlockEntity> SIMPLE_GENERATOR_BE = be("simple_generator", FabricBlockEntityTypeBuilder.create(SimpleGeneratorBlockEntity::new, SIMPLE_GENERATOR).build());
	public static final BlockEntityType<BurrMillBlockEntity> BURR_MILL_BE = be("burr_mill", FabricBlockEntityTypeBuilder.create(BurrMillBlockEntity::new, BURR_MILL).build());
	public static final BlockEntityType<BatteryBufferBlockEntity> BATTERY_BUFFER_BE = be("battery_buffer", FabricBlockEntityTypeBuilder.create(BatteryBufferBlockEntity::new, BATTERY_BUFFER).build());

	private static RegistryKey<Block> key(String name) { return RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(Rubies.MOD_ID, name)); }

	/** A block and its block item. */
	private static Block register(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings) {
		Block block = Registry.register(Registries.BLOCK, key(name), factory.apply(settings.registryKey(key(name))));
		RegistryKey<Item> itemKey = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(Rubies.MOD_ID, name));
		Registry.register(Registries.ITEM, itemKey, new BlockItem(block, new Item.Settings().registryKey(itemKey).useBlockPrefixedTranslationKey()));
		return block;
	}

	private static <T extends net.minecraft.block.entity.BlockEntity> BlockEntityType<T> be(String name, BlockEntityType<T> type) {
		return Registry.register(Registries.BLOCK_ENTITY_TYPE, Identifier.of(Rubies.MOD_ID, name), type);
	}

	public static void register() {}

	private ModBlocks() {}
}
