package org.devines.paratech.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Util;

/** Flat vanilla-container drawing helpers (the same look as Rubies' machine screens). */
final class Gui {
	static final int LIGHT = 0xFFFFFFFF, FACE = 0xFFC6C6C6, SHADOW = 0xFF8B8B8B, DARK = 0xFF373737, EDGE = 0xFF000000, TEXT = 0xFF404040;
	static final int RF = 0xFFF2D93B, WORK = 0xFFFFFFFF, BLOCKED = 0xFFC83C3C, HEAT = 0xFFFF7A1E, GHOST = 0x90C6C6C6, DATA = 0xFF5CF08A;

	static void panel(DrawContext ctx, int x, int y, int w, int h) {
		ctx.fill(x + 1, y, x + w - 1, y + h, EDGE);
		ctx.fill(x, y + 1, x + w, y + h - 1, EDGE);
		ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, LIGHT);
		ctx.fill(x + 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
		ctx.fill(x + 3, y + 3, x + w - 3, y + h - 3, FACE);
	}

	static void slot(DrawContext ctx, int x, int y, int fill) {
		ctx.fill(x, y, x + 18, y + 18, DARK);
		ctx.fill(x + 1, y + 1, x + 18, y + 18, LIGHT);
		ctx.fill(x + 1, y + 1, x + 17, y + 17, fill);
	}

	/** An item that isn't there: what goes in a slot. */
	static void faded(DrawContext ctx, ItemStack stack, int x, int y) {
		ctx.drawItem(stack, x, y);
		ctx.getMatrices().push();
		ctx.getMatrices().translate(0, 0, 180);
		ctx.fill(x, y, x + 16, y + 16, GHOST);
		ctx.getMatrices().pop();
	}

	/** A sunken bar filled bottom-up to {@code fraction}. */
	static void gauge(DrawContext ctx, int x, int y, int w, int h, float fraction, int color) {
		ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, LIGHT);
		ctx.fill(x - 1, y - 1, x + w, y + h, DARK);
		ctx.fill(x, y, x + w, y + h, DARK);
		int fill = Math.round(h * Math.clamp(fraction, 0f, 1f));
		if (fill > 0) {
			ctx.fill(x, y + h - fill, x + w, y + h, color);
			ctx.fill(x, y + h - fill, x + 1, y + h, 0x60FFFFFF);
		}
		for (int q = 1; q < 4; q++) ctx.fill(x + w - 3, y + h * q / 4, x + w, y + h * q / 4 + 1, 0x60000000);
	}

	/** A sunken bar filled left to right to {@code fraction}. */
	static void bar(DrawContext ctx, int x, int y, int w, int h, float fraction, int color) {
		ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, LIGHT);
		ctx.fill(x - 1, y - 1, x + w, y + h, DARK);
		ctx.fill(x, y, x + w, y + h, DARK);
		int fill = Math.round(w * Math.clamp(fraction, 0f, 1f));
		if (fill > 0) { ctx.fill(x, y, x + fill, y + h, color); ctx.fill(x, y, x + fill, y + 1, 0x60FFFFFF); }
	}

	/** Red, pulsing twice a second: no power. */
	static int blockedPulse() { return Util.getMeasuringTimeMs() / 250 % 2 == 0 ? BLOCKED : 0xFF7A2020; }

	/** Vanilla's furnace arrow (22x15), filled left to right to {@code fraction}; the rest is {@code empty}. */
	static void arrow(DrawContext ctx, int x, int y, float fraction, int color, int empty) {
		int filled = Math.round(22 * Math.clamp(fraction, 0f, 1f));
		for (int col = 0; col < 22; col++) {
			int half = col < 15 ? 2 : 7 - (col - 15);
			ctx.fill(x + col, y + 7 - half, x + col + 1, y + 8 + half, col < filled ? color : empty);
		}
	}

	/** A small arrow pointing down (11x12), filled top to bottom. */
	static void downArrow(DrawContext ctx, int x, int y, float fraction, int color, int empty) {
		int filled = Math.round(12 * Math.clamp(fraction, 0f, 1f));
		for (int row = 0; row < 12; row++) {
			int half = row < 6 ? 1 : 5 - (row - 6);
			ctx.fill(x + 5 - half, y + row, x + 6 + half, y + row + 1, row < filled ? color : empty);
		}
	}

	private Gui() {}
}
