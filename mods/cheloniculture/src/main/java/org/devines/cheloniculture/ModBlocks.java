package org.devines.cheloniculture;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.block.IncubatorBlock;
import org.devines.cheloniculture.climate.Climate;
import org.devines.cheloniculture.block.IncubatorBlockEntity;

public final class ModBlocks {
	private static final Identifier INCUBATOR_ID = Identifier.of(Cheloniculture.MOD_ID, "incubator");
	private static final RegistryKey<Block> INCUBATOR_KEY = RegistryKey.of(RegistryKeys.BLOCK, INCUBATOR_ID);

	public static final Block INCUBATOR = Registry.register(Registries.BLOCK, INCUBATOR_KEY, new IncubatorBlock(
		AbstractBlock.Settings.create().registryKey(INCUBATOR_KEY).mapColor(MapColor.ORANGE).strength(2.5f).sounds(BlockSoundGroup.GLASS).nonOpaque()
		.luminance(s -> s.get(Climate.CLIMATE) ? Climate.LUMINANCE : 0)));

	public static final BlockEntityType<IncubatorBlockEntity> INCUBATOR_BE = Registry.register(Registries.BLOCK_ENTITY_TYPE, INCUBATOR_ID,
		FabricBlockEntityTypeBuilder.create(IncubatorBlockEntity::new, INCUBATOR).build());

	public static final Item INCUBATOR_ITEM = registerItem();

	private static final RegistryKey<Block> SAND_LAYER_KEY = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(Cheloniculture.MOD_ID, "sand_layer"));
	/** Sand in layers, like snow: nest mounds and building. */
	public static final Block SAND_LAYER = Registry.register(Registries.BLOCK, SAND_LAYER_KEY, new org.devines.cheloniculture.block.SandLayerBlock(
		AbstractBlock.Settings.create().registryKey(SAND_LAYER_KEY).mapColor(MapColor.PALE_YELLOW).strength(0.3f).sounds(BlockSoundGroup.SAND)
		.replaceable().notSolid().pistonBehavior(net.minecraft.block.piston.PistonBehavior.DESTROY)
		.blockVision((s, w, p) -> s.get(net.minecraft.block.SnowBlock.LAYERS) >= 8)));
	public static final Item SAND_LAYER_ITEM = blockItem(SAND_LAYER_KEY, SAND_LAYER);

	private static final RegistryKey<Block> GRAVEL_LAYER_KEY = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(Cheloniculture.MOD_ID, "gravel_layer"));
	/** Gravel in layers, like the sand layer: gravel nest heaps and building. */
	public static final Block GRAVEL_LAYER = Registry.register(Registries.BLOCK, GRAVEL_LAYER_KEY, new org.devines.cheloniculture.block.SandLayerBlock(
		AbstractBlock.Settings.create().registryKey(GRAVEL_LAYER_KEY).mapColor(MapColor.STONE_GRAY).strength(0.4f).sounds(BlockSoundGroup.GRAVEL)
		.replaceable().notSolid().pistonBehavior(net.minecraft.block.piston.PistonBehavior.DESTROY)
		.blockVision((s, w, p) -> s.get(net.minecraft.block.SnowBlock.LAYERS) >= 8)));
	public static final Item GRAVEL_LAYER_ITEM = blockItem(GRAVEL_LAYER_KEY, GRAVEL_LAYER);

	/** The Nether nest's. Like soul sand it doesn't fall, and it slows whoever walks on it as much. */
	public static final Block SOUL_SAND_LAYER = register("soul_sand_layer", s -> new org.devines.cheloniculture.block.SandLayerBlock(s
		.mapColor(MapColor.BROWN).strength(0.4f).velocityMultiplier(0.4f).sounds(BlockSoundGroup.SOUL_SAND)
		.replaceable().notSolid().pistonBehavior(net.minecraft.block.piston.PistonBehavior.DESTROY)
		.blockVision((st, w, p) -> st.get(net.minecraft.block.SnowBlock.LAYERS) >= 8)));
	public static final Block SUSPICIOUS_SOUL_SAND = register("suspicious_soul_sand", s -> new org.devines.cheloniculture.block.StillBrushableBlock(
		net.minecraft.block.Blocks.SOUL_SAND, SoundEvents.ITEM_BRUSH_BRUSHING_SAND, SoundEvents.ITEM_BRUSH_BRUSHING_SAND_COMPLETE, false, s
		.mapColor(MapColor.BROWN).strength(0.25f).velocityMultiplier(0.4f).sounds(BlockSoundGroup.SOUL_SAND).dropsNothing()
		.solidBlock((st, w, p) -> true).suffocates((st, w, p) -> true).blockVision((st, w, p) -> true).pistonBehavior(net.minecraft.block.piston.PistonBehavior.DESTROY)));

	/** The End nest's: none of these falls, and the layers can hang from a ceiling. */
	public static final Block CRUSHED_END_STONE = register("crushed_end_stone", s -> new Block(s.mapColor(MapColor.PALE_YELLOW).strength(0.6f).sounds(BlockSoundGroup.GRAVEL)));
	public static final Block CRUSHED_END_STONE_LAYER = register("crushed_end_stone_layer", s -> new org.devines.cheloniculture.block.HangingLayerBlock(s
		.mapColor(MapColor.PALE_YELLOW).strength(0.4f).sounds(BlockSoundGroup.GRAVEL)
		.replaceable().notSolid().pistonBehavior(net.minecraft.block.piston.PistonBehavior.DESTROY)
		.blockVision((st, w, p) -> st.get(net.minecraft.block.SnowBlock.LAYERS) >= 8)));
	public static final Block SUSPICIOUS_CRUSHED_END_STONE = register("suspicious_crushed_end_stone", s -> new org.devines.cheloniculture.block.StillBrushableBlock(
		CRUSHED_END_STONE, SoundEvents.ITEM_BRUSH_BRUSHING_GRAVEL, SoundEvents.ITEM_BRUSH_BRUSHING_GRAVEL_COMPLETE, true, s
		.mapColor(MapColor.PALE_YELLOW).strength(0.25f).sounds(BlockSoundGroup.SUSPICIOUS_GRAVEL).dropsNothing()
		.pistonBehavior(net.minecraft.block.piston.PistonBehavior.DESTROY)));

	/** The blocks of the Nether and End nests, for the creative tab. */
	public static final java.util.List<Block> NEST_BLOCKS = java.util.List.of(SOUL_SAND_LAYER, SUSPICIOUS_SOUL_SAND, CRUSHED_END_STONE, CRUSHED_END_STONE_LAYER, SUSPICIOUS_CRUSHED_END_STONE);

	private static Block register(String name, java.util.function.Function<AbstractBlock.Settings, Block> make) {
		RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(Cheloniculture.MOD_ID, name));
		Block block = Registry.register(Registries.BLOCK, key, make.apply(AbstractBlock.Settings.create().registryKey(key)));
		blockItem(key, block);
		return block;
	}

	private static Item blockItem(RegistryKey<Block> blockKey, Block block) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, blockKey.getValue());
		return Registry.register(Registries.ITEM, key, new BlockItem(block, new Item.Settings().registryKey(key).useBlockPrefixedTranslationKey()));
	}

	private static Item registerItem() {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, INCUBATOR_ID);
		return Registry.register(Registries.ITEM, key, new BlockItem(INCUBATOR, new Item.Settings().registryKey(key).useBlockPrefixedTranslationKey()));
	}

	/** Loading the class registers the blocks; vanilla's brushing block entity also has to be told of the new suspicious ones. */
	public static void register() {
		BlockEntityType.BRUSHABLE_BLOCK.addSupportedBlock(SUSPICIOUS_SOUL_SAND);
		BlockEntityType.BRUSHABLE_BLOCK.addSupportedBlock(SUSPICIOUS_CRUSHED_END_STONE);
	}

	private ModBlocks() {}
}
