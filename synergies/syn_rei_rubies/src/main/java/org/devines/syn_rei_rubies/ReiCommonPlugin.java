package org.devines.syn_rei_rubies;

import me.shedaniel.rei.api.common.display.DisplaySerializerRegistry;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;
import me.shedaniel.rei.api.common.registry.display.ServerDisplayRegistry;
import net.minecraft.util.Identifier;
import org.devines.packcore.PackCore;
import org.devines.rubies.recipe.GrindingRecipe;
import org.devines.rubies.recipe.MachiningRecipe;
import org.devines.rubies.recipe.ModRecipes;

/** rei_common entrypoint (both sides): turns every burr mill and machining table recipe, whichever mod adds it, into REI displays. */
public class ReiCommonPlugin implements REICommonPlugin {
	static final String MOD_ID = "syn_rei_rubies";

	@Override
	public void registerDisplaySerializer(DisplaySerializerRegistry registry) {
		if (!PackCore.isEnabled(MOD_ID)) return;
		registry.register(Identifier.of(MOD_ID, "grinding"), GrindingDisplay.SERIALIZER);
		registry.register(Identifier.of(MOD_ID, "machining"), MachiningDisplay.SERIALIZER);
	}

	@Override
	public void registerDisplays(ServerDisplayRegistry registry) {
		if (!PackCore.isEnabled(MOD_ID)) return;
		registry.beginRecipeFiller(GrindingRecipe.class).filterType(ModRecipes.GRINDING).fill(GrindingDisplay::new);
		registry.beginRecipeFiller(MachiningRecipe.class).filterType(ModRecipes.MACHINING).fillMultiple(MachiningDisplay::of);
	}
}
