package org.devines.rubies.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import org.devines.rubies.Spu;
import org.devines.rubies.screen.MachiningTableScreenHandler;

/** The 4x2 grid, an arrow, the result. Without enough SPU for a craft the arrow pulses red over a "Needs N SPU" sign. */
public class MachiningTableScreen extends MachineScreen<MachiningTableScreenHandler> {
	public MachiningTableScreen(MachiningTableScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title, Spu.TABLE_MAX, Gui.SPU);
	}

	@Override
	protected void drawMachine(DrawContext ctx) {
		int ax = 106, ay = MachiningTableScreenHandler.OUT_Y - 1;
		boolean powered = handler.get(0) >= Spu.TABLE_PER_CRAFT;
		Gui.arrow(ctx, x + ax, y + ay, 0, Gui.WORK, powered ? Gui.SHADOW : Gui.blockedPulse());
		if (!powered) noPower(ctx, 133, MachiningTableScreenHandler.OUT_Y + 29, Spu.TABLE_PER_CRAFT, true);
	}
}
