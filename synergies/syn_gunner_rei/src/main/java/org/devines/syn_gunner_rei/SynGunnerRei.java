package org.devines.syn_gunner_rei;

import net.fabricmc.api.ModInitializer;
import org.devines.gunner.Gunner;
import org.devines.packcore.PackCore;

/** The pages come from REI's own entrypoint, {@link ReiClientPlugin}. */
public class SynGunnerRei implements ModInitializer {
	public static final String MOD_ID = "syn_gunner_rei";

	static boolean enabled() { return PackCore.isEnabled(MOD_ID) && Gunner.enabled(); }

	@Override public void onInitialize() {}
}
