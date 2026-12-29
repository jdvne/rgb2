package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.screen.BarrelScreenHandler;
import org.devines.packcore.PackCore;

/** One slot and a count, put together from pieces of the vanilla chest screen. */
public class BarrelScreen extends HandledScreen<BarrelScreenHandler> {
	private static final Identifier TEXTURE = Identifier.ofVanilla("textures/gui/container/generic_54.png");
	/** Where the player's half of the vanilla texture goes; its slots start 15 further down. */
	private static final int LOWER = BarrelScreenHandler.PLAYER_Y - 15;

	public BarrelScreen(BarrelScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		backgroundHeight = LOWER + 97;
		playerInventoryTitleY = backgroundHeight - 94;
		PackCore.signal("cheloniculture:barrel_opened");
	}

	@Override
	protected void drawForeground(DrawContext ctx, int mouseX, int mouseY) {
		super.drawForeground(ctx, mouseX, mouseY);
		Text count = handler.count() == 0 ? Text.translatable("gui.cheloniculture.barrel.empty")
			: Text.translatable("gui.cheloniculture.barrel.count", String.format("%,d", handler.count()), String.format("%,d", handler.capacity()));
		ctx.drawText(textRenderer, count, (backgroundWidth - textRenderer.getWidth(count)) / 2, BarrelScreenHandler.SLOT_Y + 21, 0x404040, false);
	}

	@Override
	protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
		piece(ctx, 0, 0, 0, backgroundWidth, 17);
		for (int down = 17; down < LOWER; down += 12) piece(ctx, 0, down, 5, backgroundWidth, Math.min(12, LOWER - down)); // blank panel
		piece(ctx, 0, LOWER, 126, backgroundWidth, 96);
		ctx.drawTexture(RenderLayer::getGuiTextured, TEXTURE, x + BarrelScreenHandler.SLOT_X - 1, y + BarrelScreenHandler.SLOT_Y - 1, 7f, 17f, 18, 18, 256, 256);
	}

	private void piece(DrawContext ctx, int left, int down, int v, int width, int height) {
		ctx.drawTexture(RenderLayer::getGuiTextured, TEXTURE, x + left, y + down, 0f, v, width, height, 256, 256);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		drawMouseoverTooltip(ctx, mouseX, mouseY);
	}
}
