package org.devines.syn_cheloniculture_rei;

import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.entry.EntryRegistry;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.client.BuiltinClientPlugin;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import org.devines.cheloniculture.ModBlocks;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.automation.ModAutomation;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Trait;
import org.devines.cheloniculture.ModPotions;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.block.IncubatorBlockEntity;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.packcore.PackCore;

import java.util.ArrayList;
import java.util.List;

/** rei_client entrypoint: everything shown in REI. */
public class ReiClientPlugin implements REIClientPlugin {
	static final String MOD_ID = "syn_cheloniculture_rei";

	@Override
	public void registerEntries(EntryRegistry registry) {
		if (!PackCore.isEnabled(MOD_ID)) return;
		for (TurtleType t : TurtleTypes.all()) registry.addEntry(TurtleEntries.of(t));
	}

	@Override
	public void registerCategories(CategoryRegistry registry) {
		if (!PackCore.isEnabled(MOD_ID)) return;
		registry.add(new GenomeCategory(), new GeneCategory(), new PathCategory(), new TreeCategory(), new BreedingCategory(), new ProductionCategory());
		registry.addWorkstations(BreedingCategory.ID, EntryStacks.of(ModBlocks.INCUBATOR_ITEM));
	}

	@Override
	public void registerDisplays(DisplayRegistry registry) {
		if (!PackCore.isEnabled(MOD_ID)) return;
		List<EntryIngredient> everyType = TurtleTypes.all().stream().map(ReiClientPlugin::turtle).toList();
		for (TurtleType t : TurtleTypes.all()) {
			for (int page = 0; page < GenomeCategory.pages(t); page++) {
				registry.add(new TurtleDisplay(GenomeCategory.ID, List.of(turtle(t)), List.of(turtle(t)), t, null, page));
			}
		}
		registry.add(new TurtleDisplay(TreeCategory.ID, everyType, everyType, null, null));
		for (TurtleType t : TurtleTypes.all()) {
			if (t != TurtleTypes.GREEN) registry.add(new TurtleDisplay(PathCategory.ID, List.of(), List.of(turtle(t)), t, null));
		}
		for (TurtleTypes.Route r : TurtleTypes.routes()) {
			List<EntryIngredient> parents = new ArrayList<>(List.of(turtle(r.a())));
			if (r.b() != null) parents.add(turtle(r.b()));
			registry.add(new TurtleDisplay(BreedingCategory.ID, parents, List.of(turtle(r.result())), null, r));
		}
		for (TurtleType t : TurtleTypes.all()) {
			if (!t.productive()) continue;
			registry.add(new TurtleDisplay(ProductionCategory.ID, List.of(turtle(t)),
				List.of(ProductionCategory.drops(t), EntryIngredient.of(EntryStacks.of(new ItemStack(Items.TURTLE_SCUTE)))), t, null));
		}

		info(EntryStacks.of(ModBlocks.INCUBATOR_ITEM), "info.incubator", IncubatorBlockEntity.ABSORB_RADIUS,
			IncubatorBlockEntity.BASE_HATCH_TICKS / 20, IncubatorBlockEntity.BASE_HATCH_TICKS / 40, IncubatorBlockEntity.MAX_CLUTCHES);
		info(EntryStacks.of(new ItemStack(ModAutomation.NURSERY_FLOOR)), "info.nursery_floor");
		info(EntryStacks.of(ModPotions.stack(ModPotions.GENE_CATALYST)), "info.catalyst", Genetics.Inheritance.CATALYZED.valueSpread());
		info(EntryStacks.of(ModPotions.stack(ModPotions.GENETIC_STABILIZER)), "info.stabilizer", Genetics.Inheritance.STABILIZED.valueSpread(),
			Genetics.Inheritance.STABILIZED.geneWeight());
		var scannerEntry = List.of(EntryIngredient.of(EntryStacks.of(ModItems.GENOME_SCANNER)));
		for (int page = 0; page < GeneCategory.pages(); page++) {
			registry.add(new TurtleDisplay(GeneCategory.ID, scannerEntry, scannerEntry, null, null, page));
		}
		slotGenes();
	}

	/** The Genome Scanner's information page gives the inheritance rules; the genes themselves have their own page. */
	private static void slotGenes() {
		var scanner = EntryStacks.of(ModItems.GENOME_SCANNER);
		BuiltinClientPlugin.getInstance().registerInformation(scanner, Draw.tr("slot_genes"), lines -> {
			lines.add(Draw.tr("info.slots", Trait.MAX_SLOTS, percent(Genetics.SLOT_MUTATION_CHANCE)));
			lines.add(Draw.tr("info.values", Text.translatable(Gene.YIELD.langKey())));
			return lines;
		});
	}

	private static String percent(double p) { return Draw.percent(p); }

	private static void info(me.shedaniel.rei.api.common.entry.EntryStack<ItemStack> stack, String key, Object... args) {
		BuiltinClientPlugin.getInstance().registerInformation(stack, stack.getValue().getName(), lines -> {
			lines.add(Draw.tr(key, args));
			return lines;
		});
	}

	private static EntryIngredient turtle(TurtleType type) { return EntryIngredient.of(TurtleEntries.of(type)); }
}
