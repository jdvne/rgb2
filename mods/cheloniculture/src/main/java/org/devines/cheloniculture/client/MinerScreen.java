package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.behavior.Miner;
import org.devines.cheloniculture.behavior.MinerTask;
import org.devines.cheloniculture.screen.MinerScreenHandler;
import org.devines.packcore.PackCore;

import java.util.ArrayList;
import java.util.List;

/**
 * Movement buttons on the left, the chosen task's settings on the right, and one tab per {@link MinerTask} down the
 * left edge of the window (click to switch while it is idle, hover for what the task does).
 */
public class MinerScreen extends HandledScreen<MinerScreenHandler> {
	private static final Identifier SLOT = Identifier.ofVanilla("container/slot");
	private static final String[] SIZES = {"width", "length", "depth"};
	/** Task tabs: TAB_W wide, sticking out TAB_OUT past the left edge, one every TAB_STEP from TAB_Y down. */
	private static final int TAB_W = 28, TAB_OUT = 25, TAB_H = 24, TAB_STEP = 26, TAB_Y = 4;
	private static final int BORDER = 0xFF000000, FACE = 0xFFC6C6C6, DIM = 0xFF9A9A9A;
	private ButtonWidget start;
	private final List<ButtonWidget> sizeButtons = new ArrayList<>();

	public MinerScreen(MinerScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		backgroundHeight = MinerScreenHandler.PLAYER_Y + 82;
		playerInventoryTitleY = MinerScreenHandler.PLAYER_Y - 11;
		PackCore.signal("cheloniculture:miner_screen");
	}

	@Override
	protected void init() {
		super.init();
		sizeButtons.clear();
		button("turn_left", Miner.LEFT, 8, 18, 24);
		button("forward", Miner.FORWARD, 34, 18, 24);
		button("turn_right", Miner.RIGHT, 60, 18, 24);
		button("back", Miner.BACK, 34, 38, 24);
		button("up", Miner.UP, 8, 38, 24);
		button("down", Miner.DOWN, 60, 38, 24);
		for (int i = 0; i < 3; i++) {
			sizeButtons.add(button("less", Miner.WIDTH_DOWN + i * 2, 92, 26 + i * 15, 15));
			sizeButtons.add(button("more", Miner.WIDTH_DOWN + i * 2 + 1, 153, 26 + i * 15, 15));
		}
		start = button("start", Miner.START, 8, 62, 76);
	}

	private ButtonWidget button(String label, int id, int dx, int dy, int w) {
		return addDrawableChild(ButtonWidget.builder(Text.translatable("miner.cheloniculture." + label), b -> client.interactionManager.clickButton(handler.syncId, id))
			.dimensions(x + dx, y + dy, w, w < 20 ? 14 : 18).build());
	}

	private MinerTask task() { return MinerTask.of(handler.number(6)); }

	private boolean running() { return handler.number(3) == 1; }

	private static String key(MinerTask task, String part) { return "miner.cheloniculture.task." + task.key + part; }

	/** The tab under the mouse, or -1. */
	private int tabAt(double mouseX, double mouseY) {
		for (int i = 0; i < MinerTask.values().length; i++) {
			int tx = x - TAB_OUT, ty = y + TAB_Y + i * TAB_STEP;
			if (mouseX >= tx && mouseX < tx + TAB_W - 3 && mouseY >= ty && mouseY < ty + TAB_H) return i;
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		int tab = tabAt(mouseX, mouseY);
		if (tab >= 0 && button == 0) {
			if (tab != task().ordinal() && !running()) {
				client.interactionManager.clickButton(handler.syncId, Miner.TASK + tab);
				client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1f));
			}
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	protected boolean isClickOutsideBounds(double mouseX, double mouseY, int left, int top, int button) {
		return tabAt(mouseX, mouseY) < 0 && super.isClickOutsideBounds(mouseX, mouseY, left, top, button);
	}

	@Override
	protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
		MinerTask chosen = task();
		for (MinerTask task : MinerTask.values()) if (task != chosen) drawTab(ctx, task, false);
		ctx.fill(x, y, x + backgroundWidth, y + backgroundHeight, BORDER);
		ctx.fill(x + 1, y + 1, x + backgroundWidth - 1, y + backgroundHeight - 1, FACE);
		drawTab(ctx, chosen, true); // the chosen tab joins the window
		for (Slot s : handler.slots) if (s.isEnabled()) ctx.drawGuiTexture(RenderLayer::getGuiTextured, SLOT, x + s.x - 1, y + s.y - 1, 18, 18);
	}

	private void drawTab(DrawContext ctx, MinerTask task, boolean chosen) {
		int tx = x - TAB_OUT + (chosen ? 0 : 3), ty = y + TAB_Y + task.ordinal() * TAB_STEP;
		int right = x + (chosen ? 1 : 0);
		ctx.fill(tx, ty, right, ty + TAB_H, BORDER);
		ctx.fill(tx + 1, ty + 1, right, ty + TAB_H - 1, chosen ? FACE : DIM);
		ctx.drawItem(new ItemStack(task.icon), tx + (chosen ? 6 : 4), ty + 4);
	}

	@Override
	protected void drawForeground(DrawContext ctx, int mouseX, int mouseY) {
		super.drawForeground(ctx, mouseX, mouseY);
		MinerTask task = task();
		ctx.drawText(textRenderer, Text.translatable(key(task, "")), 92, 16, 0x1C4C9C, false);
		if (task == MinerTask.QUARRY) {
			for (int i = 0; i < 3; i++) {
				Text size = i == 2 && handler.number(i) == 0 ? Text.translatable("miner.cheloniculture.depth", "~")
					: Text.translatable("miner.cheloniculture." + SIZES[i], handler.number(i));
				ctx.drawText(textRenderer, size, 130 - textRenderer.getWidth(size) / 2, 29 + i * 15, 0x404040, false);
			}
		} else {
			List<OrderedText> lines = textRenderer.wrapLines(Text.translatable(key(task, ".short")), 78);
			for (int i = 0; i < Math.min(4, lines.size()); i++) ctx.drawText(textRenderer, lines.get(i), 92, 27 + i * 9, 0x404040, false);
		}
		ctx.drawText(textRenderer, Text.translatable("miner.cheloniculture.slots"), 52, MinerScreenHandler.TOOL_Y + 5, 0x606060, false);
		Text facing = Text.translatable("miner.cheloniculture.facing." + Math.floorMod(handler.number(5), 4));
		ctx.drawText(textRenderer, facing, backgroundWidth - 8 - textRenderer.getWidth(facing), titleY, 0x1C4C9C, false);
		ctx.drawText(textRenderer, Text.translatable("miner.cheloniculture.status." + handler.number(4)), 92, 72, 0x404040, false);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		MinerTask task = task();
		start.setMessage(running() ? Text.translatable("miner.cheloniculture.stop") : Text.translatable(key(task, ".start")));
		for (ButtonWidget b : sizeButtons) b.visible = task == MinerTask.QUARRY;
		super.render(ctx, mouseX, mouseY, delta);
		int tab = tabAt(mouseX, mouseY);
		if (tab >= 0) {
			MinerTask hovered = MinerTask.values()[tab];
			List<Text> tip = new ArrayList<>(List.of(Text.translatable(key(hovered, "")), Text.translatable(key(hovered, ".info")).formatted(Formatting.GRAY)));
			if (running() && hovered != task) tip.add(Text.translatable("miner.cheloniculture.task.busy").formatted(Formatting.RED));
			ctx.drawOrderedTooltip(textRenderer, tip.stream().flatMap(t -> textRenderer.wrapLines(t, 180).stream()).toList(), mouseX, mouseY);
		} else {
			drawMouseoverTooltip(ctx, mouseX, mouseY);
		}
	}
}
