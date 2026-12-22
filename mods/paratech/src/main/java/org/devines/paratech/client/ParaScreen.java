package org.devines.paratech.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.devines.packcore.PackCore;
import org.devines.paratech.screen.ParaScreenHandler;
import org.jetbrains.annotations.Nullable;

/** A code-drawn panel with a frame per slot, sized by its handler. Subclasses draw their parts in {@link #drawMachine}. */
abstract class ParaScreen<T extends ParaScreenHandler> extends HandledScreen<T> {
	private int hoverX, hoverY, hoverW, hoverH;
	@Nullable private Text hoverText;

	ParaScreen(T handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		backgroundWidth = handler.width;
		backgroundHeight = handler.height;
		playerInventoryTitleX = handler.playerX;
		playerInventoryTitleY = handler.playerY - 11;
	}

	@Override
	protected void init() {
		super.init();
		PackCore.signal("paratech:screen:" + Registries.SCREEN_HANDLER.getId(handler.getType()).getPath());
		titleX = (backgroundWidth - textRenderer.getWidth(title)) / 2;
	}

	/** Machine parts, relative to the panel at {@link #x}, {@link #y}. */
	protected abstract void drawMachine(DrawContext ctx);

	/** A tooltip for a region of the panel this frame (one region at a time). */
	protected void hover(int rx, int ry, int w, int h, Text text) { hoverX = x + rx; hoverY = y + ry; hoverW = w; hoverH = h; hoverText = text; }

	protected void energy(DrawContext ctx, int rx, int ry, int h, int max) {
		Gui.gauge(ctx, x + rx, y + ry, 10, h, handler.get(0) / (float) max, Gui.RF);
		hover(rx - 1, ry - 1, 12, h + 2, Text.translatable("tooltip.paratech.rf", handler.get(0), max));
	}

	/** Small dark text on the panel. */
	protected void label(DrawContext ctx, Text text, int rx, int ry, boolean centered) {
		ctx.drawText(textRenderer, text, x + rx - (centered ? textRenderer.getWidth(text) / 2 : 0), y + ry, Gui.TEXT, false);
	}

	@Override
	protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
		hoverText = null;
		Gui.panel(ctx, x, y, backgroundWidth, backgroundHeight);
		for (Slot s : handler.slots) Gui.slot(ctx, x + s.x - 1, y + s.y - 1, fill(s));
		drawMachine(ctx);
	}

	/** The color inside a slot's frame. */
	protected int fill(Slot slot) { return slot instanceof ParaScreenHandler.Ghost ? ghostFill() : Gui.SHADOW; }

	/** Ghost slots that only stand for an item are drawn paler than real ones. */
	protected int ghostFill() { return 0xFFA8A8B4; }

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		drawMouseoverTooltip(ctx, mouseX, mouseY);
		if (focusedSlot == null && hoverText != null && mouseX >= hoverX && mouseX < hoverX + hoverW && mouseY >= hoverY && mouseY < hoverY + hoverH)
			ctx.drawTooltip(textRenderer, hoverText, mouseX, mouseY);
	}
}
