package org.devines.rubies.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/** Flat vanilla-container drawing helpers. */
final class Gui {
	static final int LIGHT = 0xFFFFFFFF, FACE = 0xFFC6C6C6, SHADOW = 0xFF8B8B8B, DARK = 0xFF373737, SLOT = 0xFF8B8B8B, EDGE = 0xFF000000;
	/** A slot that only stands for an item, and one that can't be used now. */
	static final int GHOST_SLOT = 0xFFA8A8B4, UNUSED_SLOT = 0xFFB9B9B9;
	/** SPU everywhere (the battery's item bar is the same cyan), work progress (white, like the furnace arrow), blocked. */
	static final int SPU = 0xFF3FD0F0, WORK = 0xFFFFFFFF, BLOCKED = 0xFFC83C3C;

	static void panel(DrawContext ctx, int x, int y, int w, int h) {
		ctx.fill(x + 1, y, x + w - 1, y + h, EDGE);
		ctx.fill(x, y + 1, x + w, y + h - 1, EDGE);
		ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, LIGHT);
		ctx.fill(x + 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
		ctx.fill(x + 3, y + 3, x + w - 3, y + h - 3, FACE);
	}

	/** An 18x18 sunken square, top-left at (x, y). */
	static void slot(DrawContext ctx, int x, int y, int fill) {
		sunken(ctx, x, y, 18, 18);
		ctx.fill(x + 1, y + 1, x + 17, y + 17, fill);
	}

	/** An item that isn't there, only meant: under a veil of the slot's gray. */
	static void faded(DrawContext ctx, ItemStack stack, int x, int y) {
		ctx.drawItem(stack, x, y);
		ctx.getMatrices().push();
		ctx.getMatrices().translate(0, 0, 180); // over the item, which is drawn with depth
		ctx.fill(x, y, x + 16, y + 16, 0xB0000000 | SLOT & 0xFFFFFF);
		ctx.getMatrices().pop();
	}

	static void sunken(DrawContext ctx, int x, int y, int w, int h) {
		ctx.fill(x, y, x + w, y + h, DARK);
		ctx.fill(x + 1, y + 1, x + w, y + h, LIGHT);
		ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, SLOT);
	}

	/** The SPU gauge: a sunken bar filled bottom-up to {@code fraction}, with a highlight edge and quarter ticks. */
	static void gauge(DrawContext ctx, int x, int y, int w, int h, float fraction, int color) {
		sunken(ctx, x - 1, y - 1, w + 2, h + 2);
		ctx.fill(x, y, x + w, y + h, DARK);
		int fill = Math.round(h * Math.clamp(fraction, 0f, 1f));
		if (fill > 0) {
			ctx.fill(x, y + h - fill, x + w, y + h, color);
			ctx.fill(x, y + h - fill, x + 1, y + h, 0x60FFFFFF);
			ctx.fill(x, y + h - fill, x + w, y + h - fill + 1, 0x60FFFFFF);
		}
		for (int q = 1; q < 4; q++) ctx.fill(x + w - 3, y + h * q / 4, x + w, y + h * q / 4 + 1, 0x60000000);
	}

	/** The blocked red, pulsing between bright and dim twice a second, so a starved machine catches the eye. */
	static int blockedPulse() { return (net.minecraft.util.Util.getMeasuringTimeMs() / 250) % 2 == 0 ? BLOCKED : 0xFF7A2020; }

	private static final String[] BOLT = {"...##", "..##.", ".##..", "#####", "..##.", ".##..", "##..."};

	/** A 5x7 lightning bolt in {@code color} with a dark drop shadow, top-left at (x, y): "no power". */
	static void bolt(DrawContext ctx, int x, int y, int color) {
		for (int pass = 0; pass < 2; pass++)
			for (int r = 0; r < BOLT.length; r++) for (int c = 0; c < 5; c++)
				if (BOLT[r].charAt(c) == '#') {
					int o = pass == 0 ? 1 : 0;
					ctx.fill(x + c + o, y + r + o, x + c + o + 1, y + r + o + 1, pass == 0 ? 0xFF3A1010 : color);
				}
	}

	/** Vanilla's furnace arrow (22x15), filled left to right to {@code fraction}; the rest is {@code empty}. */
	static void arrow(DrawContext ctx, int x, int y, float fraction, int color, int empty) {
		int filled = Math.round(22 * Math.clamp(fraction, 0f, 1f));
		for (int col = 0; col < 22; col++) {
			int half = col < 15 ? 2 : 7 - (col - 15); // shaft, then the head narrowing to a point
			ctx.fill(x + col, y + 7 - half, x + col + 1, y + 8 + half, col < filled ? color : empty);
		}
	}


	/**
	 * Three flames in a 16x14 box (top-left at x, y): a big one in the middle and a smaller one either side. They burn
	 * down together as {@code fraction} drops; the burnt part stays as a gray outline, like vanilla's empty flame.
	 */
	static void flame(DrawContext ctx, int x, int y, float fraction) {
		int litFrom = 14 - Math.round(14 * Math.clamp(fraction, 0f, 1f)); // rows at or below this are lit
		tongue(ctx, x + 2, y + 5, 9, 2, litFrom - 5);
		tongue(ctx, x + 14, y + 5, 9, 2, litFrom - 5);
		tongue(ctx, x + 8, y, 14, 3, litFrom);
	}

	/** One flame centered on column {@code cx}: a pointed tip widening to {@code half} and rounding off at the base. */
	private static void tongue(DrawContext ctx, int cx, int y, int height, int half, int litFrom) {
		for (int row = 0; row < height; row++) {
			float t = row / (float) (height - 1);
			int w = Math.max(1, Math.round(half * (t < 0.65f ? 0.3f + 0.7f * t / 0.65f : 1f - (t - 0.65f) * 1.4f)));
			int color = row < litFrom ? 0xFF6E6E6E : t < 0.35f ? 0xFFFFE27A : t < 0.7f ? 0xFFFFA62B : 0xFFE8551E;
			ctx.fill(cx - w, y + row, cx + w, y + row + 1, color);
		}
	}

	private Gui() {}
}
