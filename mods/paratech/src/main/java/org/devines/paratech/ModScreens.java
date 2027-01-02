package org.devines.paratech;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.resource.featuretoggle.FeatureFlags;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import org.devines.paratech.bridge.BridgeKind;
import org.devines.paratech.recipe.ConversionRecipe;
import org.devines.paratech.screen.AlloyScreenHandler;
import org.devines.paratech.screen.BreakingMachineScreenHandler;
import org.devines.paratech.screen.BridgeScreenHandler;
import org.devines.paratech.screen.ConverterScreenHandler;
import org.devines.paratech.screen.CrafterScreenHandler;
import org.devines.paratech.screen.DamageMachineScreenHandler;
import org.devines.paratech.screen.DrugMachineScreenHandler;
import org.devines.paratech.screen.EnergyScreenHandler;
import org.devines.paratech.screen.FilterScreenHandler;
import org.devines.paratech.screen.HandiworkScreenHandler;
import org.devines.paratech.screen.ProcessingExperimentScreenHandler;
import org.devines.paratech.screen.PlacingMachineScreenHandler;
import org.devines.paratech.screen.ReconstitutionTableScreenHandler;
import org.devines.paratech.screen.StorageScreenHandler;
import org.devines.paratech.screen.WorkScreenHandler;

public final class ModScreens {
	public static final ScreenHandlerType<AlloyScreenHandler> ALLOY_FURNACE = register("alloy_furnace", (id, inv) -> new AlloyScreenHandler(id, inv, false));
	public static final ScreenHandlerType<AlloyScreenHandler> ALLOY_MACHINE = register("alloy_machine", (id, inv) -> new AlloyScreenHandler(id, inv, true));
	public static final ScreenHandlerType<BreakingMachineScreenHandler> BREAKING_MACHINE = register("breaking_machine", BreakingMachineScreenHandler::new);
	public static final ScreenHandlerType<DamageMachineScreenHandler> DAMAGE_MACHINE = register("damage_machine", DamageMachineScreenHandler::new);
	public static final ScreenHandlerType<ConverterScreenHandler> HYPER_COMPRESSION_MACHINE = register("hyper_compression_machine", (id, inv) -> new ConverterScreenHandler(id, inv, ConversionRecipe.Kind.COMPRESSION));
	public static final ScreenHandlerType<ConverterScreenHandler> MATERIAL_ENCODING_MACHINE = register("material_encoding_machine", (id, inv) -> new ConverterScreenHandler(id, inv, ConversionRecipe.Kind.ENCODING));
	public static final ScreenHandlerType<ProcessingExperimentScreenHandler> PROCESSING_EXPERIMENT = register("processing_experiment", ProcessingExperimentScreenHandler::new);
	public static final ScreenHandlerType<ReconstitutionTableScreenHandler> RECONSTITUTION_TABLE = register("reconstitution_table", ReconstitutionTableScreenHandler::new);
	public static final ScreenHandlerType<CrafterScreenHandler> CRAFTING_MACHINE = register("crafting_machine", (id, inv) -> new CrafterScreenHandler(id, inv, false));
	public static final ScreenHandlerType<CrafterScreenHandler> RECONSTITUTION_MACHINE = register("reconstitution_machine", (id, inv) -> new CrafterScreenHandler(id, inv, true));
	public static final ScreenHandlerType<EnergyScreenHandler> BATTERY_BANK = register("electronum_battery_bank", (id, inv) -> new EnergyScreenHandler(id, inv, true));
	public static final ScreenHandlerType<EnergyScreenHandler> GENERATOR = register("generator", (id, inv) -> new EnergyScreenHandler(id, inv, false));
	public static final ScreenHandlerType<StorageScreenHandler> CONTAINER = register("container", (id, inv) -> new StorageScreenHandler(id, inv, 1));
	public static final ScreenHandlerType<StorageScreenHandler> CATALOG = register("catalog", (id, inv) -> new StorageScreenHandler(id, inv, 64));
	public static final ScreenHandlerType<HandiworkScreenHandler> HANDIWORK_MACHINE = register("handiwork_machine", HandiworkScreenHandler::new);
	public static final ScreenHandlerType<WorkScreenHandler> FURNACE_MACHINE = register("furnace_machine", WorkScreenHandler::new);
	public static final ScreenHandlerType<PlacingMachineScreenHandler> PLACING_MACHINE = register("placing_machine", PlacingMachineScreenHandler::new);
	public static final ScreenHandlerType<DrugMachineScreenHandler> DRUG_MACHINE = register("drug_machine", DrugMachineScreenHandler::new);
	public static final ScreenHandlerType<BridgeScreenHandler> ITEM_BRIDGE = register("item_bridge", (id, inv) -> new BridgeScreenHandler(id, inv, BridgeKind.ITEM));
	public static final ScreenHandlerType<BridgeScreenHandler> POWER_BRIDGE = register("power_bridge", (id, inv) -> new BridgeScreenHandler(id, inv, BridgeKind.POWER));
	public static final ScreenHandlerType<FilterScreenHandler> FILTER = register("tube_filter", FilterScreenHandler::new);

	private static <T extends ScreenHandler> ScreenHandlerType<T> register(String name, ScreenHandlerType.Factory<T> factory) {
		return Registry.register(Registries.SCREEN_HANDLER, Paratech.id(name), new ScreenHandlerType<>(factory, FeatureFlags.VANILLA_FEATURES));
	}

	public static void register() {}

	private ModScreens() {}
}
