package org.devines.syn_packcore_rei;

import dev.architectury.event.EventResult;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import org.devines.packcore.PackCore;

/** rei_client entrypoint: changes to REI itself that belong to no one mod. */
public class ReiClientPlugin implements REIClientPlugin {
	/** Hides REI's "Tags" tab. Asked each time recipes are looked up, whatever the player's own REI config says. */
	@Override
	public void registerCategories(CategoryRegistry registry) {
		if (PackCore.isEnabled("syn_packcore_rei")) registry.registerVisibilityPredicate(ReiClientPlugin::visibility);
	}

	static EventResult visibility(DisplayCategory<?> category) {
		return category.getCategoryIdentifier().equals(BuiltinPlugin.TAG) ? EventResult.interruptFalse() : EventResult.pass();
	}
}
