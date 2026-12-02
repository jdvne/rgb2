package org.devines.playtest;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Pick which checklist is active. */
public class ListScreen extends Screen {
	public ListScreen() { super(Text.literal("Playtest checklists")); }

	@Override
	protected void init() {
		int y = height / 2 - Playtest.LISTS.size() * 12 - 10;
		for (Checklist l : Playtest.LISTS) {
			int done = Playtest.count(l, Results.State.PASS) + Playtest.count(l, Results.State.SKIP), fail = Playtest.count(l, Results.State.FAIL);
			String label = l.title() + "  [" + done + "/" + l.items().size() + (fail > 0 ? ", " + fail + " failed" : "") + "]";
			addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> { Playtest.select(l.id()); close(); }).dimensions(width / 2 - 150, y, 300, 20).build());
			y += 24;
		}
		addDrawableChild(ButtonWidget.builder(Text.literal("Reset ALL results"), b -> { Playtest.RESULTS.clear(); Playtest.advanceToPending(false); close(); }).dimensions(width / 2 - 75, y + 8, 150, 20).build());
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - Playtest.LISTS.size() * 12 - 28, 0xFFFFFFFF);
	}
}
