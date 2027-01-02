package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.devines.cheloniculture.genetics.Catalog;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Trait;
import org.devines.cheloniculture.genetics.TurtleType;

/** One scanned type in the Genome Scanner's catalog: the slot genes and the gene values the player has found on it. */
public class CatalogPage extends SheetScreen {
	private static final int W = 290, H = 250, SLOTS_Y = 52, SLOT_W = 90, SLOT_H = 14, VALUES_Y = 154, LINE_X = 78, STEP = 18, LINE_ROW = 10;
	private final TurtleType type;
	/** Where the back arrow leads; kept, so that the menu is still scrolled to where it was. */
	private final CatalogScreen menu;

	public CatalogPage(TurtleType type, CatalogScreen menu) {
		super(Text.translatable(type.langKey()), W, H);
		this.type = type;
		this.menu = menu;
		org.devines.packcore.PackCore.signal("cheloniculture:catalog_page");
	}

	private boolean onBack(double mx, double my) { return inside(mx, my, left() + 8, top() + 8, 16, 16); }

	@Override
	protected void drawSheet(DrawContext ctx, int mouseX, int mouseY) {
		Catalog catalog = Catalog.of(client.player);
		if (!catalog.scanned(type)) { client.setScreen(menu); return; } // the catalog was cleared, or the scan isn't in yet
		int x = left(), y = top();
		drawPanel(ctx, x, y);
		boolean back = onBack(mouseX, mouseY);

		ctx.fill(x + 8, y + 8, x + 24, y + 24, back ? 0xFF3C5344 : 0xFF0C120E);
		for (int i = 0; i < 5; i++) ctx.fill(x + 12 + i, y + 15 - i, x + 13 + i, y + 17 + i, back ? 0xFFFFFFFF : 0xFFB4C0B8); // an arrowhead
		ctx.fill(x + 31, y + 6, x + 71, y + 46, 0xFF5E8A68);
		ctx.fill(x + 32, y + 7, x + 70, y + 45, 0xFF2F4A37);
		CatalogScreen.portrait(ctx, type, x + 30, y + 5, 42);
		ctx.drawText(textRenderer, title, x + 80, y + 22, 0xFF000000 | type.tint(), true);

		ctx.drawText(textRenderer, Text.translatable("screen.cheloniculture.slots"), x + 10, y + SLOTS_Y, 0xFFFFFFFF, true);
		for (Trait gene : Trait.values()) {
			boolean found = catalog.found(type, gene);
			int sx = x + 10 + gene.ordinal() % 3 * SLOT_W, sy = y + SLOTS_Y + 12 + gene.ordinal() / 3 * SLOT_H;
			ctx.fill(sx, sy, sx + SLOT_W - 2, sy + SLOT_H - 2, found ? 0xFF2F4A37 : 0xFF161C18);
			ctx.drawText(textRenderer, found ? gene.symbol() : gene.symbol().withColor(0x4A524D), sx + 3, sy + 2, 0xFFFFFFFF, false);
			ctx.drawText(textRenderer, Text.translatable(gene.langKey()), sx + 15, sy + 2, !found ? 0xFF5C665F : gene.harmful ? 0xFFFF6B5E : 0xFF7FE07A, false);
		}

		ctx.drawText(textRenderer, Text.translatable("screen.cheloniculture.genes"), x + 10, y + VALUES_Y, 0xFFFFFFFF, true);
		int levels = (int) Gene.MAX_LEVEL;
		for (int level = 0; level <= levels; level++) {
			String number = String.valueOf(level);
			ctx.drawText(textRenderer, number, x + LINE_X + level * STEP + (STEP - textRenderer.getWidth(number)) / 2, y + VALUES_Y + 11, 0xFF9AA79F, false);
		}
		for (Gene gene : Gene.values()) {
			int ly = y + VALUES_Y + 22 + gene.ordinal() * LINE_ROW;
			ctx.drawText(textRenderer, Text.translatable(gene.langKey()), x + 10, ly, 0xFFD0D8D2, false);
			for (int level = 0; level <= levels; level++) {
				int lx = x + LINE_X + level * STEP;
				// out of this type's reach: a thin line, nothing to fill in
				if (!Catalog.possible(type, gene, level)) ctx.fill(lx, ly + 3, lx + STEP, ly + 4, 0xFF37413B);
				else ctx.fill(lx, ly, lx + STEP - 1, ly + 8, catalog.found(type, gene, level) ? 0xFFFFD83C : 0xFF59635C);
			}
		}
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button != 0 || !onBack(mouseX / fit(), mouseY / fit())) return super.mouseClicked(mouseX, mouseY, button);
		go(menu);
		return true;
	}
}
