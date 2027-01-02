package org.devines.rubies;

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
import org.devines.rubies.item.LithiumBatteryItem;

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
	/** Ground from raw lithium, two at a time; smelts into an ingot. */
	public static final Item LITHIUM_DUST = register("lithium_dust", Item::new, new Item.Settings());
	public static final Item BURR = register("burr", Item::new, new Item.Settings());
	// ---- gems ----
	/** Dropped by ruby ore (and found by brushing Cheloniculture's nests and labs); smelts into a ruby. */
	public static final Item RAW_RUBY = register("raw_ruby", Item::new, new Item.Settings());
	public static final Item RUBY = register("ruby", Item::new, new Item.Settings());
	/** Ground in the burr mill: one from a ruby, two from raw ruby. */
	public static final Item RUBY_DUST = register("ruby_dust", Item::new, new Item.Settings());
	public static final Item LITHIUM_BATTERY = register("lithium_battery", LithiumBatteryItem::new, new Item.Settings());

	/** Everything sapphire is ruby's twin: the same recipes and amounts. */
	public static final Item RAW_SAPPHIRE = register("raw_sapphire", Item::new, new Item.Settings());
	public static final Item SAPPHIRE = register("sapphire", Item::new, new Item.Settings());
	public static final Item SAPPHIRE_DUST = register("sapphire_dust", Item::new, new Item.Settings());

	private static Item register(String name, Function<Item.Settings, Item> factory, Item.Settings settings) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(Rubies.MOD_ID, name));
		return Registry.register(Registries.ITEM, key, factory.apply(settings.registryKey(key)));
	}

	public static void register() {
		Registry.register(Registries.ITEM_GROUP, RegistryKey.of(RegistryKeys.ITEM_GROUP, Identifier.of(Rubies.MOD_ID, "rubies")), FabricItemGroup.builder()
			.icon(() -> new ItemStack(RUBY))
			.displayName(Text.translatable("itemGroup.rubies"))
			.entries((context, e) -> {
				e.add(ModBlocks.RUBY_ORE); e.add(ModBlocks.DEEPSLATE_RUBY_ORE); e.add(RAW_RUBY); e.add(RUBY); e.add(RUBY_DUST);
				e.add(ModBlocks.SAPPHIRE_ORE); e.add(ModBlocks.DEEPSLATE_SAPPHIRE_ORE); e.add(RAW_SAPPHIRE); e.add(SAPPHIRE); e.add(SAPPHIRE_DUST);
				e.add(ModBlocks.LITHIUM_ORE); e.add(ModBlocks.DEEPSLATE_LITHIUM_ORE);
				e.add(RAW_LITHIUM); e.add(LITHIUM_INGOT); e.add(LITHIUM_PLATE);
				e.add(COPPER_DUST); e.add(IRON_DUST); e.add(GOLD_DUST); e.add(LITHIUM_DUST); e.add(BURR);
				e.add(LITHIUM_BATTERY); e.add(LithiumBatteryItem.charged(LITHIUM_BATTERY, Spu.BATTERY_MAX));
				e.add(ModBlocks.SIMPLE_GENERATOR); e.add(ModBlocks.MACHINING_TABLE); e.add(ModBlocks.AUTO_MACHINING_TABLE); e.add(ModBlocks.BURR_MILL); e.add(ModBlocks.BATTERY_BUFFER);
			})
			.build());
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(e -> e.addAfter(Items.DEEPSLATE_GOLD_ORE, ModBlocks.LITHIUM_ORE, ModBlocks.DEEPSLATE_LITHIUM_ORE, ModBlocks.RUBY_ORE, ModBlocks.DEEPSLATE_RUBY_ORE,
			ModBlocks.SAPPHIRE_ORE, ModBlocks.DEEPSLATE_SAPPHIRE_ORE));
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(e -> {
			e.addAfter(Items.RAW_GOLD, RAW_LITHIUM);
			e.addAfter(Items.RAW_GOLD, RAW_RUBY, RAW_SAPPHIRE);
			e.addAfter(Items.EMERALD, RUBY, RUBY_DUST, SAPPHIRE, SAPPHIRE_DUST);
			e.addAfter(Items.GOLD_INGOT, LITHIUM_INGOT, LITHIUM_PLATE, IRON_DUST, GOLD_DUST, COPPER_DUST, LITHIUM_DUST, BURR);
		});
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.REDSTONE).register(e -> e.add(COPPER_DUST));
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(e -> {
			e.add(ModBlocks.SIMPLE_GENERATOR); e.add(ModBlocks.MACHINING_TABLE); e.add(ModBlocks.AUTO_MACHINING_TABLE); e.add(ModBlocks.BURR_MILL); e.add(ModBlocks.BATTERY_BUFFER); e.add(LITHIUM_BATTERY);
		});
	}

	private ModItems() {}
}
