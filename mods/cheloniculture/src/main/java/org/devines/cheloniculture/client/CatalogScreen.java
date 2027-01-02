package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.genetics.Catalog;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;

import java.util.List;

/** The Genome Scanner's main menu: every type of turtle by generation, a question mark for each not scanned yet, and how complete the player's catalog is. */
public class CatalogScreen extends SheetScreen {
	private static final int W = 290, H = 250, COLUMNS = 8, CELL = 34, GRID_X = 6, GRID_Y = 54, GRID_H = H - GRID_Y - 8, BAR_X = W - 10, BAR_W = 5;
	private final List<TurtleType> types = TurtleTypes.byGeneration();
	private double scroll;
	private boolean dragging;

	public CatalogScreen() {
		super(ModItems.GENOME_SCANNER.getName(), W, H);
		org.devines.packcore.PackCore.signal("cheloniculture:catalog_opened");
	}

	private int rows() { return (types.size() + COLUMNS - 1) / COLUMNS; }

	private int maxScroll() { return Math.max(0, rows() * CELL - GRID_H); }

	private void scrollTo(double to) { scroll = Math.clamp(to, 0, maxScroll()); }

	/** The scanned type at a point given in sheet units, or null: one not scanned yet answers to nothing. */
	private TurtleType at(double mx, double my) {
		int x = left() + GRID_X, y = top() + GRID_Y;
		if (!inside(mx, my, x, y, COLUMNS * CELL, GRID_H)) return null;
		int i = (int) (my - y + (int) scroll) / CELL * COLUMNS + (int) (mx - x) / CELL;
		return i < types.size() && Catalog.of(client.player).scanned(types.get(i)) ? types.get(i) : null;
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		// at full size whatever the sheet's: a tooltip keeps itself inside the window
		TurtleType over = dragging ? null : at(mouseX / fit(), mouseY / fit());
		if (over != null) ctx.drawTooltip(textRenderer, Text.translatable(over.langKey()), mouseX, mouseY);
	}

	@Override
	protected void drawSheet(DrawContext ctx, int mouseX, int mouseY) {
		scrollTo(scroll);
		int x = left(), y = top();
		drawPanel(ctx, x, y);
		Catalog catalog = Catalog.of(client.player);
		ctx.drawText(textRenderer, title, x + 10, y + 8, 0xFFFFFFFF, true);
		statistic(ctx, "screen.cheloniculture.turtle_types", catalog.typeShare(), x, y + 23);
		statistic(ctx, "screen.cheloniculture.complete_genome", catalog.genomeShare(), x, y + 37);

		TurtleType over = dragging ? null : at(mouseX, mouseY);
		int gx = x + GRID_X, gy = y + GRID_Y, off = (int) scroll;
		ctx.fill(gx - 1, gy - 1, x + BAR_X + BAR_W + 1, gy + GRID_H + 1, 0xFF0C120E);
		ctx.enableScissor(gx, gy, gx + COLUMNS * CELL, gy + GRID_H);
		for (int i = 0; i < types.size(); i++) {
			int cx = gx + i % COLUMNS * CELL, cy = gy + i / COLUMNS * CELL - off;
			if (cy + CELL <= gy || cy >= gy + GRID_H) continue;
			TurtleType type = types.get(i);
			cell(ctx, type, catalog.scanned(type), type == over, cx, cy);
		}
		ctx.disableScissor();
		int knob = knob();
		ctx.fill(x + BAR_X, gy, x + BAR_X + BAR_W, gy + GRID_H, 0xFF18211B);
		if (maxScroll() > 0) ctx.fill(x + BAR_X, knobY(), x + BAR_X + BAR_W, knobY() + knob, dragging || inside(mouseX, mouseY, x + BAR_X, gy, BAR_W, GRID_H) ? 0xFFB4C0B8 : 0xFF6C7A71);
	}

	/** A turtle in its frame; a question mark, the same for all, if it isn't scanned. */
	private void cell(DrawContext ctx, TurtleType type, boolean scanned, boolean hovered, int x, int y) {
		ctx.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, hovered ? 0xFFE8EEE9 : scanned ? 0xFF5E8A68 : 0xFF232B26);
		ctx.fill(x + 2, y + 2, x + CELL - 2, y + CELL - 2, scanned ? 0xFF2F4A37 : 0xFF161C18);
		if (!scanned) {
			ctx.getMatrices().push();
			ctx.getMatrices().translate(x + CELL / 2f, y + CELL / 2f, 0);
			ctx.getMatrices().scale(2, 2, 1);
			ctx.drawText(textRenderer, "?", -textRenderer.getWidth("?") / 2, -4, 0xFF59635C, false);
			ctx.getMatrices().pop();
			return;
		}
		portrait(ctx, type, x, y, CELL);
	}

	static void portrait(DrawContext ctx, TurtleType type, int x, int y, int size) {
		ctx.enableScissor(x + 2, y + 2, x + size - 2, y + size - 2);
		TurtlePortrait.draw(ctx, type, x + 2, y + 2, size - 4, size - 4);
		ctx.disableScissor();
	}

	private void statistic(DrawContext ctx, String key, double share, int x, int y) {
		String percent = Catalog.percent(share);
		int bx = x + 104, bw = 134;
		ctx.drawText(textRenderer, Text.translatable(key), x + 10, y, 0xFFD0D8D2, false);
		ctx.fill(bx, y, bx + bw, y + 8, 0xFF0C120E);
		ctx.fill(bx, y, bx + (int) (bw * share), y + 8, share >= 1 ? 0xFFFFD83C : 0xFF6FD66B);
		ctx.drawText(textRenderer, percent, x + W - 10 - textRenderer.getWidth(percent), y, share >= 1 ? 0xFFFFD83C : 0xFFFFFFFF, false);
	}

	private int knob() { return Math.max(16, GRID_H * GRID_H / Math.max(GRID_H, rows() * CELL)); }

	private int knobY() { return top() + GRID_Y + (maxScroll() == 0 ? 0 : (int) ((GRID_H - knob()) * scroll / maxScroll())); }

	private void drag(double my) { scrollTo((my - top() - GRID_Y - knob() / 2.0) / (GRID_H - knob()) * maxScroll()); }

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		double mx = mouseX / fit(), my = mouseY / fit();
		if (button == 0 && inside(mx, my, left() + BAR_X, top() + GRID_Y, BAR_W + 3, GRID_H)) {
			dragging = true;
			drag(my);
			return true;
		}
		TurtleType type = button == 0 ? at(mx, my) : null;
		if (type == null) return super.mouseClicked(mouseX, mouseY, button);
		go(new CatalogPage(type, this));
		return true;
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (!dragging) return super.mouseDragged(mx, my, button, dx, dy);
		drag(my / fit());
		return true;
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		dragging = false;
		return super.mouseReleased(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
		scrollTo(scroll - vertical * CELL / 2);
		return true;
	}
}
