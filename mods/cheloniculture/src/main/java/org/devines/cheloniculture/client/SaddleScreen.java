package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.screen.SaddleScreenHandler;
import org.devines.packcore.PackCore;

/** Drawn with the vanilla horse screen's textures, so it looks like any other rideable animal's. */
public class SaddleScreen extends HandledScreen<SaddleScreenHandler> {
	private static final Identifier TEXTURE = Identifier.ofVanilla("textures/gui/container/horse.png");
	private static final Identifier SLOT = Identifier.ofVanilla("container/slot");

	public SaddleScreen(SaddleScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		PackCore.signal("cheloniculture:saddle_screen");
	}

	@Override
	protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
		int left = (width - backgroundWidth) / 2, top = (height - backgroundHeight) / 2;
		ctx.drawTexture(RenderLayer::getGuiTextured, TEXTURE, left, top, 0f, 0f, backgroundWidth, backgroundHeight, 256, 256);
		ctx.drawGuiTexture(RenderLayer::getGuiTextured, SLOT, left + 7, top + 17, 18, 18);
		if (handler.turtle != null) {
			InventoryScreen.drawEntity(ctx, left + 26, top + 18, left + 78, top + 70, 24, 0.1f, mouseX, mouseY, handler.turtle);
		}
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		drawMouseoverTooltip(ctx, mouseX, mouseY);
	}
}
