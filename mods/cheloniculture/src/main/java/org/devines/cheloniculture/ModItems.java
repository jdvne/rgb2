package org.devines.cheloniculture;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.item.GenomeScannerItem;
import org.devines.cheloniculture.item.TaggingPliersItem;

import java.util.function.Function;

public final class ModItems {
	public static final Item RAW_RUBY = register("raw_ruby", Item::new, new Item.Settings());
	public static final Item RUBY = register("ruby", Item::new, new Item.Settings());
	public static final Item RAW_OBSIDIAN = register("raw_obsidian", Item::new, new Item.Settings());
	public static final Item GENOME_SCANNER = register("genome_scanner", GenomeScannerItem::new, new Item.Settings().maxCount(1));
	public static final Item MUTATION_CATALYST = register("mutation_catalyst", Item::new, new Item.Settings().maxCount(16));
	public static final Item GENETIC_STABILIZER = register("genetic_stabilizer", Item::new, new Item.Settings().maxCount(16));
	public static final Item TAGGING_PLIERS = register("tagging_pliers", TaggingPliersItem::new, new Item.Settings().maxCount(1));

	private static Item register(String name, Function<Item.Settings, Item> factory, Item.Settings settings) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(Cheloniculture.MOD_ID, name));
		return Registry.register(Registries.ITEM, key, factory.apply(settings.registryKey(key)));
	}

	public static void register() {
		RegistryKey<ItemGroup> key = RegistryKey.of(RegistryKeys.ITEM_GROUP, Identifier.of(Cheloniculture.MOD_ID, "cheloniculture"));
		Registry.register(Registries.ITEM_GROUP, key, FabricItemGroup.builder()
			.icon(() -> new ItemStack(GENOME_SCANNER))
			.displayName(Text.translatable("itemGroup.cheloniculture"))
			.entries((context, entries) -> {
				entries.add(GENOME_SCANNER);
				entries.add(TAGGING_PLIERS);
				entries.add(ModBlocks.INCUBATOR_ITEM);
				entries.add(MUTATION_CATALYST);
				entries.add(GENETIC_STABILIZER);
				entries.add(RAW_RUBY);
				entries.add(RUBY);
				entries.add(RAW_OBSIDIAN);
			})
			.build());
	}

	private ModItems() {}
}
