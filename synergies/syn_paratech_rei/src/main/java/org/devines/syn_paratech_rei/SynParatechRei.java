package org.devines.syn_paratech_rei;

import net.fabricmc.api.ModInitializer;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.RecipeEntry;
import org.devines.packcore.PackCore;
import org.devines.packcore.PowerChecks;
import org.devines.paratech.command.Selftest;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.recipe.ReconstitutionRecipe;

import java.util.Arrays;

/** Only here for the self test: the pages themselves come from REI's own entrypoints. */
public class SynParatechRei implements ModInitializer {
	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(ReiCommonPlugin.MOD_ID)) return;
		Selftest.EXTRA_CHECKS.add((world, check) -> PowerChecks.language(ReiCommonPlugin.MOD_ID, check));
		Selftest.EXTRA_CHECKS.add((world, check) -> {
			var pages = DataDisplay.all();
			check.accept(pages.stream().map(d -> d.data).toList().equals(Arrays.asList(AnomalyData.values())), "REI has a page for every tier of data");
			for (DataDisplay d : pages) check.accept(d.getOutputEntries().size() == 1 && d.dealt(9).size() == Math.min(9, d.getInputEntries().size()) && d.dealt(9).stream().mapToInt(java.util.List::size).sum() == d.getInputEntries().size(),
				"the page of " + d.data + " leads from the data tool and shows every source");
		});
		Selftest.EXTRA_CHECKS.add((world, check) -> world.getRecipeManager().values().stream().filter(r -> r.value() instanceof ReconstitutionRecipe).forEach(r -> {
			var recipe = (ReconstitutionRecipe) r.value();
			var page = new ReconstitutionDisplay(new RecipeEntry<>(r.id(), recipe));
			var tool = page.getInputEntries().get(13);
			check.accept(page.data.size() == recipe.data().size() && (recipe.data().isEmpty() ? tool.isEmpty() : tool.size() == 1
				&& recipe.data().stream().allMatch(d -> DataToolItem.has((ItemStack) tool.getFirst().getValue(), d))), "the page of " + r.id().getValue() + " shows a tool with all its data");
		}));
	}
}
