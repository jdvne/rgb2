package org.devines.syn_rei_rubies;

import me.shedaniel.rei.api.client.registry.transfer.TransferHandler;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import org.devines.rubies.screen.AutoMachiningTableScreenHandler;

/** The + on a machining page over an auto machining table: sets its pattern, which costs no items. */
final class PatternTransferHandler implements TransferHandler {
	@Override
	public ApplicabilityResult checkApplicable(Context context) {
		return context.getMenu() instanceof AutoMachiningTableScreenHandler && context.getDisplay() instanceof MachiningDisplay
			? ApplicabilityResult.createApplicable() : ApplicabilityResult.createNotApplicable();
	}

	@Override
	public Result handle(Context context) {
		if (!context.isActuallyCrafting()) return Result.createSuccessful();
		var menu = (AutoMachiningTableScreenHandler) context.getMenu();
		var cells = ((MachiningDisplay) context.getDisplay()).choose(context.getMinecraft().player).slots();
		var client = context.getMinecraft();
		client.setScreen(context.getContainerScreen());
		for (int i = 0; i < AutoMachiningTableScreenHandler.GRID; i++) {
			Item item = cells.get(i).isEmpty() ? Items.AIR : cells.get(i).getFirst().getValue() instanceof ItemStack s ? s.getItem() : Items.AIR;
			client.interactionManager.clickButton(menu.syncId, AutoMachiningTableScreenHandler.button(i, item));
		}
		return Result.createSuccessful().blocksFurtherHandling();
	}
}
