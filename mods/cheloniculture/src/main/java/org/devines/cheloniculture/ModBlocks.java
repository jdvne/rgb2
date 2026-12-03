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

	private static Item registerItem() {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, INCUBATOR_ID);
		return Registry.register(Registries.ITEM, key, new BlockItem(INCUBATOR, new Item.Settings().registryKey(key).useBlockPrefixedTranslationKey()));
	}

	public static void register() {} // forces class load (and therefore registration)

	private ModBlocks() {}
}
