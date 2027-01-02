package org.devines.rubies.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.devines.rubies.Rubies;
import org.devines.rubies.screen.MachineScreenHandler;
import org.devines.packcore.PackCore;
import org.devines.packcore.Power;
import org.devines.packcore.client.PowerSwitch;
import org.jetbrains.annotations.Nullable;

/**
 * Vanilla-styled machine screen drawn in code (no GUI texture): a gray panel, a sunken frame per slot with a gray
 * silhouette while it's empty, and an SPU gauge on the left (hover for the number). Machines add their own parts in
 * {@link #drawMachine}; a {@link #hover} region shows a one-line tooltip.
 */
public abstract class MachineScreen<T extends MachineScreenHandler> extends HandledScreen<T> {
	protected static final Identifier FUEL = icon("slot_fuel"), BATTERY = icon("slot_battery"), INGOT = icon("slot_ingot");
	protected static final int GAUGE_X = 10, GAUGE_Y = 17, GAUGE_W = 10, GAUGE_H = 52;
	private final int maxEnergy, color;
	/** Where the player's inventory starts; a taller screen sets it, and the height. */
	protected int playerY = 84;
	private int hoverX, hoverY, hoverW, hoverH;
	@Nullable private Text hoverText;

	protected MachineScreen(T handler, PlayerInventory inventory, Text title, int maxEnergy, int color) {
		super(handler, inventory, title);
		this.maxEnergy = maxEnergy;
		this.color = color;
		backgroundWidth = 176;
		backgroundHeight = 166;
	}

	private static Identifier icon(String name) { return Identifier.of(Rubies.MOD_ID, "textures/gui/" + name + ".png"); }

	@Override
	protected void init() {
		super.init();
		PackCore.signal("rubies:screen:" + Registries.SCREEN_HANDLER.getId(handler.getType()).getPath()); // playtest probe (no-op without the playtest mod)
		titleX = (backgroundWidth - textRenderer.getWidth(title)) / 2;
		addDrawableChild(PowerSwitch.above(x + 8, y + playerY));
	}

	/** Machine-specific parts, relative to the panel at {@link #x}, {@link #y}. */
	protected abstract void drawMachine(DrawContext ctx);

	/** The silhouette an empty machine slot shows (null: none). */
	@Nullable protected Identifier silhouette(int slot) { return null; }

	/** The color of a slot's square. */
	protected int fill(Slot slot) { return Gui.SLOT; }

	/**
	 * The "not enough power" sign: a red bolt and "Needs N SPU" (or RF) at (rx, ry) on the panel, centered on {@code rx} when
	 * {@code centered}, else starting there. Draw the arrow with {@link Gui#blockedPulse} alongside it.
	 */
	protected void noPower(DrawContext ctx, int rx, int ry, int need, boolean centered) {
		Text text = Text.translatable("gui.rubies.needs", Power.text(need));
		int w = 5 + 3 + textRenderer.getWidth(text), left = x + (centered ? rx - w / 2 : rx);
		Gui.bolt(ctx, left, y + ry + 1, Gui.BLOCKED);
		ctx.drawText(textRenderer, text, left + 8, y + ry, Gui.BLOCKED, false);
	}

	/** A tooltip for a region of the panel this frame (one region at a time). */
	protected void hover(int rx, int ry, int w, int h, Text text) { hoverX = x + rx; hoverY = y + ry; hoverW = w; hoverH = h; hoverText = text; }

	@Override
	protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
		hoverText = null;
		Gui.panel(ctx, x, y, backgroundWidth, backgroundHeight);
		for (Slot s : handler.slots) Gui.slot(ctx, x + s.x - 1, y + s.y - 1, fill(s));
		for (int i = 0; i < handler.machineSlots(); i++) {
			Slot s = handler.slots.get(i);
			Identifier icon = s.hasStack() ? null : silhouette(i);
			if (icon != null) ctx.drawTexture(RenderLayer::getGuiTextured, icon, x + s.x, y + s.y, 0f, 0f, 16, 16, 16, 16);
		}
		Gui.gauge(ctx, x + GAUGE_X, y + GAUGE_Y, GAUGE_W, GAUGE_H, handler.get(0) / (float) maxEnergy, color);
		drawMachine(ctx);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		drawMouseoverTooltip(ctx, mouseX, mouseY);
		if (focusedSlot != null) return;
		if (inside(mouseX, mouseY, x + GAUGE_X - 1, y + GAUGE_Y - 1, GAUGE_W + 2, GAUGE_H + 2))
			ctx.drawTooltip(textRenderer, Text.translatable("tooltip.rubies.spu", Power.number(handler.get(0)), Power.text(maxEnergy)), mouseX, mouseY);
		else if (hoverText != null && inside(mouseX, mouseY, hoverX, hoverY, hoverW, hoverH))
			ctx.drawTooltip(textRenderer, hoverText, mouseX, mouseY);
	}

	private static boolean inside(int mx, int my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
}
