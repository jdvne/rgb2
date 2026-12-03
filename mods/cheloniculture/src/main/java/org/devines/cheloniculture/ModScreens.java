package org.devines.cheloniculture;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.util.math.BlockPos;
import org.devines.cheloniculture.automation.MachineScreenHandler;
import java.util.function.Supplier;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.screen.IncubatorScreenHandler;

public final class ModScreens {
	public static final ScreenHandlerType<IncubatorScreenHandler> INCUBATOR = Registry.register(Registries.SCREEN_HANDLER,
		Identifier.of(Cheloniculture.MOD_ID, "incubator"), new ScreenHandlerType<>(IncubatorScreenHandler::new, FeatureFlags.VANILLA_FEATURES));

	public static final ExtendedScreenHandlerType<MachineScreenHandler, BlockPos> TANK = machine("tank", () -> ModScreens.TANK, MachineScreenHandler.TANK);
	public static final ExtendedScreenHandlerType<MachineScreenHandler, BlockPos> NURSERY = machine("nursery", () -> ModScreens.NURSERY, MachineScreenHandler.NURSERY);
	public static final ExtendedScreenHandlerType<MachineScreenHandler, BlockPos> TIDE_GATE = machine("tide_gate", () -> ModScreens.TIDE_GATE, MachineScreenHandler.GATE);

	private static ExtendedScreenHandlerType<MachineScreenHandler, BlockPos> machine(String name,
			Supplier<ScreenHandlerType<MachineScreenHandler>> self, MachineScreenHandler.Layout layout) {
		return Registry.register(Registries.SCREEN_HANDLER, Identifier.of(Cheloniculture.MOD_ID, name), new ExtendedScreenHandlerType<>(
			(id, inv, pos) -> new MachineScreenHandler(self.get(), id, inv, layout, pos), BlockPos.PACKET_CODEC));
	}

	public static void register() {} // forces class load (and therefore registration)

	private ModScreens() {}
}
