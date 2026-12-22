package org.devines.cheloniculture.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.text.Text;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.Trait;
import org.devines.cheloniculture.item.GeneEdit;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The Gene Editor: the genome sheet, but click (or drag) a gene bar to set its value, click a filled slot to clear it, and
 * click a gene in the palette on the right to add or remove it. Every change goes to the server at once.
 */
public class GeneEditorScreen extends GenomeScreen {
	private static final int ICON = 14;
	private Genome draft;
	private int dragging = -1;
	/** The palette gene under the mouse this frame. */
	private Trait hovered;

	public GeneEditorScreen(TurtleEntity turtle) {
		super(turtle, Text.translatable("screen.cheloniculture.gene_editor"));
		org.devines.packcore.PackCore.signal("cheloniculture:gene_editor_opened");
	}

	@Override
	protected Genome genome() {
		if (draft == null) draft = super.genome();
		return draft;
	}

	/** A handheld device: brushed-steel casing with screws, a label plate and a status light, the sheet as its screen. */
	@Override
	protected void drawPanel(DrawContext ctx, int x, int y) {
		int x0 = x - 12, x1 = paletteX() + 2 * ICON + 10, y0 = y - 28, y1 = y + H + 12;
		ctx.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF15181C);           // outline
		ctx.fill(x0, y0, x1, y1, 0xFF6E7884);                          // casing
		ctx.fill(x0, y0, x1, y0 + 2, 0xFFA4AEBA);                      // top bevel
		ctx.fill(x0, y0, x0 + 2, y1, 0xFF95A0AC);                      // left bevel
		ctx.fill(x0, y1 - 2, x1, y1, 0xFF434A54);                      // bottom shade
		ctx.fill(x1 - 2, y0, x1, y1, 0xFF4C545E);                      // right shade
		for (int[] s : new int[][] {{x0 + 4, y0 + 4}, {x1 - 8, y0 + 4}, {x0 + 4, y1 - 8}, {x1 - 8, y1 - 8}}) { // screws
			ctx.fill(s[0], s[1], s[0] + 4, s[1] + 4, 0xFF3A4048);
			ctx.fill(s[0] + 1, s[1] + 1, s[0] + 3, s[1] + 3, 0xFFC4CCD4);
			ctx.fill(s[0] + 1, s[1] + 2, s[0] + 3, s[1] + 3, 0xFF3A4048); // slot
		}
		// label plate with the name and a status light
		int px0 = x + 2, px1 = x + W - 2, py0 = y0 + 6, py1 = y - 6;
		ctx.fill(px0, py0, px1, py1, 0xFF2A2F36);
		ctx.fill(px0 + 1, py0 + 1, px1 - 1, py1 - 1, 0xFF3C434C);
		ctx.drawText(textRenderer, Text.translatable("screen.cheloniculture.gene_editor").getString().toUpperCase(java.util.Locale.ROOT), px0 + 6, py0 + 4, 0xFFE8D27A, true);
		boolean live = (turtle.age / 10) % 2 == 0 || dragging >= 0;
		ctx.fill(px1 - 12, py0 + 4, px1 - 5, py0 + 11, 0xFF1A1E22);
		ctx.fill(px1 - 11, py0 + 5, px1 - 6, py0 + 10, live ? 0xFF6CFF6A : 0xFF2C6A2C);
		// the screen, sunk into the casing
		ctx.fill(x - 4, y - 4, x + W + 4, y + H + 4, 0xFF2A2F36);
		ctx.fill(x - 3, y - 3, x + W + 3, y + H + 3, 0xFF0A0E0C);
		ctx.fill(x, y, x + W, y + H, 0xFF16241C);
	}

	/** The casing with the gene palette, and the hint under it. */
	@Override protected int marginX() { return 6 + 2 * ICON + 12; }

	@Override protected int marginTop() { return 30; }

	@Override protected int marginBottom() { return 18 + 10 * hint().size(); }

	private List<net.minecraft.text.OrderedText> hint() { return textRenderer.wrapLines(Text.translatable("screen.cheloniculture.gene_editor.hint"), W + 60); }

	private int paletteX() { return left() + W + 6; }

	private int paletteY(int i) { return top() + 4 + (i / 2) * ICON; }

	private int paletteCol(int i) { return paletteX() + (i % 2) * ICON; }

	private void send(Genome g) {
		draft = g;
		ClientPlayNetworking.send(new GeneEdit.Payload(turtle.getId(), g));
	}

	private boolean setFromMouse(int gene, double mx) {
		Genome g = genome();
		float v = Math.round((float) (mx - left() - BAR_X) / BAR_W * Gene.MAX_LEVEL * 2) / 2f;
		v = Genome.clamp(v, 0, Gene.MAX_LEVEL);
		Gene which = Gene.values()[gene];
		if (v == g.base(which)) return true;
		Map<Gene, Float> values = new EnumMap<>(g.baseValues());
		values.put(which, v);
		Map<String, Float> ids = new java.util.LinkedHashMap<>();
		values.forEach((k, val) -> ids.put(k.id(), val));
		send(new Genome(g.type(), g.traits(), Map.copyOf(ids), g.bred()));
		return true;
	}

	private void toggle(Trait t) {
		Genome g = genome();
		List<Trait> slots = new ArrayList<>(g.traitList());
		if (!slots.remove(t)) {
			if (slots.size() >= Trait.MAX_SLOTS) return;
			slots.add(t);
		}
		send(g.withTraits(slots));
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		Genome g = genome();
		if (g == null || button != 0) return super.mouseClicked(mouseX, mouseY, button);
		double mx = mouseX / fit(), my = mouseY / fit();
		int x = left(), y = top();
		for (int i = 0; i < Gene.values().length; i++) {
			int ry = y + GENES_Y + i * ROW;
			if (mx >= x + BAR_X - 3 && mx <= x + BAR_X + BAR_W + 3 && my >= ry && my < ry + 9) {
				dragging = i;
				return setFromMouse(i, mx);
			}
		}
		List<Trait> traits = g.traitList();
		for (int i = 0; i < traits.size(); i++) {
			int sy = slotsY() + i * SLOT_ROW;
			if (mx >= x + 10 && mx <= x + W - 10 && my >= sy && my < sy + 12) { toggle(traits.get(i)); return true; }
		}
		Trait[] all = Trait.values();
		for (int i = 0; i < all.length; i++) {
			if (mx >= paletteCol(i) && mx < paletteCol(i) + ICON - 1 && my >= paletteY(i) && my < paletteY(i) + ICON - 1) { toggle(all[i]); return true; }
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (dragging >= 0 && genome() != null) return setFromMouse(dragging, mx / fit());
		return super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		dragging = -1;
		return super.mouseReleased(mx, my, button);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		hovered = null;
		super.render(ctx, mouseX, mouseY, delta);
		// at full size whatever the sheet's: a tooltip keeps itself inside the window
		if (hovered != null) {
			ctx.drawTooltip(textRenderer, List.of(Text.translatable(hovered.langKey()), Text.translatable(hovered.descKey()).formatted(net.minecraft.util.Formatting.GRAY)), mouseX, mouseY);
		}
	}

	@Override
	protected void drawSheet(DrawContext ctx, int mouseX, int mouseY) {
		super.drawSheet(ctx, mouseX, mouseY);
		Genome g = genome();
		if (g == null || !turtle.isAlive()) return;
		// slider handles: a grip on each bar at its stored value, lit while hovered or dragged
		int x = left(), y = top();
		for (int i = 0; i < Gene.values().length; i++) {
			Gene gene = Gene.values()[i];
			int ry = y + GENES_Y + i * ROW, hx = x + BAR_X + Math.round(BAR_W * g.base(gene) / Gene.MAX_LEVEL);
			hx = Math.max(x + BAR_X + 2, Math.min(x + BAR_X + BAR_W - 2, hx));
			boolean hot = dragging == i || (mouseX >= x + BAR_X - 3 && mouseX <= x + BAR_X + BAR_W + 3 && mouseY >= ry && mouseY < ry + 9);
			ctx.fill(hx - 3, ry - 2, hx + 3, ry + 11, 0xFF15181C);
			ctx.fill(hx - 2, ry - 1, hx + 2, ry + 10, hot ? 0xFFFFF0A0 : 0xFFC4CCD4);
			ctx.fill(hx - 2, ry - 1, hx + 2, ry, hot ? 0xFFFFFFFF : 0xFFE8EEF4);
			for (int k = 2; k <= 6; k += 2) ctx.fill(hx - 1, ry + k, hx + 1, ry + k + 1, 0xFF5A626C); // grip lines
		}
		int hintY = y + H + 18;
		for (net.minecraft.text.OrderedText line : hint()) {
			ctx.drawCenteredTextWithShadow(textRenderer, line, viewWidth() / 2, hintY, 0xFFE0E4E8);
			hintY += 10;
		}
		Trait[] all = Trait.values();
		int px = paletteX(), py = top();
		ctx.fill(px - 2, py, px + 2 * ICON + 1, py + 4 + (all.length + 1) / 2 * ICON + 2, 0xFF000000);
		boolean full = g.traits().size() >= Trait.MAX_SLOTS;
		for (int i = 0; i < all.length; i++) {
			Trait t = all[i];
			int ix = paletteCol(i), iy = paletteY(i);
			boolean has = g.has(t);
			ctx.fill(ix, iy, ix + ICON - 1, iy + ICON - 1, has ? (t.harmful ? 0xFF8A3028 : 0xFF2F7A2C) : full ? 0xFF1A1A1A : 0xFF2C3830);
			ctx.drawText(textRenderer, t.symbol(), ix + 3, iy + 3, 0xFFFFFFFF, false);
			if (mouseX >= ix && mouseX < ix + ICON - 1 && mouseY >= iy && mouseY < iy + ICON - 1) hovered = t;
		}
	}
}
