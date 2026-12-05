package org.devines.devinemod.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.devines.devinemod.Spu;
import org.devines.devinemod.machine.BurrMillBlockEntity;
import org.devines.devinemod.screen.BurrMillScreenHandler;

/** Ingot in, dust out; the arrow is the grind. With an ingot waiting and too little SPU, the arrow turns red. */
public class BurrMillScreen extends MachineScreen<BurrMillScreenHandler> {
	public BurrMillScreen(BurrMillScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title, Spu.MILL_MAX, Gui.SPU);
	}

	@Override
	protected Identifier silhouette(int slot) { return slot == BurrMillBlockEntity.SLOT_INPUT ? INGOT : null; }

	@Override
	protected void drawMachine(DrawContext ctx) {
		int progress = handler.get(1), time = handler.get(2), ax = 79, ay = BurrMillScreenHandler.SLOT_Y - 1;
		boolean starved = time == 0 && handler.get(0) < Spu.MILL_PER_GRIND && handler.getSlot(BurrMillBlockEntity.SLOT_INPUT).hasStack();
		Gui.arrow(ctx, x + ax, y + ay, time > 0 ? progress / (float) time : 0, Gui.WORK, starved ? Gui.BLOCKED : Gui.SHADOW);
		if (starved) hover(ax, ay, 22, 15, Text.translatable("gui.devinemod.needs", Spu.MILL_PER_GRIND));
	}
}
