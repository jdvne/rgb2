package org.devines.rubies.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.devines.rubies.Spu;
import org.devines.rubies.screen.BatteryBufferScreenHandler;

/** One battery slot; the gauge on the left is the buffer's store. */
public class BatteryBufferScreen extends MachineScreen<BatteryBufferScreenHandler> {
	public BatteryBufferScreen(BatteryBufferScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title, Spu.BUFFER_MAX, Gui.SPU);
	}

	@Override
	protected Identifier silhouette(int slot) { return BATTERY; }

	@Override
	protected void drawMachine(DrawContext ctx) {}
}
