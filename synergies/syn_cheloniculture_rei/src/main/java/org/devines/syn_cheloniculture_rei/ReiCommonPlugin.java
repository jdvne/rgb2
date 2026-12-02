package org.devines.syn_cheloniculture_rei;

import me.shedaniel.rei.api.common.entry.type.EntryTypeRegistry;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;
import org.devines.packcore.PackCore;

/** rei_common entrypoint: the turtle entry type. */
public class ReiCommonPlugin implements REICommonPlugin {
	@Override
	public void registerEntryTypes(EntryTypeRegistry registry) {
		if (!PackCore.isEnabled(ReiClientPlugin.MOD_ID)) return;
		registry.register(TurtleEntries.TYPE, TurtleEntries.DEFINITION);
	}
}
