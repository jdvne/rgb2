package org.devines.paratech.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.devines.packcore.PackCore;
import org.devines.packcore.Power;
import org.devines.packcore.client.PowerSwitch;
import org.devines.paratech.screen.ParaScreenHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** A code-drawn panel with a frame per slot, sized by its handler. Subclasses draw their parts in {@link #drawMachine}. */
abstract class ParaScreen<T extends ParaScreenHandler> extends HandledScreen<T> {
	private int mouseX, mouseY;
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
		if (powered()) addDrawableChild(PowerSwitch.above(x + handler.playerX, y + handler.playerY));
	}

	/** Whether it is a machine that runs on power, makes it or passes it on: those have the {@link PowerSwitch}. */
	protected boolean powered() { return true; }

	/** Machine parts, relative to the panel at {@link #x}, {@link #y}. */
	protected abstract void drawMachine(DrawContext ctx);

	/** A tooltip for a region of the panel this frame. */
	protected void hover(int rx, int ry, int w, int h, Text text) { if (mouseX >= x + rx && mouseX < x + rx + w && mouseY >= y + ry && mouseY < y + ry + h) hoverText = text; }

	protected void energy(DrawContext ctx, int rx, int ry, int h, int max) {
		Gui.gauge(ctx, x + rx, y + ry, 10, h, handler.get(0) / (float) max, Gui.RF);
		hover(rx - 1, ry - 1, 12, h + 2, Text.translatable("tooltip.paratech.rf", Power.number(handler.get(0)), Power.text(max)));
	}

	/** Why the machine stands still. That it works, or has nothing to work on, its arrow and slots show: no text for those. */
	protected void trouble(DrawContext ctx, String machine, Enum<?> status, int rx, int ry, Object... args) {
		if (!status.name().equals("WORKING")) label(ctx, Text.translatable("gui.paratech." + machine + "." + status.name().toLowerCase(Locale.ROOT), args), rx, ry, true);
	}

	/** Small dark text on the panel. */
	protected void label(DrawContext ctx, Text text, int rx, int ry, boolean centered) {
		ctx.drawText(textRenderer, text, x + rx - (centered ? textRenderer.getWidth(text) / 2 : 0), y + ry, Gui.TEXT, false);
	}

	@Override
	protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
		hoverText = null;
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		Gui.panel(ctx, x, y, backgroundWidth, backgroundHeight);
		for (Slot s : handler.slots) if (s.isEnabled()) Gui.slot(ctx, x + s.x - 1, y + s.y - 1, fill(s));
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
		if (focusedSlot == null && hoverText != null) ctx.drawTooltip(textRenderer, hoverText, mouseX, mouseY);
	}
}
