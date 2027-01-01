package org.devines.syn_paratech_rei;

import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.client.BuiltinClientPlugin;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import net.minecraft.block.Block;
import net.minecraft.item.ItemConvertible;
import net.minecraft.text.Text;
import org.devines.packcore.PackCore;
import org.devines.packcore.Power;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.Tuning;

/** rei_client entrypoint: the alloying, reconstitution, hyper-compression, material encoding and drug machine pages, how to get each kind of data, and what no recipe shows about a few things. */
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
		if (!PackCore.isEnabled(ReiCommonPlugin.MOD_ID)) return;
		DataDisplay.all().forEach(registry::add);
		info(ModItems.AMNESIA_WORM_ESSENCE, "essence");
		info(ModBlocks.PROCESSING_EXPERIMENT_2, "processing_experiment_2", Power.asText(Rf.PROCESSING_2_COST));
		for (Block b : new Block[]{ModBlocks.ENCODED_SCRAP, ModBlocks.MEKHANITE_BLOCK}) info(b, "processing_2_makes", ModBlocks.PROCESSING_EXPERIMENT_2.getName());
		info(ModBlocks.GLYPH_EXPERIMENT, "glyph_experiment", Tuning.EXPERIMENT_RADIUS, Tuning.EXPERIMENT_TOP);
	}

	/** An information page, for what can't be guessed and no recipe shows. Items themselves carry no such text. */
	private static void info(ItemConvertible item, String key, Object... args) {
		var stack = EntryStacks.of(item);
		BuiltinClientPlugin.getInstance().registerInformation(stack, stack.getValue().getName(), lines -> {
			lines.add(Text.translatable("rei.syn_paratech_rei.info." + key, args));
			return lines;
		});
	}
}
