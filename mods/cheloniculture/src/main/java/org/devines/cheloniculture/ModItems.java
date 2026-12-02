package org.devines.cheloniculture;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.item.GenomeScannerItem;
import org.devines.cheloniculture.item.TurtleTagItem;

import java.util.function.Function;

public final class ModItems {
	public static final Item RUBY = register("ruby", Item::new, new Item.Settings());
	public static final Item GENOME_SCANNER = register("genome_scanner", GenomeScannerItem::new, new Item.Settings().maxCount(1));
	public static final Item TURTLE_TAG = register("turtle_tag", TurtleTagItem::new, new Item.Settings());

	private static Item register(String name, Function<Item.Settings, Item> factory, Item.Settings settings) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(Cheloniculture.MOD_ID, name));
		return Registry.register(Registries.ITEM, key, factory.apply(settings.registryKey(key)));
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(e -> e.add(RUBY));
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> { e.add(GENOME_SCANNER); e.add(TURTLE_TAG); });
	}

	private ModItems() {}
}
