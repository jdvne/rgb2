package org.devines.syn_rei_rubies;

import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.common.util.EntryStacks;
import org.devines.packcore.PackCore;
import org.devines.rubies.ModBlocks;

/** rei_client entrypoint: the Burr Mill page. */
public class ReiClientPlugin implements REIClientPlugin {
	@Override
	public void registerCategories(CategoryRegistry registry) {
		if (!PackCore.isEnabled(ReiCommonPlugin.MOD_ID)) return;
		registry.add(new GrindingCategory());
		registry.addWorkstations(GrindingDisplay.ID, EntryStacks.of(ModBlocks.BURR_MILL));
	}
}
