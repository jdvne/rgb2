package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import org.devines.cheloniculture.automation.MachineScreenHandler;
import org.devines.cheloniculture.automation.StoredTurtle;
import org.devines.cheloniculture.automation.TideGateBlockEntity;

import java.util.List;

/** The tide gate, laid out like a furnace: turtles in on the left, release progress, Pearls and XP out on the right. */
public class TideGateScreen extends MachineScreen {
	private ButtonWidget collect;

	public TideGateScreen(MachineScreenHandler handler, PlayerInventory inventory, Text title) { super(handler, inventory, title); }

	@Override
	protected void init() {
		super.init();
		collect = addDrawableChild(ButtonWidget.builder(Text.translatable("gui.cheloniculture.gate.collect"),
				b -> client.interactionManager.clickButton(handler.syncId, MachineScreenHandler.BUTTON_XP))
			.dimensions(x + 112, y + 94, 70, 18).build());
	}

	@Override
	void drawMachine(DrawContext ctx, int mouseX, int mouseY) {
		if (!(client.world.getBlockEntity(handler.pos) instanceof TideGateBlockEntity gate)) return;
		List<StoredTurtle> queue = gate.queue();
		int left = x + (backgroundWidth - TideGateBlockEntity.QUEUE * 22) / 2;
		for (int i = 0; i < TideGateBlockEntity.QUEUE; i++) card(ctx, left + i * 22, y + 24, 21, 21, i < queue.size() ? queue.get(i) : null, mouseX, mouseY);

		boolean wet = handler.data.get(1) == 1;
		bar(ctx, x + 48, y + 68, 80, 12, handler.data.get(0), 0xFF4FA8F0);
		box(ctx, x + 128, y + 71, 3, 6, BRASS);
		centered(ctx, Text.translatable(!wet ? "gui.cheloniculture.gate.dry" : queue.isEmpty() ? "gui.cheloniculture.gate.idle" : "gui.cheloniculture.gate.releasing"),
			x + 88, y + 55, !wet ? WARN : queue.isEmpty() ? MUTED : GOOD, 88);
		centered(ctx, Text.translatable("gui.cheloniculture.gate.carrier"), x + 30, y + 55, MUTED, 40);
		centered(ctx, Text.translatable("item.cheloniculture.pearl"), x + 146, y + 55, MUTED, 40);
		silhouette(ctx, TideGateBlockEntity.SLOT_INPUT, "carrier");
		silhouette(ctx, TideGateBlockEntity.SLOT_PEARLS, "pearl");
		centered(ctx, Text.translatable("gui.cheloniculture.gate.xp", handler.data.get(2)), x + 78, y + 100, 0xFFB6F25A, 60);
		collect.active = handler.data.get(2) > 0;
	}
}
