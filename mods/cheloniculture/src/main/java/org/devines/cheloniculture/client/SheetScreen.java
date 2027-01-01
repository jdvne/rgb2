package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

/** A panel of a fixed size in the middle of the window, drawn smaller where it doesn't fit. What the Genome Scanner shows is on these. */
abstract class SheetScreen extends Screen {
	private final int sheetWidth, sheetHeight;

	SheetScreen(Text title, int width, int height) {
		super(title);
		sheetWidth = width;
		sheetHeight = height;
	}

	/** Draws everything, in sheet units (see {@link #fit}); the mouse is in them too. */
	protected abstract void drawSheet(DrawContext ctx, int mouseX, int mouseY);

	/** The sheet's background. */
	protected void drawPanel(DrawContext ctx, int x, int y) {
		ctx.fill(x - 2, y - 2, x + sheetWidth + 2, y + sheetHeight + 2, 0xFF000000);
		ctx.fill(x, y, x + sheetWidth, y + sheetHeight, 0xFF1E2A22);
	}

	/** Room the panel needs around the sheet: each side, above, below. */
	protected int marginX() { return 6; }

	protected int marginTop() { return 4; }

	protected int marginBottom() { return 4; }

	/**
	 * How much the sheet is shrunk to fit the window: 1 when it fits. At large GUI scales the screen is only 240-270 units
	 * tall, less than the sheet. Prefers a whole number of real pixels per unit (a smaller GUI scale), so the text stays crisp.
	 */
	protected final float fit() {
		double fits = Math.min(1, Math.min(width / (double) (sheetWidth + 2 * marginX()), height / (double) (sheetHeight + marginTop() + marginBottom())));
		if (fits >= 1 || client == null) return 1;
		double gui = client.getWindow().getScaleFactor(), crisp = Math.floor(gui * fits) / gui;
		return (float) (crisp >= fits * 0.7 ? crisp : fits);
	}

	/** The window's size in the sheet's own (possibly shrunk) units; everything is laid out in these. */
	protected final int viewWidth() { return (int) (width / fit()); }

	protected final int viewHeight() { return (int) (height / fit()); }

	protected int left() { return (viewWidth() - sheetWidth) / 2; }

	protected int top() { return (viewHeight() - sheetHeight - marginTop() - marginBottom()) / 2 + marginTop(); }

	static boolean inside(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

	/** Opens another sheet from a click on this one. */
	protected final void go(Screen next) {
		client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1f));
		client.setScreen(next);
	}

	@Override
	public boolean shouldPause() { return false; }

	/** The inventory key (E) closes the sheet, like any other GUI. */
	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (client != null && client.options.inventoryKey.matchesKey(keyCode, scanCode)) { close(); return true; }
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		float fit = fit();
		ctx.getMatrices().push();
		ctx.getMatrices().scale(fit, fit, 1);
		drawSheet(ctx, (int) (mouseX / fit), (int) (mouseY / fit));
		ctx.getMatrices().pop();
	}
}
