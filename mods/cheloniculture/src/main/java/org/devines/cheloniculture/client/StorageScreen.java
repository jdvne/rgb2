package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.screen.StorageScreenHandler;
import org.devines.packcore.PackCore;

/** The vanilla double chest screen with page buttons in the title row. */
public class StorageScreen extends HandledScreen<StorageScreenHandler> {
	private static final Identifier TEXTURE = Identifier.ofVanilla("textures/gui/container/generic_54.png");
	/** The page counter's center, and the buttons either side of it (relative to the window). */
	private static final int COUNTER_X = 145, BUTTON = 12;
	private ButtonWidget previous, next;

	public StorageScreen(StorageScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		backgroundHeight = 222;
		playerInventoryTitleY = backgroundHeight - 94;
		PackCore.signal("cheloniculture:paged_storage_opened");
	}

	@Override
	protected void init() {
		super.init();
		previous = addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> turn(-1)).dimensions(x + COUNTER_X - 24, y + 4, BUTTON, BUTTON)
			.narrationSupplier(text -> Text.translatable("gui.cheloniculture.storage.previous")).build());
		next = addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> turn(1)).dimensions(x + COUNTER_X + 12, y + 4, BUTTON, BUTTON)
			.narrationSupplier(text -> Text.translatable("gui.cheloniculture.storage.next")).build());
		updateButtons();
	}

	private void turn(int by) {
		int page = handler.page() + by;
		if (page >= 0 && page < handler.pages) client.interactionManager.clickButton(handler.syncId, page);
	}

	private void updateButtons() {
		previous.active = handler.page() > 0;
		next.active = handler.page() < handler.pages - 1;
	}

	@Override
	protected void handledScreenTick() {
		super.handledScreenTick();
		updateButtons();
		if (handler.page() > 0) PackCore.signal("cheloniculture:storage_page_turned");
	}

	@Override
	protected void drawForeground(DrawContext ctx, int mouseX, int mouseY) {
		// a long name stops short of the buttons
		ctx.drawText(textRenderer, textRenderer.trimToWidth(title, COUNTER_X - 24 - titleX - 2).getString(), titleX, titleY, 0x404040, false);
		ctx.drawText(textRenderer, playerInventoryTitle, playerInventoryTitleX, playerInventoryTitleY, 0x404040, false);
		String counter = handler.page() + 1 + "/" + handler.pages;
		ctx.drawText(textRenderer, counter, COUNTER_X - textRenderer.getWidth(counter) / 2, titleY, 0x404040, false);
	}

	@Override
	protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
		ctx.drawTexture(RenderLayer::getGuiTextured, TEXTURE, x, y, 0f, 0f, backgroundWidth, 125, 256, 256);
		ctx.drawTexture(RenderLayer::getGuiTextured, TEXTURE, x, y + 125, 0f, 126f, backgroundWidth, 96, 256, 256);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		drawMouseoverTooltip(ctx, mouseX, mouseY);
	}
}
