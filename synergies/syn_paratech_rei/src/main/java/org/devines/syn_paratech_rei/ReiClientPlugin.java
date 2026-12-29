package org.devines.syn_paratech_rei;

import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;

/** rei_client entrypoint: the alloying, reconstitution, hyper-compression, material encoding and drug machine pages, and how to get each kind of data. */
public class ReiClientPlugin implements REIClientPlugin {
	@Override
	public void registerCategories(CategoryRegistry registry) {
		if (!PackCore.isEnabled(ReiCommonPlugin.MOD_ID)) return;
		registry.add(new AlloyCategory(), new ReconstitutionCategory(), new ConversionCategory(true), new ConversionCategory(false), new DrugCategory(), new DataCategory());
		registry.addWorkstations(AlloyDisplay.ID, EntryStacks.of(ModBlocks.ALLOY_FURNACE), EntryStacks.of(ModBlocks.ALLOY_MACHINE));
		registry.addWorkstations(ReconstitutionDisplay.ID, EntryStacks.of(ModBlocks.RECONSTITUTION_TABLE), EntryStacks.of(ModBlocks.RECONSTITUTION_MACHINE));
		registry.addWorkstations(ConversionDisplay.COMPRESSION, EntryStacks.of(ModBlocks.HYPER_COMPRESSION_MACHINE));
		registry.addWorkstations(ConversionDisplay.ENCODING, EntryStacks.of(ModBlocks.MATERIAL_ENCODING_MACHINE));
		registry.addWorkstations(DataDisplay.ID, EntryStacks.of(ModItems.ANOMALOUS_DATA_TOOL));
		registry.addWorkstations(DrugDisplay.ID, EntryStacks.of(ModBlocks.DRUG_MACHINE));
		registry.addWorkstations(BuiltinPlugin.SMELTING, EntryStacks.of(ModBlocks.FURNACE_MACHINE));
	}

	@Override
	public void registerDisplays(DisplayRegistry registry) {
		if (PackCore.isEnabled(ReiCommonPlugin.MOD_ID)) DataDisplay.all().forEach(registry::add);
	}
}
