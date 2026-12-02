package org.devines.cheloniculture;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.screen.IncubatorScreenHandler;

public final class ModScreens {
	public static final ScreenHandlerType<IncubatorScreenHandler> INCUBATOR = Registry.register(Registries.SCREEN_HANDLER,
		Identifier.of(Cheloniculture.MOD_ID, "incubator"), new ScreenHandlerType<>(IncubatorScreenHandler::new, FeatureFlags.VANILLA_FEATURES));

	public static void register() {} // forces class load (and therefore registration)

	private ModScreens() {}
}
