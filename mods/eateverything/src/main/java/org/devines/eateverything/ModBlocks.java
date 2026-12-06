package org.devines.eateverything;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;
import org.devines.eateverything.block.FourStageCropBlock;
import org.devines.eateverything.block.PeppercornVineBlock;
import org.devines.eateverything.block.WildPlantBlock;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Coleslaw's plants: mustard and cabbage crops (planted from their seeds), the wild mustard and wild cabbage that drop
 * those seeds, and peppercorn vines that grow and spread like vines and fruit peppercorns.
 */
public final class ModBlocks {
	static final List<Item> ITEMS = new ArrayList<>();

	public static final Block MUSTARD_CROP = block("mustard_crop", s -> new FourStageCropBlock(s, () -> ModBlocks.MUSTARD_SEEDS, 1), crop());
	public static final Block CABBAGE_CROP = block("cabbage_crop", s -> new FourStageCropBlock(s, () -> ModBlocks.CABBAGE_SEEDS, 3), crop());
	public static final Block WILD_MUSTARD = block("wild_mustard", WildPlantBlock::new, plant());
	public static final Block WILD_CABBAGE = block("wild_cabbage", WildPlantBlock::new, plant());
	public static final Block PEPPERCORN_VINE = block("peppercorn_vine", PeppercornVineBlock::new, AbstractBlock.Settings.create()
		.mapColor(MapColor.DARK_GREEN).replaceable().noCollision().ticksRandomly().strength(0.2f).sounds(BlockSoundGroup.VINE)
		.burnable().pistonBehavior(PistonBehavior.DESTROY));

	public static final Item MUSTARD_SEEDS = seeds("mustard_seeds", MUSTARD_CROP);
	public static final Item CABBAGE_SEEDS = seeds("cabbage_seeds", CABBAGE_CROP);
	public static final Item WILD_MUSTARD_ITEM = blockItem(WILD_MUSTARD);
	public static final Item WILD_CABBAGE_ITEM = blockItem(WILD_CABBAGE);
	public static final Item PEPPERCORN_VINE_ITEM = blockItem(PEPPERCORN_VINE);

	private static AbstractBlock.Settings crop() {
		return AbstractBlock.Settings.create().mapColor(MapColor.DARK_GREEN).noCollision().ticksRandomly().breakInstantly()
			.sounds(BlockSoundGroup.CROP).pistonBehavior(PistonBehavior.DESTROY);
	}

	private static AbstractBlock.Settings plant() {
		return AbstractBlock.Settings.create().mapColor(MapColor.DARK_GREEN).replaceable().noCollision().breakInstantly()
			.sounds(BlockSoundGroup.GRASS).offset(AbstractBlock.OffsetType.XZ).burnable().pistonBehavior(PistonBehavior.DESTROY);
	}

	private static Block block(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings) {
		RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(EatEverything.MOD_ID, name));
		return Registry.register(Registries.BLOCK, key, factory.apply(settings.registryKey(key)));
	}

	/** Seeds are the crop's block item under their own name, like vanilla's wheat seeds. */
	private static Item seeds(String name, Block crop) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(EatEverything.MOD_ID, name));
		Item item = Registry.register(Registries.ITEM, key, new BlockItem(crop, new Item.Settings().registryKey(key).useItemPrefixedTranslationKey()));
		ITEMS.add(item);
		return item;
	}

	private static Item blockItem(Block block) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Registries.BLOCK.getId(block));
		Item item = Registry.register(Registries.ITEM, key, new BlockItem(block, new Item.Settings().registryKey(key).useBlockPrefixedTranslationKey()));
		ITEMS.add(item);
		return item;
	}

	static void register() {
		for (Item seed : List.of(MUSTARD_SEEDS, CABBAGE_SEEDS)) CompostingChanceRegistry.INSTANCE.add(seed, 0.3f);
		for (Item plant : List.of(WILD_MUSTARD_ITEM, WILD_CABBAGE_ITEM, PEPPERCORN_VINE_ITEM)) CompostingChanceRegistry.INSTANCE.add(plant, 0.5f);
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(e -> {
			e.addAfter(Items.BEETROOT_SEEDS, MUSTARD_SEEDS, CABBAGE_SEEDS);
			e.addAfter(Items.VINE, PEPPERCORN_VINE_ITEM);
			e.addAfter(Items.FERN, WILD_MUSTARD_ITEM, WILD_CABBAGE_ITEM);
		});
	}

	private ModBlocks() {}
}
