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

	public GeneEditorScreen(TurtleEntity turtle) {
		super(turtle, Text.translatable("screen.cheloniculture.gene_editor"));
		org.devines.packcore.PackCore.signal("cheloniculture:gene_editor_opened");
	}

	@Override
	protected Genome genome() {
		if (draft == null) draft = super.genome();
		return draft;
	}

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
	public boolean mouseClicked(double mx, double my, int button) {
		Genome g = genome();
		if (g == null || button != 0) return super.mouseClicked(mx, my, button);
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
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (dragging >= 0 && genome() != null) return setFromMouse(dragging, mx);
		return super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		dragging = -1;
		return super.mouseReleased(mx, my, button);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		Genome g = genome();
		if (g == null || !turtle.isAlive()) return;
		ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("screen.cheloniculture.gene_editor.hint"), width / 2, top() - 14, 0xFFE0A0F0);
		Trait[] all = Trait.values();
		int px = paletteX(), py = top();
		ctx.fill(px - 2, py, px + 2 * ICON + 1, py + 4 + (all.length + 1) / 2 * ICON + 2, 0xFF000000);
		Trait hovered = null;
		boolean full = g.traits().size() >= Trait.MAX_SLOTS;
		for (int i = 0; i < all.length; i++) {
			Trait t = all[i];
			int ix = paletteCol(i), iy = paletteY(i);
			boolean has = g.has(t);
			ctx.fill(ix, iy, ix + ICON - 1, iy + ICON - 1, has ? (t.harmful ? 0xFF8A3028 : 0xFF2F7A2C) : full ? 0xFF1A1A1A : 0xFF2C3830);
			ctx.drawText(textRenderer, t.symbol(), ix + 3, iy + 3, 0xFFFFFFFF, false);
			if (mouseX >= ix && mouseX < ix + ICON - 1 && mouseY >= iy && mouseY < iy + ICON - 1) hovered = t;
		}
		if (hovered != null) {
			ctx.drawTooltip(textRenderer, List.of(Text.translatable(hovered.langKey()), Text.translatable(hovered.descKey()).formatted(net.minecraft.util.Formatting.GRAY)), mouseX, mouseY);
		}
	}
}
