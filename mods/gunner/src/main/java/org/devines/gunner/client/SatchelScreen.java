package org.devines.gunner.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.devines.gunner.screen.SatchelScreenHandler;

/** Two rows of six over the inventory, in vanilla's colors. */
final class SatchelScreen extends HandledScreen<SatchelScreenHandler> {
	SatchelScreen(SatchelScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		backgroundWidth = SatchelScreenHandler.WIDTH;
		backgroundHeight = SatchelScreenHandler.HEIGHT;
		playerInventoryTitleY = backgroundHeight - 94;
	}

	@Override
	protected void drawBackground(DrawContext draw, float delta, int mouseX, int mouseY) {
		int right = x + backgroundWidth, bottom = y + backgroundHeight;
		draw.fill(x + 1, y, right - 1, bottom, 0xFF000000);
		draw.fill(x, y + 1, right, bottom - 1, 0xFF000000);
		draw.fill(x + 1, y + 1, right - 1, bottom - 1, 0xFFFFFFFF);
		draw.fill(x + 3, y + 3, right - 1, bottom - 1, 0xFF555555);
		draw.fill(x + 3, y + 3, right - 3, bottom - 3, 0xFFC6C6C6);
		for (Slot s : handler.slots) {
			int a = x + s.x - 1, b = y + s.y - 1;
			draw.fill(a, b, a + 18, b + 18, 0xFF373737);
			draw.fill(a + 1, b + 1, a + 18, b + 18, 0xFFFFFFFF);
			draw.fill(a + 1, b + 1, a + 17, b + 17, 0xFF8B8B8B);
		}
	}

	@Override
	public void render(DrawContext draw, int mouseX, int mouseY, float delta) {
		super.render(draw, mouseX, mouseY, delta);
		drawMouseoverTooltip(draw, mouseX, mouseY);
	}
}
