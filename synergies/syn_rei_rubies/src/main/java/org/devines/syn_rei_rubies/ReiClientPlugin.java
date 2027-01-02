package org.devines.syn_rei_rubies;

import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry;
import me.shedaniel.rei.api.client.registry.transfer.simple.SimpleTransferHandler;
import me.shedaniel.rei.api.common.util.EntryStacks;
import org.devines.packcore.PackCore;
import org.devines.rubies.ModBlocks;
import org.devines.rubies.client.AutoMachiningTableScreen;
import org.devines.rubies.client.BurrMillScreen;
import org.devines.rubies.client.MachiningTableScreen;
import org.devines.rubies.machine.BurrMillBlockEntity;
import org.devines.rubies.machine.MachiningTableBlockEntity;
import org.devines.rubies.screen.BurrMillScreenHandler;
import org.devines.rubies.screen.MachiningTableScreenHandler;
import org.devines.syn_packcore_rei.Flip;

/** rei_client entrypoint: the Burr Mill and Machining Table pages, opened by the arrow in either machine, with a + that moves the ingredients in. */
public class ReiClientPlugin implements REIClientPlugin {
	@Override
	public void registerCategories(CategoryRegistry registry) {
		if (!PackCore.isEnabled(ReiCommonPlugin.MOD_ID)) return;
		registry.add(new GrindingCategory(), new MachiningCategory());
		registry.addWorkstations(GrindingDisplay.ID, EntryStacks.of(ModBlocks.BURR_MILL));
		registry.addWorkstations(MachiningDisplay.ID, EntryStacks.of(ModBlocks.MACHINING_TABLE), EntryStacks.of(ModBlocks.AUTO_MACHINING_TABLE));
	}

	/** The arrows, where {@link BurrMillScreen} and {@link MachiningTableScreen} draw them. */
	@Override
	public void registerScreens(ScreenRegistry registry) {
		if (!PackCore.isEnabled(ReiCommonPlugin.MOD_ID)) return;
		registry.registerContainerClickArea(new Rectangle(79, BurrMillScreenHandler.SLOT_Y - 1, 22, 15), BurrMillScreen.class, GrindingDisplay.ID);
		registry.registerContainerClickArea(new Rectangle(106, MachiningTableScreenHandler.OUT_Y - 1, 22, 15), MachiningTableScreen.class, MachiningDisplay.ID);
		for (int y : new int[]{AutoMachiningTableScreen.TOP_ARROW_Y, AutoMachiningTableScreen.ARROW_Y})
			registry.registerContainerClickArea(new Rectangle(AutoMachiningTableScreen.ARROW_X, y, 22, 15), AutoMachiningTableScreen.class, MachiningDisplay.ID);
	}

	@Override
	public void registerTransferHandlers(TransferHandlerRegistry registry) {
		if (!PackCore.isEnabled(ReiCommonPlugin.MOD_ID)) return;
		registry.register(SimpleTransferHandler.create(BurrMillScreenHandler.class, GrindingDisplay.ID,
			new SimpleTransferHandler.IntRange(BurrMillBlockEntity.SLOT_INPUT, BurrMillBlockEntity.SLOT_INPUT + 1)));
		registry.register(new PatternTransferHandler());
		registry.register(Flip.marking(SimpleTransferHandler.create(MachiningTableScreenHandler.class, MachiningDisplay.ID,
			new SimpleTransferHandler.IntRange(0, MachiningTableBlockEntity.GRID))));
	}
}
