package org.devines.syn_paratech_rei;

import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModBlocks;

/** rei_client entrypoint: the alloying and reconstitution pages. */
public class ReiClientPlugin implements REIClientPlugin {
	@Override
	public void registerCategories(CategoryRegistry registry) {
		if (!PackCore.isEnabled(ReiCommonPlugin.MOD_ID)) return;
		registry.add(new AlloyCategory(), new ReconstitutionCategory());
		registry.addWorkstations(AlloyDisplay.ID, EntryStacks.of(ModBlocks.ALLOY_FURNACE), EntryStacks.of(ModBlocks.ALLOY_MACHINE));
		registry.addWorkstations(ReconstitutionDisplay.ID, EntryStacks.of(ModBlocks.RECONSTITUTION_TABLE), EntryStacks.of(ModBlocks.RECONSTITUTION_MACHINE));
		registry.addWorkstations(BuiltinPlugin.SMELTING, EntryStacks.of(ModBlocks.FURNACE_MACHINE));
	}
}
