package org.devines.gunner;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;

public final class ModBlocks {
	public static final Block LEAD_ORE = register("lead_ore", AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY).strength(3f, 3f).sounds(BlockSoundGroup.STONE).requiresTool());
	public static final Block DEEPSLATE_LEAD_ORE = register("deepslate_lead_ore", AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).strength(4.5f, 3f).sounds(BlockSoundGroup.DEEPSLATE).requiresTool());
	public static final Block LEAD_BLOCK = register("lead_block", AbstractBlock.Settings.create().mapColor(MapColor.BLUE).strength(4f, 6f).sounds(BlockSoundGroup.METAL).requiresTool());

	private static Block register(String name, AbstractBlock.Settings settings) {
		Block block = Registry.register(Registries.BLOCK, Gunner.id(name), new Block(settings.registryKey(RegistryKey.of(RegistryKeys.BLOCK, Gunner.id(name)))));
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Gunner.id(name));
		Registry.register(Registries.ITEM, key, new BlockItem(block, new Item.Settings().registryKey(key).useBlockPrefixedTranslationKey()));
		return block;
	}

	static void register() {}

	private ModBlocks() {}
}
