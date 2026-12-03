package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.behavior.Miner;
import org.devines.cheloniculture.screen.MinerScreenHandler;
import org.devines.packcore.PackCore;

public class MinerScreen extends HandledScreen<MinerScreenHandler> {
	private static final Identifier SLOT = Identifier.ofVanilla("container/slot");
	private static final String[] SIZES = {"width", "length", "depth"};
	private ButtonWidget quarry;

	public MinerScreen(MinerScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		backgroundHeight = MinerScreenHandler.PLAYER_Y + 82;
		playerInventoryTitleY = MinerScreenHandler.PLAYER_Y - 11;
		PackCore.signal("cheloniculture:miner_screen");
	}

	@Override
	protected void init() {
		super.init();
		button("turn_left", Miner.LEFT, 8, 18, 24);
		button("forward", Miner.FORWARD, 34, 18, 24);
		button("turn_right", Miner.RIGHT, 60, 18, 24);
		button("back", Miner.BACK, 34, 38, 24);
		button("up", Miner.UP, 8, 38, 24);
		button("down", Miner.DOWN, 60, 38, 24);
		for (int i = 0; i < 3; i++) {
			button("less", Miner.WIDTH_DOWN + i * 2, 92, 16 + i * 17, 15);
			button("more", Miner.WIDTH_DOWN + i * 2 + 1, 153, 16 + i * 17, 15);
		}
		quarry = button("start", Miner.QUARRY, 8, 62, 76);
	}

	private ButtonWidget button(String label, int id, int dx, int dy, int w) {
		return addDrawableChild(ButtonWidget.builder(Text.translatable("miner.cheloniculture." + label), b -> client.interactionManager.clickButton(handler.syncId, id))
			.dimensions(x + dx, y + dy, w, w < 20 ? 15 : 18).build());
	}

	@Override
	protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
		ctx.fill(x, y, x + backgroundWidth, y + backgroundHeight, 0xFF000000);
		ctx.fill(x + 1, y + 1, x + backgroundWidth - 1, y + backgroundHeight - 1, 0xFFC6C6C6);
		for (Slot s : handler.slots) if (s.isEnabled()) ctx.drawGuiTexture(RenderLayer::getGuiTextured, SLOT, x + s.x - 1, y + s.y - 1, 18, 18);
	}

	@Override
	protected void drawForeground(DrawContext ctx, int mouseX, int mouseY) {
		super.drawForeground(ctx, mouseX, mouseY);
		ctx.drawText(textRenderer, Text.translatable("miner.cheloniculture.slots"), 52, MinerScreenHandler.TOOL_Y + 5, 0x606060, false);
		for (int i = 0; i < 3; i++) {
			Text size = i == 2 && handler.number(i) == 0 ? Text.translatable("miner.cheloniculture.depth", "~")
				: Text.translatable("miner.cheloniculture." + SIZES[i], handler.number(i));
			ctx.drawText(textRenderer, size, 130 - textRenderer.getWidth(size) / 2, 20 + i * 17, 0x404040, false);
		}
		Text facing = Text.translatable("miner.cheloniculture.facing." + Math.floorMod(handler.number(5), 4));
		ctx.drawText(textRenderer, facing, backgroundWidth - 8 - textRenderer.getWidth(facing), titleY, 0x1C4C9C, false);
		ctx.drawText(textRenderer, Text.translatable("miner.cheloniculture.status." + handler.number(4)), 92, 68, 0x404040, false);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		quarry.setMessage(Text.translatable("miner.cheloniculture." + (handler.number(3) == 1 ? "stop" : "start")));
		super.render(ctx, mouseX, mouseY, delta);
		drawMouseoverTooltip(ctx, mouseX, mouseY);
	}
}
