package org.devines.rubies;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.Identifier;
import org.devines.rubies.screen.AutoMachiningTableScreenHandler;
import org.devines.rubies.screen.BatteryBufferScreenHandler;
import org.devines.rubies.screen.BurrMillScreenHandler;
import org.devines.rubies.screen.MachiningTableScreenHandler;
import org.devines.rubies.screen.SimpleGeneratorScreenHandler;

public final class ModScreens {
	public static final ScreenHandlerType<SimpleGeneratorScreenHandler> SIMPLE_GENERATOR = register("simple_generator", SimpleGeneratorScreenHandler::new);
	public static final ScreenHandlerType<MachiningTableScreenHandler> MACHINING_TABLE = register("machining_table", MachiningTableScreenHandler::new);
	public static final ScreenHandlerType<AutoMachiningTableScreenHandler> AUTO_MACHINING_TABLE = register("auto_machining_table", AutoMachiningTableScreenHandler::new);
	public static final ScreenHandlerType<BurrMillScreenHandler> BURR_MILL = register("burr_mill", BurrMillScreenHandler::new);
	public static final ScreenHandlerType<BatteryBufferScreenHandler> BATTERY_BUFFER = register("battery_buffer", BatteryBufferScreenHandler::new);

	private static <T extends ScreenHandler> ScreenHandlerType<T> register(String name, ScreenHandlerType.Factory<T> factory) {
		return Registry.register(Registries.SCREEN_HANDLER, Identifier.of(Rubies.MOD_ID, name), new ScreenHandlerType<>(factory, FeatureFlags.VANILLA_FEATURES));
	}

	public static void register() {}

	private ModScreens() {}
}
