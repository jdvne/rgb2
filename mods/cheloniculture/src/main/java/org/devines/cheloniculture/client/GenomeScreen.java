package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.Trait;
import org.devines.cheloniculture.genetics.TurtleType;

import java.util.List;

/** Read-only genetics sheet for one turtle, driven live by the synced genome attachment. {@link GeneEditorScreen} edits it. */
public class GenomeScreen extends Screen {
	/** Panel size, and where the gene bars sit inside it (the editor clicks on them). */
	protected static final int W = 230, H = 252, BAR_X = 72, BAR_W = 110, GENES_Y = 54, ROW = 11, SLOT_ROW = 13;
	protected final TurtleEntity turtle;

	public GenomeScreen(TurtleEntity turtle) {
		this(turtle, Text.translatable("screen.cheloniculture.genome"));
		org.devines.packcore.PackCore.signal("cheloniculture:scanner_opened");
	}

	protected GenomeScreen(TurtleEntity turtle, Text title) {
		super(title);
		this.turtle = turtle;
	}

	/** The sheet's background; the editor wraps it in a device casing. */
	protected void drawPanel(DrawContext ctx, int x, int y) {
		ctx.fill(x - 2, y - 2, x + W + 2, y + H + 2, 0xFF000000);
		ctx.fill(x, y, x + W, y + H, 0xFF1E2A22);
	}

	/** The genome on show. */
	protected Genome genome() { return TurtleHooks.genomeOf(turtle); }

	protected int left() { return (width - W) / 2; }

	protected int top() { return (height - H) / 2; }

	/** Top of the first gene slot row. */
	protected int slotsY() { return top() + GENES_Y + Gene.values().length * ROW + 6 + 14; }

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
		if (!turtle.isAlive()) { close(); return; }
		super.render(ctx, mouseX, mouseY, delta);
		int x = left(), y = top();
		drawPanel(ctx, x, y);

		Genome g = genome();
		if (g == null) { ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("screen.cheloniculture.scanning"), width / 2, y + H / 2, 0xFFAAAAAA); return; }
		TurtleType type = g.turtleType();

		int cx = x + 10;
		ctx.drawText(textRenderer, Text.translatable(type.langKey()), cx, y + 8, 0xFF000000 | type.tint(), true);
		String badge = (type.harmful() ? "☠ " : "") + (type.productive() ? "⚒ " : "");
		if (!badge.isEmpty()) ctx.drawText(textRenderer, badge.trim(), x + W - 10 - textRenderer.getWidth(badge.trim()), y + 8, type.harmful() ? 0xFFFF5555 : 0xFFFFD75E, true);

		Text status = Text.translatable(g.bred() ? "screen.cheloniculture.bred" : "screen.cheloniculture.wild")
			.append(" · ").append(Text.translatable(TurtleHooks.isTagged(turtle) ? "screen.cheloniculture.tagged" : "screen.cheloniculture.untagged"))
			.append(" · ").append(Text.translatable(turtle.isBaby() ? "screen.cheloniculture.baby" : "screen.cheloniculture.adult"));
		ctx.drawText(textRenderer, status, cx, y + 21, 0xFF9AA79F, false);

		int ry = y + GENES_Y - 14;
		ctx.drawText(textRenderer, Text.translatable("screen.cheloniculture.genes"), cx, ry, 0xFFFFFFFF, true);
		ry += 14;
		int barX = x + BAR_X, barW = BAR_W;
		for (Gene gene : Gene.values()) {
			float level = g.level(gene), cap = type.cap(gene);
			ctx.drawText(textRenderer, Text.translatable(gene.langKey()), cx, ry, 0xFFD0D8D2, false);
			ctx.fill(barX, ry, barX + barW, ry + 9, 0xFF0C120E);
			int fill = Math.round(barW * level / Gene.MAX_LEVEL);
			ctx.fill(barX, ry, barX + fill, ry + 9, level < gene.wildLevel - 1 ? 0xFFC9573F : level > 6.5f ? 0xFF6FD66B : 0xFF9CB85A);
			if (cap < Gene.MAX_LEVEL) ctx.fill(barX + Math.round(barW * cap / Gene.MAX_LEVEL), ry - 1, barX + Math.round(barW * cap / Gene.MAX_LEVEL) + 1, ry + 10, 0xFFFFFFFF);
			float floor = type.floor(gene);
			if (floor > 0) ctx.fill(barX + Math.round(barW * floor / Gene.MAX_LEVEL), ry - 1, barX + Math.round(barW * floor / Gene.MAX_LEVEL) + 1, ry + 10, 0xFFFFD75E);
			ctx.drawText(textRenderer, String.format("%.1f", level), barX + barW + 6, ry + 1, 0xFFFFFFFF, false);
			ry += ROW;
		}

		ry += 6;
		ctx.drawText(textRenderer, Text.translatable("screen.cheloniculture.slots"), cx, ry, 0xFFFFFFFF, true);
		ry += 14;
		List<Trait> traits = g.traitList();
		for (int i = 0; i < Trait.MAX_SLOTS; i++) {
			ctx.fill(cx, ry, x + W - 10, ry + 12, 0xFF0C120E);
			if (i < traits.size()) {
				Trait t = traits.get(i);
				int color = t.harmful ? 0xFFFF6B5E : 0xFF7FE07A;
				ctx.drawText(textRenderer, t.symbol(), cx + 3, ry + 2, 0xFFFFFFFF, false);
				ctx.drawText(textRenderer, Text.translatable(t.langKey()), cx + 15, ry + 2, color, false);
				String eff = Text.translatable(t.descKey()).getString();
				int room = W - 43 - textRenderer.getWidth(Text.translatable(t.langKey()));
				eff = textRenderer.trimToWidth(eff, room);
				ctx.drawText(textRenderer, eff, x + W - 14 - textRenderer.getWidth(eff), ry + 2, color, false);
			} else {
				ctx.drawText(textRenderer, "—", cx + 4, ry + 2, 0xFF55605A, false);
			}
			ry += SLOT_ROW;
		}

		ry += 4;
		ctx.drawText(textRenderer, Text.translatable("screen.cheloniculture.produces"), cx, ry, 0xFFFFFFFF, true);
		ry += 13;
		ItemStack scute = new ItemStack(Items.TURTLE_SCUTE, 1);
		Item dropItem = TurtleHooks.dropItem(type);
		if (g.dropMultiplier() == 0) {
			ctx.drawText(textRenderer, Text.translatable("screen.cheloniculture.nothing"), cx, ry + 5, 0xFF8A948E, false);
			return;
		}
		scute.setCount(g.dropMultiplier());
		drawProduct(ctx, scute, cx, ry);
		if (dropItem != null) {
			if (type.drops().size() > 1) ctx.drawText(textRenderer, Text.translatable(type.id().equals("wool") || type.id().equals("terracotta") ? "screen.cheloniculture.random_color" : "screen.cheloniculture.random_dye").append(" x" + TurtleHooks.dropCount(g)), cx + 112, ry + 5, 0xFFD0D8D2, false);
			else drawProduct(ctx, new ItemStack(dropItem, TurtleHooks.dropCount(g)), cx + 112, ry);
		}
		else ctx.drawText(textRenderer, Text.translatable("screen.cheloniculture.no_extra"), cx + 112, ry + 5, 0xFF8A948E, false);
	}

	/** An item icon with its count and name, for the "Produces" row. */
	private void drawProduct(DrawContext ctx, ItemStack stack, int px, int py) {
		ctx.drawItem(stack, px, py);
		ctx.drawStackOverlay(textRenderer, stack, px, py);
		ctx.drawText(textRenderer, textRenderer.trimToWidth(stack.getName().getString(), 88), px + 20, py + 5, 0xFFD0D8D2, false);
	}
}
