package org.devines.devinemod;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.devines.devinemod.item.LithiumBatteryItem;

import java.util.function.Function;

public final class ModItems {
	// ---- lithium and parts ----
	public static final Item RAW_LITHIUM = register("raw_lithium", Item::new, new Item.Settings());
	public static final Item LITHIUM_INGOT = register("lithium_ingot", Item::new, new Item.Settings());
	public static final Item LITHIUM_PLATE = register("lithium_plate", Item::new, new Item.Settings());
	/** Places copper dust wire. */
	public static final Item COPPER_DUST = register("copper_dust", s -> new BlockItem(ModBlocks.COPPER_DUST, s), new Item.Settings());
	public static final Item IRON_DUST = register("iron_dust", Item::new, new Item.Settings());
	public static final Item GOLD_DUST = register("gold_dust", Item::new, new Item.Settings());
	public static final Item BURR = register("burr", Item::new, new Item.Settings());
	public static final Item LITHIUM_BATTERY = register("lithium_battery", LithiumBatteryItem::new, new Item.Settings());

	private static Item register(String name, Function<Item.Settings, Item> factory, Item.Settings settings) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(DevineMod.MOD_ID, name));
		return Registry.register(Registries.ITEM, key, factory.apply(settings.registryKey(key)));
	}

	public static void register() {
		Registry.register(Registries.ITEM_GROUP, RegistryKey.of(RegistryKeys.ITEM_GROUP, Identifier.of(DevineMod.MOD_ID, "devinemod")), FabricItemGroup.builder()
			.icon(() -> new ItemStack(LITHIUM_INGOT))
			.displayName(Text.translatable("itemGroup.devinemod"))
			.entries((context, e) -> {
				e.add(ModBlocks.LITHIUM_ORE); e.add(ModBlocks.DEEPSLATE_LITHIUM_ORE);
				e.add(RAW_LITHIUM); e.add(LITHIUM_INGOT); e.add(LITHIUM_PLATE);
				e.add(COPPER_DUST); e.add(IRON_DUST); e.add(GOLD_DUST); e.add(BURR);
				e.add(LITHIUM_BATTERY); e.add(LithiumBatteryItem.charged(LITHIUM_BATTERY, Spu.BATTERY_MAX));
				e.add(ModBlocks.SIMPLE_GENERATOR); e.add(ModBlocks.MACHINING_TABLE); e.add(ModBlocks.BURR_MILL); e.add(ModBlocks.BATTERY_BUFFER);
			})
			.build());
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(e -> e.addAfter(Items.DEEPSLATE_GOLD_ORE, ModBlocks.LITHIUM_ORE, ModBlocks.DEEPSLATE_LITHIUM_ORE));
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(e -> {
			e.addAfter(Items.RAW_GOLD, RAW_LITHIUM);
			e.addAfter(Items.GOLD_INGOT, LITHIUM_INGOT, LITHIUM_PLATE, IRON_DUST, GOLD_DUST, COPPER_DUST, BURR);
		});
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.REDSTONE).register(e -> e.add(COPPER_DUST));
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(e -> {
			e.add(ModBlocks.SIMPLE_GENERATOR); e.add(ModBlocks.MACHINING_TABLE); e.add(ModBlocks.BURR_MILL); e.add(ModBlocks.BATTERY_BUFFER); e.add(LITHIUM_BATTERY);
		});
	}

	private ModItems() {}
}
