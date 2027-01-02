package org.devines.rubies.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.devines.rubies.Spu;
import org.devines.rubies.screen.AutoMachiningTableScreenHandler;

/** The pattern over the stock, each with an arrow to what it makes. Stock slots that are out show what goes in them, and those of blank cells are flat. */
public class AutoMachiningTableScreen extends MachineScreen<AutoMachiningTableScreenHandler> {
	public static final int ARROW_X = 106, TOP_ARROW_Y = AutoMachiningTableScreenHandler.PATTERN_Y + 10, ARROW_Y = AutoMachiningTableScreenHandler.STOCK_Y + 10;

	public AutoMachiningTableScreen(AutoMachiningTableScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title, Spu.AUTO_TABLE_MAX, Gui.SPU);
		playerY = AutoMachiningTableScreenHandler.PLAYER_Y;
		backgroundHeight = playerY + 82;
		playerInventoryTitleY = playerY - 12;
	}

	@Override
	protected void drawMachine(DrawContext ctx) {
		boolean powered = handler.get(0) >= Spu.AUTO_TABLE_PER_CRAFT;
		label(ctx, "gui.rubies.pattern", AutoMachiningTableScreenHandler.PATTERN_Y);
		label(ctx, "gui.rubies.stock", AutoMachiningTableScreenHandler.STOCK_Y);
		Gui.arrow(ctx, x + ARROW_X, y + TOP_ARROW_Y, 0, Gui.WORK, Gui.SHADOW);
		Gui.arrow(ctx, x + ARROW_X, y + ARROW_Y, handler.get(1) / (float) Spu.AUTO_TABLE_TICKS, Gui.WORK, powered ? Gui.SHADOW : Gui.blockedPulse());
		if (!powered) noPower(ctx, 136, AutoMachiningTableScreenHandler.STOCK_Y - 11, Spu.AUTO_TABLE_PER_CRAFT, true);
	}

	private void label(DrawContext ctx, String key, int gridY) {
		ctx.drawText(textRenderer, Text.translatable(key), x + AutoMachiningTableScreenHandler.GRID_X - 1, y + gridY - 11, 0xFF404040, false);
	}

	@Override
	protected int fill(Slot slot) {
		ItemStack wanted = handler.wanted(slot);
		return slot instanceof AutoMachiningTableScreenHandler.Ghost ? Gui.GHOST_SLOT : wanted != null && wanted.isEmpty() && !slot.hasStack() ? Gui.UNUSED_SLOT : Gui.SLOT;
	}

	@Override
	protected void drawSlot(DrawContext ctx, Slot slot) {
		super.drawSlot(ctx, slot);
		ItemStack wanted = handler.wanted(slot);
		if (wanted != null && !wanted.isEmpty() && !slot.hasStack()) Gui.faded(ctx, wanted, slot.x, slot.y);
	}
}
