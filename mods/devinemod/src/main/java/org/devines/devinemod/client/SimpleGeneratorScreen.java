package org.devines.devinemod.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.devines.devinemod.Spu;
import org.devines.devinemod.machine.SimpleGeneratorBlockEntity;
import org.devines.devinemod.screen.SimpleGeneratorScreenHandler;

/** Fuel, then the flames with an arrow under them, then the battery. The arrow fills toward the next SPU made. */
public class SimpleGeneratorScreen extends MachineScreen<SimpleGeneratorScreenHandler> {
	public SimpleGeneratorScreen(SimpleGeneratorScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title, Spu.GENERATOR_MAX, Gui.SPU);
	}

	@Override
	protected Identifier silhouette(int slot) { return slot == SimpleGeneratorBlockEntity.SLOT_FUEL ? FUEL : BATTERY; }

	@Override
	protected void drawMachine(DrawContext ctx) {
		Gui.flame(ctx, x + 82, y + 22, handler.get(1) / 1000f);
		Gui.arrow(ctx, x + 79, y + 38, handler.get(2) / (float) Spu.GENERATOR_TICKS_PER_SPU, Gui.SPU, Gui.SHADOW);
	}
}
