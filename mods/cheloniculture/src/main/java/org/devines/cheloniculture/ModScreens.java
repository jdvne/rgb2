package org.devines.cheloniculture;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.util.math.BlockPos;
import org.devines.cheloniculture.automation.MachineScreenHandler;
import java.util.function.Supplier;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.Identifier;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.network.codec.PacketCodecs;
import org.devines.cheloniculture.screen.SaddleScreenHandler;
import org.devines.cheloniculture.screen.MinerScreenHandler;
import org.devines.cheloniculture.screen.BarrelScreenHandler;
import org.devines.cheloniculture.screen.StorageScreenHandler;
import org.devines.cheloniculture.screen.IncubatorScreenHandler;

public final class ModScreens {
	public static final ExtendedScreenHandlerType<IncubatorScreenHandler, Boolean> INCUBATOR = Registry.register(Registries.SCREEN_HANDLER,
		Identifier.of(Cheloniculture.MOD_ID, "incubator"), new ExtendedScreenHandlerType<IncubatorScreenHandler, Boolean>(IncubatorScreenHandler::new, PacketCodecs.BOOLEAN.cast()));

	public static final ExtendedScreenHandlerType<SaddleScreenHandler, Integer> SADDLE = Registry.register(Registries.SCREEN_HANDLER,
		Identifier.of(Cheloniculture.MOD_ID, "saddle"), new ExtendedScreenHandlerType<>(
			(id, inv, entity) -> new SaddleScreenHandler(id, inv, inv.player.getWorld().getEntityById(entity) instanceof TurtleEntity t ? t : null),
			PacketCodecs.VAR_INT.cast()));

	/** A storage turtle with more than one page; the opening data is the number of pages. */
	public static final ExtendedScreenHandlerType<StorageScreenHandler, Integer> STORAGE = Registry.register(Registries.SCREEN_HANDLER,
		Identifier.of(Cheloniculture.MOD_ID, "storage"), new ExtendedScreenHandlerType<>((id, inv, pages) -> new StorageScreenHandler(id, inv, (int) pages), PacketCodecs.VAR_INT.cast()));

	/** A barrel turtle: one item and its count. */
	public static final ScreenHandlerType<BarrelScreenHandler> BARREL = Registry.register(Registries.SCREEN_HANDLER,
		Identifier.of(Cheloniculture.MOD_ID, "barrel"), new ScreenHandlerType<>(BarrelScreenHandler::new, net.minecraft.resource.featuretoggle.FeatureFlags.VANILLA_FEATURES));

	public static final ExtendedScreenHandlerType<MinerScreenHandler, Integer> MINER = Registry.register(Registries.SCREEN_HANDLER,
		Identifier.of(Cheloniculture.MOD_ID, "miner"), new ExtendedScreenHandlerType<>((id, inv, entity) -> new MinerScreenHandler(id, inv, (int) entity, false), PacketCodecs.VAR_INT.cast()));

	/** The farmer turtle's screen: the miner's, with a hoe slot and the farmer's tasks. */
	public static final ExtendedScreenHandlerType<MinerScreenHandler, Integer> FARMER = Registry.register(Registries.SCREEN_HANDLER,
		Identifier.of(Cheloniculture.MOD_ID, "farmer"), new ExtendedScreenHandlerType<>((id, inv, entity) -> new MinerScreenHandler(id, inv, (int) entity, true), PacketCodecs.VAR_INT.cast()));

	public static final ExtendedScreenHandlerType<MachineScreenHandler, BlockPos> TANK = machine("tank", () -> ModScreens.TANK, MachineScreenHandler.TANK);
	public static final ExtendedScreenHandlerType<MachineScreenHandler, BlockPos> NURSERY = machine("nursery", () -> ModScreens.NURSERY, MachineScreenHandler.NURSERY);
	public static final ExtendedScreenHandlerType<MachineScreenHandler, BlockPos> TIDE_GATE = machine("tide_gate", () -> ModScreens.TIDE_GATE, MachineScreenHandler.GATE);

	private static ExtendedScreenHandlerType<MachineScreenHandler, BlockPos> machine(String name,
			Supplier<ScreenHandlerType<MachineScreenHandler>> self, MachineScreenHandler.Layout layout) {
		return Registry.register(Registries.SCREEN_HANDLER, Identifier.of(Cheloniculture.MOD_ID, name), new ExtendedScreenHandlerType<>(
			(id, inv, pos) -> new MachineScreenHandler(self.get(), id, inv,
				layout == MachineScreenHandler.NURSERY ? MachineScreenHandler.nursery(inv.player.getWorld().getBlockState(pos)) : layout, pos), BlockPos.PACKET_CODEC));
	}

	public static void register() { MinerScreenHandler.Go.register(); } // forces class load (and therefore registration)

	private ModScreens() {}
}
