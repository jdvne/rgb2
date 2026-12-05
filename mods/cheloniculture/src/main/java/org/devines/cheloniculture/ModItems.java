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
import org.devines.cheloniculture.automation.ModAutomation;
import org.devines.cheloniculture.item.BiomeSampleItem;
import org.devines.cheloniculture.item.GenomeScannerItem;
import org.devines.cheloniculture.item.GoadingRodItem;
import org.devines.cheloniculture.item.TurtleCarrierItem;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.cheloniculture.item.TaggingPliersItem;
import org.devines.cheloniculture.item.TurtleSpawnEggItem;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

public final class ModItems {
	public static final Item RAW_RUBY = register("raw_ruby", Item::new, new Item.Settings());
	public static final Item RUBY = register("ruby", Item::new, new Item.Settings());
	public static final Item RAW_OBSIDIAN = register("raw_obsidian", Item::new, new Item.Settings());
	public static final Item RAW_LAVA = register("raw_lava", Item::new, new Item.Settings());
	public static final Item RAW_WATER = register("raw_water", Item::new, new Item.Settings());
	public static final Item WITHER_BONE_FRAGMENT = register("wither_bone_fragment", Item::new, new Item.Settings());
	public static final Item BLAZE_SPLINTER = register("blaze_splinter", Item::new, new Item.Settings());
	public static final Item ENDER_FRAGMENT = register("ender_fragment", Item::new, new Item.Settings());
	public static final Item GENOME_SCANNER = register("genome_scanner", GenomeScannerItem::new, new Item.Settings().maxCount(1));
	public static final Item TAGGING_PLIERS = register("tagging_pliers", TaggingPliersItem::new, new Item.Settings().maxCount(1));

	public static final Item EGG_NET = register("egg_net", org.devines.cheloniculture.item.EggNetItem::new, new Item.Settings().maxDamage(64));
	/** Creative only: edit a turtle's genes on the spot. Not craftable. */
	public static final Item GENE_EDITOR = register("gene_editor", org.devines.cheloniculture.item.GeneEditorItem::new, new Item.Settings().maxCount(1).rarity(net.minecraft.util.Rarity.EPIC));

	public static final Item GOADING_ROD = register("goading_rod", GoadingRodItem::new, new Item.Settings().maxCount(1));

	public static final Item PEARL = register("pearl", Item::new, new Item.Settings());
	public static final Item TURTLE_CARRIER = register("turtle_carrier", TurtleCarrierItem::new, new Item.Settings().maxCount(1));

	public static final Item BIOME_SAMPLE = register("biome_sample", BiomeSampleItem::new, new Item.Settings().maxCount(16));
	public static final Item INCUBATOR_CLIMATE_KIT = register("incubator_climate_kit", Item::new, new Item.Settings());
	public static final Item NURSERY_CLIMATE_KIT = register("nursery_climate_kit", Item::new, new Item.Settings());

	/** One spawn egg per turtle type, in tree order. The baseline type (green) is the plain vanilla turtle, so its egg is vanilla's. */
	public static final Map<TurtleType, Item> SPAWN_EGGS = spawnEggs();

	private static Map<TurtleType, Item> spawnEggs() {
		Map<TurtleType, Item> eggs = new LinkedHashMap<>();
		for (TurtleType t : TurtleTypes.all()) {
			// green's own egg stays registered only so stacks in old worlds load; they turn into the vanilla egg (TurtleSpawnEggItem)
			Item egg = register(t.id() + "_turtle_spawn_egg", s -> new TurtleSpawnEggItem(t, s), new Item.Settings());
			eggs.put(t, t == TurtleTypes.GREEN ? net.minecraft.item.Items.TURTLE_SPAWN_EGG : egg);
		}
		return eggs;
	}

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
				entries.add(GOADING_ROD);
				entries.add(EGG_NET);
				entries.add(GENE_EDITOR);
				entries.add(ModBlocks.INCUBATOR_ITEM);
				entries.add(ModBlocks.SAND_LAYER_ITEM);
				entries.add(ModBlocks.GRAVEL_LAYER_ITEM);
				entries.add(TURTLE_CARRIER);
				entries.add(INCUBATOR_CLIMATE_KIT);
				entries.add(NURSERY_CLIMATE_KIT);
				entries.add(BIOME_SAMPLE);
				ModAutomation.ITEMS.forEach(entries::add);
				entries.add(PEARL);
				entries.add(ModPotions.stack(ModPotions.GENE_CATALYST));
				entries.add(ModPotions.stack(ModPotions.GENETIC_STABILIZER));
				entries.add(RAW_RUBY);
				entries.add(RUBY);
				entries.add(RAW_OBSIDIAN);
				entries.add(ENDER_FRAGMENT);
				entries.add(RAW_LAVA);
				entries.add(RAW_WATER);
				entries.add(WITHER_BONE_FRAGMENT);
				entries.add(BLAZE_SPLINTER);
				SPAWN_EGGS.values().forEach(entries::add);
			})
			.build());
	}

	private ModItems() {}
}
