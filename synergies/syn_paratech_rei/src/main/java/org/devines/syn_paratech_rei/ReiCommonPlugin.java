package org.devines.syn_paratech_rei;

import me.shedaniel.rei.api.common.display.DisplaySerializerRegistry;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;
import me.shedaniel.rei.api.common.registry.display.ServerDisplayRegistry;
import net.minecraft.util.Identifier;
import org.devines.packcore.PackCore;
import org.devines.paratech.recipe.AlloyRecipe;
import org.devines.paratech.recipe.ConversionRecipe;
import org.devines.paratech.recipe.DrugRecipe;
import org.devines.paratech.recipe.ModRecipes;
import org.devines.paratech.recipe.ReconstitutionRecipe;

/** rei_common entrypoint (both sides): turns every alloying, reconstitution, compression, encoding and drug recipe into a REI display. */
public class ReiCommonPlugin implements REICommonPlugin {
	static final String MOD_ID = "syn_paratech_rei";

	@Override
	public void registerDisplaySerializer(DisplaySerializerRegistry registry) {
		if (!PackCore.isEnabled(MOD_ID)) return;
		registry.register(Identifier.of(MOD_ID, "alloying"), AlloyDisplay.SERIALIZER);
		registry.register(Identifier.of(MOD_ID, "reconstitution"), ReconstitutionDisplay.SERIALIZER);
		registry.register(Identifier.of(MOD_ID, "conversion"), ConversionDisplay.SERIALIZER);
		registry.register(Identifier.of(MOD_ID, "drug"), DrugDisplay.SERIALIZER);
	}

	@Override
	public void registerDisplays(ServerDisplayRegistry registry) {
		if (!PackCore.isEnabled(MOD_ID)) return;
		registry.beginRecipeFiller(AlloyRecipe.class).filterType(ModRecipes.ALLOYING).fill(AlloyDisplay::new);
		registry.beginRecipeFiller(ReconstitutionRecipe.class).filterType(ModRecipes.RECONSTITUTION).fill(ReconstitutionDisplay::new);
		for (ConversionRecipe.Kind kind : ConversionRecipe.Kind.values()) registry.beginRecipeFiller(ConversionRecipe.class).filterType(kind.type()).fill(ConversionDisplay::new);
		registry.beginRecipeFiller(DrugRecipe.class).filterType(ModRecipes.DRUG).fill(DrugDisplay::new);
	}
}
