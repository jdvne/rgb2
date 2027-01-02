package org.devines.syn_paratech_rei;

import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.registry.display.ServerDisplayRegistry;
import net.fabricmc.api.ModInitializer;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.RecipeType;
import net.minecraft.registry.Registries;
import net.minecraft.recipe.RecipeEntry;
import org.devines.packcore.PackCore;
import org.devines.packcore.PowerChecks;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.command.Selftest;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.recipe.ConversionRecipe;
import org.devines.paratech.recipe.ModRecipes;
import org.devines.paratech.recipe.ReconstitutionRecipe;
import org.devines.syn_packcore_rei.Merging;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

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
		Selftest.EXTRA_CHECKS.add((world, check) -> {
			// the pages REI made on this server: each recipe on one of them, and what differs only in its parts together
			Map<RecipeType<?>, CategoryIdentifier<?>> pages = Map.of(ModRecipes.ALLOYING, AlloyDisplay.ID, ModRecipes.RECONSTITUTION, ReconstitutionDisplay.ID, ModRecipes.DRUG, DrugDisplay.ID,
				ConversionRecipe.Kind.COMPRESSION.type(), ConversionDisplay.COMPRESSION, ConversionRecipe.Kind.ENCODING.type(), ConversionDisplay.ENCODING);
			pages.forEach((type, category) -> {
				String wrong = Merging.missing(world.getRecipeManager().values().stream().filter(r -> r.value().getType() == type).map(r -> r.id().getValue()).toList(), ServerDisplayRegistry.getInstance().getAll().getOrDefault(category, List.of()));
				check.accept(wrong == null, "every " + type + " recipe is on one page: " + wrong);
			});
			var gateways = ServerDisplayRegistry.getInstance().getAll().get(ReconstitutionDisplay.ID).stream().filter(d -> d.getOutputEntries().getFirst().getFirst().getValue() instanceof ItemStack s && s.isOf(ModBlocks.GATEWAY_EXPERIMENT.asItem())).toList();
			check.accept(gateways.size() == 1 && ((ReconstitutionDisplay) gateways.getFirst()).variants().size() == 9 && ((ReconstitutionDisplay) gateways.getFirst()).flips(), "one page flips through the gateway's nine woods");
			for (int s = 0; s < 9 && gateways.size() == 1; s++) {
				var woods = ((ReconstitutionDisplay) gateways.getFirst()).shown(s * 1_000L, List.of()).stream().filter(e -> !e.isEmpty()).map(e -> Registries.ITEM.getId(e.<ItemStack>castValue().getItem()).getPath())
					.filter(n -> n.matches(".*(_log|_stem|_sapling|_fungus|_propagule)")).map(n -> n.replaceAll("_(log|stem|sapling|fungus|propagule)$", "")).distinct().toList();
				check.accept(woods.size() == 1, "its logs and saplings are of one wood at a time, got " + woods);
			}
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
