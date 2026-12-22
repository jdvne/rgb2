package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.devines.cheloniculture.climate.ClimateFamily;
import org.devines.cheloniculture.climate.Conditions;
import org.devines.cheloniculture.climate.Habitat;
import org.devines.cheloniculture.climate.Production;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.Trait;
import org.devines.cheloniculture.genetics.TurtleType;

import java.util.List;

/** Read-only genetics sheet for one turtle, driven live by the synced genome attachment. {@link GeneEditorScreen} edits it. */
public class GenomeScreen extends Screen {
	/** Panel size, and where the gene bars sit inside it (the editor clicks on them). */
	protected static final int W = 230, H = 289, BAR_X = 72, BAR_W = 110, GENES_Y = 54, ROW = 11, SLOT_ROW = 13;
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

	/** Room the panel needs around the W x H sheet: each side, above, below. */
	protected int marginX() { return 6; }

	protected int marginTop() { return 4; }

	protected int marginBottom() { return 4; }

	/**
	 * How much the sheet is shrunk to fit the window: 1 when it fits. At large GUI scales the screen is only 240-270 units
	 * tall, less than the sheet. Prefers a whole number of real pixels per unit (a smaller GUI scale), so the text stays crisp.
	 */
	protected final float fit() {
		double fits = Math.min(1, Math.min(width / (double) (W + 2 * marginX()), height / (double) (H + marginTop() + marginBottom())));
		if (fits >= 1 || client == null) return 1;
		double gui = client.getWindow().getScaleFactor(), crisp = Math.floor(gui * fits) / gui;
		return (float) (crisp >= fits * 0.7 ? crisp : fits);
	}

	/** The window's size in the sheet's own (possibly shrunk) units; everything below is laid out in these. */
	protected final int viewWidth() { return (int) (width / fit()); }

	protected final int viewHeight() { return (int) (height / fit()); }

	protected int left() { return (viewWidth() - W) / 2; }

	protected int top() { return (viewHeight() - H - marginTop() - marginBottom()) / 2 + marginTop(); }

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
		float fit = fit();
		ctx.getMatrices().push();
		ctx.getMatrices().scale(fit, fit, 1);
		drawSheet(ctx, (int) (mouseX / fit), (int) (mouseY / fit));
		ctx.getMatrices().pop();
	}

	/** Draws everything, in sheet units (see {@link #fit}); the mouse is in them too. */
	protected void drawSheet(DrawContext ctx, int mouseX, int mouseY) {
		int x = left(), y = top();
		drawPanel(ctx, x, y);

		Genome g = genome();
		if (g == null) { ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("screen.cheloniculture.scanning"), viewWidth() / 2, y + H / 2, 0xFFAAAAAA); return; }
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

		// where it likes to live, and how it fares right here
		ry += 4;
		ctx.drawText(textRenderer, Text.translatable("screen.cheloniculture.habitat"), cx, ry, 0xFFFFFFFF, true);
		ry += 13;
		Habitat.Prefs prefs = Habitat.climate(type);
		Text climates = Text.translatable("screen.cheloniculture.ideal", families(prefs.ideal())).formatted(Formatting.GREEN)
			.append(Text.literal(" · ").formatted(Formatting.GRAY))
			.append(Text.translatable("screen.cheloniculture.disliked", families(prefs.disliked())).formatted(Formatting.RED));
		drawLine(ctx, climates, cx, ry);
		ry += 11;
		Conditions here = Conditions.at(turtle.getWorld(), turtle.getBlockPos());
		double climate = Habitat.climateFactor(type, here.family()), factor = climate;
		Text verdict = Text.translatable(climate > 1 ? "screen.cheloniculture.here_ideal" : climate < 1 ? "screen.cheloniculture.here_disliked" : "screen.cheloniculture.here_neutral",
			Text.translatable(here.family().langKey()), String.format("%.2f", factor).replaceAll("0+$", "").replaceAll("\\.$", ""));
		drawLine(ctx, verdict.copy().formatted(climate > 1 ? Formatting.GREEN : climate < 1 ? Formatting.RED : Formatting.GRAY), cx, ry);
		ry += 13;

		ry += 2;
		ctx.drawText(textRenderer, Text.translatable("screen.cheloniculture.produces"), cx, ry, 0xFFFFFFFF, true);
		ry += 13;
		ItemStack scute = new ItemStack(Items.TURTLE_SCUTE, 1);
		Item dropItem = null;
		Conditions at = Conditions.at(turtle.getWorld(), turtle.getBlockPos());
		// what it would drop right here: the log for this biome, the color of the light overhead
		boolean byColor = Production.multicolor(type) && at.light() == null;
		if (!byColor) {
			// a type that drops one of several things (meat, fur) shows them in turn, a second each
			List<net.minecraft.util.Identifier> options = Production.options(type, at);
			if (!options.isEmpty()) dropItem = net.minecraft.registry.Registries.ITEM.get(options.get((int) (net.minecraft.util.Util.getMeasuringTimeMs() / 1000 % options.size())));
		}
		if (g.dropMultiplier() == 0) {
			ctx.drawText(textRenderer, Text.translatable("screen.cheloniculture.nothing"), cx, ry + 5, 0xFF8A948E, false);
			return;
		}
		scute.setCount(g.dropMultiplier());
		drawProduct(ctx, scute, cx, ry);
		if (byColor || dropItem != null) {
			if (byColor) ctx.drawText(textRenderer, Text.translatable("screen.cheloniculture.random_color").append(" x" + TurtleHooks.dropCount(g)), cx + 112, ry + 5, 0xFFD0D8D2, false);
			else drawProduct(ctx, new ItemStack(dropItem, TurtleHooks.dropCount(g)), cx + 112, ry);
		}
		else ctx.drawText(textRenderer, Text.translatable("screen.cheloniculture.no_extra"), cx + 112, ry + 5, 0xFF8A948E, false);
	}

	private static Text families(java.util.Set<ClimateFamily> set) {
		net.minecraft.text.MutableText out = Text.empty();
		for (ClimateFamily f : ClimateFamily.values()) if (set.contains(f)) {
			if (!out.getSiblings().isEmpty()) out.append(", ");
			out.append(Text.translatable(f.langKey()));
		}
		return out;
	}

	private void drawLine(DrawContext ctx, Text text, int px, int py) {
		drawFitted(ctx, text, px, py, W - 20);
	}

	/** An item icon with its count and name, for the "Produces" row. */
	private void drawProduct(DrawContext ctx, ItemStack stack, int px, int py) {
		ctx.drawItem(stack, px, py);
		ctx.drawStackOverlay(textRenderer, stack, px, py);
		drawFitted(ctx, stack.getName(), px + 20, py + 5, 78);
	}

	/** One line of text, drawn smaller when it is wider than {@code room}. */
	private void drawFitted(DrawContext ctx, Text text, int px, int py, int room) {
		float scale = Math.min(1f, room / (float) textRenderer.getWidth(text));
		ctx.getMatrices().push();
		ctx.getMatrices().translate(px, py + (1 - scale) * 4, 0);
		ctx.getMatrices().scale(scale, scale, 1);
		ctx.drawText(textRenderer, text, 0, 0, 0xFFD0D8D2, false);
		ctx.getMatrices().pop();
	}
}
