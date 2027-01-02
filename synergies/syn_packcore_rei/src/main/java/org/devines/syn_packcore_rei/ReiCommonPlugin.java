package org.devines.syn_packcore_rei;

import me.shedaniel.rei.api.common.plugins.PluginManager;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;
import me.shedaniel.rei.api.common.registry.ReloadStage;
import me.shedaniel.rei.api.common.registry.display.ServerDisplayRegistry;
import org.devines.packcore.PackCore;

/** rei_common entrypoint: once REI has made a page of every recipe, puts those that belong together on one. */
public class ReiCommonPlugin implements REICommonPlugin {
	@Override
	public void postStage(PluginManager<REICommonPlugin> manager, ReloadStage stage) {
		if (stage == ReloadStage.END && PackCore.isEnabled("syn_packcore_rei")) Merging.run(ServerDisplayRegistry.getInstance());
	}
}
