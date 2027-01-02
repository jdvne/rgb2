package org.devines.paratech;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.Block;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.AxeItem;
import net.minecraft.item.HoeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PickaxeItem;
import net.minecraft.item.ShovelItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.equipment.ArmorMaterial;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.memetic.AmnesiaEssenceItem;
import org.devines.paratech.memetic.AmnesticItem;
import org.devines.paratech.memetic.CreativeDrugItem;
import org.devines.paratech.power.BatteryItem;
import org.devines.paratech.tube.TubeFilterItem;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

public final class ModItems {
	public static final Item SCRANTONUM_INGOT = part("scrantonum_ingot"), SCRANTONUM_NUGGET = part("scrantonum_nugget");
	public static final Item ELECTRONUM_INGOT = part("electronum_ingot"), CARBON_STEEL_INGOT = part("carbon_steel_ingot");
	public static final Item BLURITE_INGOT = part("blurite_ingot"), BALANCE_INGOT = part("balance_ingot");
	public static final Item IRON_COG = part("iron_cog"), CARBON_STEEL_COG = part("carbon_steel_cog"), SCRANTONUM_COG = part("scrantonum_cog"),
		NETHERITE_COG = part("netherite_cog"), BALANCE_COG = part("balance_cog");
	public static final Item COPPER_COIL = part("copper_coil"), GOLD_COIL = part("gold_coil"), ELECTRONUM_COIL = part("electronum_coil"), QUANTUM_COIL = part("quantum_coil");
	public static final Item IRON_GEARBOX = part("iron_gearbox"), STEEL_GEARBOX = part("steel_gearbox"),
		SCRANTONUM_GEARBOX = part("scrantonum_gearbox"), NETHERITE_GEARBOX = part("netherite_gearbox"), BASIC_MACHINE_CORE = part("basic_machine_core"), COMPLEX_MACHINE_CORE = part("complex_machine_core");
	public static final Item REDSTONE_JEWEL = part("redstone_jewel"), LAPIS_JEWEL = part("lapis_jewel"), DIAMOND_JEWEL = part("diamond_jewel"),
		GOLD_JEWEL = part("gold_jewel"), BLURITE_JEWEL = part("blurite_jewel"), BALANCE_JEWEL = part("balance_jewel");
	/** What the hyper-compression machine makes. */
	public static final List<Item> SHEETS = Stream.of("copper", "gold", "iron", "netherite", "electronum", "carbon_steel", "scrantonum", "balance").map(n -> part("hyper_compressed_" + n + "_sheet")).toList();
	/** What the material encoding machine makes. */
	public static final List<Item> ENCODED = Stream.of("copper_ingot", "iron_ingot", "gold_ingot", "electronum_ingot", "carbon_steel_ingot", "blurite_ingot", "obsidian", "diamond", "emerald").map(n -> part("encoded_" + n)).toList();
	public static final Item ELECTRONUM_BATTERY = register("electronum_battery", BatteryItem::new);
	public static final Item TUBE_FILTER = register("tube_filter", TubeFilterItem::new);
	public static final Item LINKING_TOOL = register("linking_tool", s -> new org.devines.paratech.bridge.LinkingToolItem(s.maxCount(1)));
	public static final Item ANOMALOUS_DATA_TOOL = register("anomalous_data_tool", DataToolItem::new);
	public static final Item AMNESIA_WORM = part("amnesia_worm"), AMNESIA_WORM_ESSENCE = register("amnesia_worm_essence", AmnesiaEssenceItem::new);
	public static final Item CLASS_F_AMNESTICS = register("class_f_amnestics", s -> new AmnesticItem(s, 'F', Tuning.CLASS_F_LEVELS)), CLASS_E_AMNESTICS = register("class_e_amnestics", s -> new AmnesticItem(s, 'E', Tuning.CLASS_E_LEVELS));
	/** No recipes. */
	public static final Item CREATIVE_AMNESTICS = register("creative_amnestics", s -> new CreativeDrugItem(s, CreativeDrugItem::forget)), COGNITOHAZARD_BLOCKER = register("cognitohazard_blocker", s -> new CreativeDrugItem(s, CreativeDrugItem::block));

	public static final Item DURABLE_PLATING = part("durable_plating"), ELECTRONIC_PLATING = part("electronic_plating");
	/** What a Type Blue Being leaves behind. */
	public static final Item BLUE_ENERGY_MOTE = part("blue_energy_mote");

	/** Helmet, chestplate, leggings and boots. */
	public static final List<Item> CARBON_STEEL_ARMOR = armor("carbon_steel", Armor.CARBON_STEEL), SCRANTONUM_ARMOR = armor("scrantonum", Armor.SCRANTONUM);

	/** Sword, pickaxe, axe, shovel and hoe, each with the numbers of vanilla's diamond one. */
	public static final List<Item> SCRANTONUM_TOOLS = List.of(register("scrantonum_sword", s -> new SwordItem(Tools.SCRANTONUM, 3, -2.4f, s)), register("scrantonum_pickaxe", s -> new PickaxeItem(Tools.SCRANTONUM, 1, -2.8f, s)),
		register("scrantonum_axe", s -> new AxeItem(Tools.SCRANTONUM, 5, -3, s)), register("scrantonum_shovel", s -> new ShovelItem(Tools.SCRANTONUM, 1.5f, -3, s)), register("scrantonum_hoe", s -> new HoeItem(Tools.SCRANTONUM, -3, 0, s)));

	/** Vanilla has none in 1.21.4. */
	public static final Item COPPER_NUGGET = part("copper_nugget");
	public static final Item GUIDE_TO_HIDE_TANNING = register("guide_to_hide_tanning_vol_3", GuideItem::new);

	private static List<Item> armor(String name, ArmorMaterial material) { return Armor.PIECES.stream().map(p -> register(name + "_" + p.getName(), s -> new ArmorItem(material, p, s))).toList(); }

	private static Item part(String name) { return register(name, Item::new); }

	private static Item register(String name, Function<Item.Settings, Item> factory) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Paratech.id(name));
		return Registry.register(Registries.ITEM, key, factory.apply(new Item.Settings().registryKey(key)));
	}

	/** A data tool that already holds this data. */
	public static ItemStack tool(AnomalyData... data) {
		ItemStack stack = new ItemStack(ANOMALOUS_DATA_TOOL);
		DataToolItem.record(stack, List.of(data));
		return stack;
	}

	public static void register() {
		Registry.register(Registries.ITEM_GROUP, Paratech.id("paratech"), FabricItemGroup.builder()
			.icon(() -> new ItemStack(ANOMALOUS_DATA_TOOL))
			.displayName(Text.translatable("itemGroup.paratech"))
			.entries((context, e) -> {
				for (Block b : new Block[]{ModBlocks.DRONE_SHELL, ModBlocks.DRONE_SHELL_RIDGE, ModBlocks.VENTED_DRONE_SHELL, ModBlocks.SCORCHED_DRONE_SHELL, ModBlocks.DEEPSLATE_EMBEDDED_DRONE_SHELL,
					ModBlocks.DRONE_COMPONENT, ModBlocks.DRONE_COMPONENT_CORE, ModBlocks.DRONE_COMPONENT_CONDUIT, ModBlocks.DEEPSLATE_EMBEDDED_DRONE_COMPONENT}) e.add(b);
				for (Item i : new Item[]{SCRANTONUM_NUGGET, SCRANTONUM_INGOT, ELECTRONUM_INGOT, CARBON_STEEL_INGOT, BLURITE_INGOT, BALANCE_INGOT}) e.add(i);
				for (Block b : new Block[]{ModBlocks.ELECTRONUM_BLOCK, ModBlocks.CARBON_STEEL_BLOCK, ModBlocks.BLURITE_BLOCK, ModBlocks.SCRANTONUM_BLOCK, ModBlocks.BALANCE_BLOCK, ModBlocks.IRON_GEARBOX_FRAME, ModBlocks.STEEL_GEARBOX_FRAME, ModBlocks.ENCODED_SCRAP, ModBlocks.MEKHANITE_BLOCK}) e.add(b);
				e.add(ModBlocks.LIGHT_CONTAINMENT_BLOCK); e.add(ModBlocks.HEAVY_CONTAINMENT_BLOCK); e.add(ModBlocks.IRON_SHEET_FRAME); e.add(ModBlocks.IRON_HEART_CORE);
				for (Item i : new Item[]{IRON_COG, CARBON_STEEL_COG, SCRANTONUM_COG, NETHERITE_COG, BALANCE_COG, COPPER_COIL, GOLD_COIL, ELECTRONUM_COIL, QUANTUM_COIL,
					IRON_GEARBOX, STEEL_GEARBOX, SCRANTONUM_GEARBOX, NETHERITE_GEARBOX, BASIC_MACHINE_CORE, COMPLEX_MACHINE_CORE,
					REDSTONE_JEWEL, LAPIS_JEWEL, DIAMOND_JEWEL, GOLD_JEWEL, BLURITE_JEWEL, BALANCE_JEWEL}) e.add(i);
				e.add(DURABLE_PLATING); e.add(ELECTRONIC_PLATING);
				CARBON_STEEL_ARMOR.forEach(e::add); SCRANTONUM_ARMOR.forEach(e::add); SCRANTONUM_TOOLS.forEach(e::add);
				SHEETS.forEach(e::add); ENCODED.forEach(e::add);
				e.add(ModBlocks.ALLOY_FURNACE); e.add(ModBlocks.RECONSTITUTION_TABLE);
				e.add(ANOMALOUS_DATA_TOOL); e.add(tool(AnomalyData.values()));
				e.add(ModBlocks.CRAFTING_MACHINE); e.add(ModBlocks.RECONSTITUTION_MACHINE); e.add(ModBlocks.ALLOY_MACHINE); e.add(ModBlocks.BREAKING_MACHINE);
				e.add(ModBlocks.HYPER_COMPRESSION_MACHINE); e.add(ModBlocks.MATERIAL_ENCODING_MACHINE); e.add(ModBlocks.PROCESSING_EXPERIMENT); e.add(ModBlocks.PROCESSING_EXPERIMENT_2);
				e.add(ModBlocks.PERPETUAL_MOTION_GENERATOR_1); e.add(ModBlocks.PERPETUAL_MOTION_GENERATOR_2); e.add(ModBlocks.PERPETUAL_MOTION_GENERATOR_3); e.add(ModBlocks.PERPETUAL_MOTION_GENERATOR_4); e.add(ModBlocks.PERPETUAL_MOTION_GENERATOR_5); e.add(ModBlocks.PERPETUAL_MOTION_GENERATOR_6); e.add(ModBlocks.PERPETUAL_MOTION_GENERATOR_7); e.add(ModBlocks.PERPETUAL_MOTION_GENERATOR_8);
				e.add(ModBlocks.CREATIVE_GENERATOR); e.add(ModBlocks.SPAWNER_GENERATOR); e.add(ModBlocks.GATEWAY_EXPERIMENT);
				e.add(ELECTRONUM_BATTERY); e.add(BatteryItem.setEnergy(new ItemStack(ELECTRONUM_BATTERY), Rf.BATTERY_MAX)); e.add(ModBlocks.ELECTRONUM_BATTERY_BANK); e.add(ModBlocks.ELECTRONUM_BATTERY_BANK_2); e.add(ModBlocks.ELECTRONUM_WIRE);
				e.add(COPPER_NUGGET); e.add(GUIDE_TO_HIDE_TANNING);
				e.add(ModBlocks.HANDIWORK_MACHINE); e.add(ModBlocks.FURNACE_MACHINE); e.add(ModBlocks.PLACING_MACHINE); e.add(ModBlocks.DAMAGE_MACHINE);
				e.add(ModBlocks.SLOT_CONTAINER); e.add(ModBlocks.CATALOG_CONTAINER); e.add(ModBlocks.BARREL_CONTAINER);
				e.add(ModBlocks.ITEM_TUBE); e.add(ModBlocks.OPAQUE_ITEM_TUBE); e.add(TUBE_FILTER);
				e.add(ModBlocks.ITEM_BRIDGE); e.add(ModBlocks.POWER_BRIDGE); e.add(LINKING_TOOL);
				e.add(AMNESIA_WORM); e.add(AMNESIA_WORM_ESSENCE); e.add(ModBlocks.DRUG_MACHINE); e.add(ModBlocks.GLYPH_EXPERIMENT); e.add(CLASS_F_AMNESTICS); e.add(CLASS_E_AMNESTICS); e.add(CREATIVE_AMNESTICS); e.add(COGNITOHAZARD_BLOCKER); ModBlocks.GLYPHS.forEach(e::add);
				e.add(BLUE_ENERGY_MOTE);
				e.add(ModBlocks.THAUMATURGY_EXPERIMENT); e.add(ModBlocks.THAUMATURGY_EXPERIMENT_2); e.add(org.devines.paratech.mob.ModMobs.TYPE_BLUE_BEING_SPAWN_EGG);
				e.add(org.devines.paratech.mob.ModMobs.FASTFOOT_SPAWN_EGG);
			}).build());
	}

	private ModItems() {}
}
