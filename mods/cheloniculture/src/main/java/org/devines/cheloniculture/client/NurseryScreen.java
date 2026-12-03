package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import org.devines.cheloniculture.automation.MachineScreenHandler;
import org.devines.cheloniculture.automation.NurseryBlockEntity;
import org.devines.cheloniculture.automation.StoredTurtle;

import java.util.List;

/** The nursery: eight places with each hatchling's growth, and what they dropped while growing up. */
public class NurseryScreen extends MachineScreen {
	private static final int CW = 52, CH = 40;

	public NurseryScreen(MachineScreenHandler handler, PlayerInventory inventory, Text title) { super(handler, inventory, title); }

	@Override
	void drawMachine(DrawContext ctx, int mouseX, int mouseY) {
		if (!(client.world.getBlockEntity(handler.pos) instanceof NurseryBlockEntity nursery)) return;
		List<StoredTurtle> turtles = nursery.occupants();
		Text count = Text.translatable("gui.cheloniculture.tank.count", turtles.size(), NurseryBlockEntity.CAPACITY);
		ctx.drawText(textRenderer, count, x + backgroundWidth - 8 - textRenderer.getWidth(count), y + 5, MUTED, false);

		int left = x + (backgroundWidth - 4 * CW) / 2;
		for (int i = 0; i < NurseryBlockEntity.CAPACITY; i++) {
			int cx = left + (i % 4) * CW, cy = y + 23 + (i / 4) * (CH + 6);
			StoredTurtle t = i < turtles.size() ? turtles.get(i) : null;
			card(ctx, cx + 1, cy, CW - 2, CH - 7, t, mouseX, mouseY);
			int grown = handler.data.get(i);
			bar(ctx, cx + 1, cy + CH - 6, CW - 2, 6, t == null ? 0 : grown, grown >= 1000 ? WARN : GOOD);
			if (t == null) centered(ctx, Text.translatable("gui.cheloniculture.nursery.empty"), cx + CW / 2, cy + 13, MUTED, CW - 8);
			else if (grown >= 1000) centered(ctx, Text.translatable("gui.cheloniculture.nursery.grown"), cx + CW / 2, cy + 23, WARN, CW - 6);
		}
		silhouette(ctx, NurseryBlockEntity.SLOT_FOOD, "seagrass");
		bar(ctx, x + 11, y + 142, 18, 6, handler.data.get(8), GOOD); // drains as the current seagrass is eaten
		centered(ctx, Text.translatable("gui.cheloniculture.nursery.collected"), x + backgroundWidth / 2, y + 112, MUTED, backgroundWidth - 16);
	}
}
