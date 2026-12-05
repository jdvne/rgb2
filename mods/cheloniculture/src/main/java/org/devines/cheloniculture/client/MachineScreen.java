package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.Cheloniculture;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.devines.cheloniculture.automation.MachineScreenHandler;
import org.devines.cheloniculture.automation.StoredTurtle;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Shared look of the machine GUIs: a deep-sea panel with brass trim, turtle cards and progress bars. */
abstract class MachineScreen extends HandledScreen<MachineScreenHandler> {
	static final int EDGE = 0xFF041014, BRASS = 0xFFC48A45, PANEL = 0xFF0F2E36, HEADER = 0xFF16424C, CELL = 0xFF081C22;
	static final int TEXT = 0xFFE8F6F4, MUTED = 0xFF7FA9AB, GOOD = 0xFF7FE0A0, WARN = 0xFFFFC266;

	/** Lines for whatever the mouse is over this frame. */
	List<Text> hover;

	MachineScreen(MachineScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		backgroundWidth = handler.layout.width();
		backgroundHeight = handler.layout.height();
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		hover = null;
		super.render(ctx, mouseX, mouseY, delta);
		if (hover != null && handler.getCursorStack().isEmpty()) ctx.drawTooltip(textRenderer, hover, mouseX, mouseY);
		else drawMouseoverTooltip(ctx, mouseX, mouseY);
	}

	@Override
	protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
		int w = backgroundWidth, h = backgroundHeight;
		box(ctx, x - 3, y - 3, w + 6, h + 6, EDGE);
		box(ctx, x - 2, y - 2, w + 4, h + 4, BRASS);
		box(ctx, x, y, w, h, PANEL);
		box(ctx, x, y, w, 18, HEADER);
		box(ctx, x, y + 18, w, 1, BRASS);
		for (int[] rivet : new int[][] {{1, 1}, {w - 4, 1}, {1, h - 4}, {w - 4, h - 4}}) box(ctx, x + rivet[0], y + rivet[1], 3, 3, BRASS);
		for (Slot s : handler.slots) {
			box(ctx, x + s.x - 1, y + s.y - 1, 18, 18, BRASS);
			box(ctx, x + s.x, y + s.y, 16, 16, CELL);
		}
		ctx.drawText(textRenderer, title, x + 8, y + 5, TEXT, true);
		drawMachine(ctx, mouseX, mouseY);
	}

	/** An empty slot shows a dark outline of what belongs in it. */
	void silhouette(DrawContext ctx, int slot, String name) {
		Slot s = handler.slots.get(slot);
		if (s.hasStack()) return;
		Identifier texture = Identifier.of(Cheloniculture.MOD_ID, "textures/gui/slot_" + name + ".png");
		ctx.drawTexture(RenderLayer::getGuiTextured, texture, x + s.x, y + s.y, 0f, 0f, 16, 16, 16, 16);
	}

	abstract void drawMachine(DrawContext ctx, int mouseX, int mouseY);

	@Override protected void drawForeground(DrawContext ctx, int mouseX, int mouseY) {}

	static void box(DrawContext ctx, int x, int y, int w, int h, int color) { ctx.fill(x, y, x + w, y + h, color); }

	void bar(DrawContext ctx, int bx, int by, int w, int h, int permille, int color) {
		box(ctx, bx, by, w, h, BRASS);
		box(ctx, bx + 1, by + 1, w - 2, h - 2, CELL);
		box(ctx, bx + 1, by + 1, (w - 2) * Math.max(0, Math.min(1000, permille)) / 1000, h - 2, color);
	}

	/** Text shrunk to fit {@code maxW}, centered on {@code cx}. */
	void centered(DrawContext ctx, Text text, int cx, int ty, int color, int maxW) {
		int w = textRenderer.getWidth(text);
		float scale = w > maxW ? (float) maxW / w : 1f;
		ctx.getMatrices().push();
		ctx.getMatrices().translate(cx - w * scale / 2, ty, 0);
		ctx.getMatrices().scale(scale, scale, 1f);
		ctx.drawText(textRenderer, text, 0, 0, color, false);
		ctx.getMatrices().pop();
	}

	/** A framed turtle slot; a null turtle is an empty place. Hovering shows the turtle's stats. */
	void card(DrawContext ctx, int cx, int cy, int w, int h, StoredTurtle turtle, int mouseX, int mouseY) {
		boolean over = mouseX >= cx && mouseX < cx + w && mouseY >= cy && mouseY < cy + h;
		box(ctx, cx, cy, w, h, over && turtle != null ? BRASS : HEADER);
		box(ctx, cx + 1, cy + 1, w - 2, h - 2, CELL);
		if (turtle == null || client == null || client.world == null) return;
		box(ctx, cx + 2, cy + 2, 3, 3, 0xFF000000 | turtle.genome().turtleType().tint());
		TurtleEntity dummy = TurtleDummies.get(turtle, client.world);
		if (dummy != null) {
			ctx.enableScissor(cx + 1, cy + 1, cx + w - 1, cy + h - 1);
			InventoryScreen.drawEntity(ctx, cx + w / 2f, cy + h * 0.65f, turtle.baby() ? w * 0.75f : w * 0.5f, new Vector3f(),
				new Quaternionf().rotateZ((float) Math.PI).rotateX(-0.45f).rotateY(0.8f), null, dummy);
			ctx.disableScissor();
		}
		if (over) {
			List<Text> lines = new ArrayList<>();
			turtle.describe(lines);
			hover = lines;
		}
	}

	/**
	 * The dimension a nursery or tank recreates, as an icon and name on the title line right after the title, with a tooltip.
	 * {@code right} is where the next thing on that line starts: if the name would run into it, only the icon is drawn.
	 */
	void drawRealm(DrawContext ctx, org.devines.cheloniculture.automation.NurseryRealm realm, int mouseX, int mouseY, String nameKey, String tipKey, int right) {
		int rx = x + 8 + textRenderer.getWidth(title) + 6;
		ctx.getMatrices().push();
		ctx.getMatrices().translate(rx, y + 5, 0);
		ctx.getMatrices().scale(0.5f, 0.5f, 1f);
		ctx.drawItem(new net.minecraft.item.ItemStack(realm.icon), 0, 0);
		ctx.getMatrices().pop();
		Text realmName = Text.translatable(realm.langKey());
		boolean named = rx + 10 + textRenderer.getWidth(realmName) + 6 <= right;
		if (named) ctx.drawText(textRenderer, realmName, rx + 10, y + 5, MUTED, false);
		if (mouseX >= rx - 2 && mouseX < rx + (named ? 12 + textRenderer.getWidth(realmName) : 10) && mouseY >= y + 3 && mouseY < y + 14)
			hover = new java.util.ArrayList<>(List.of(Text.translatable(nameKey, realmName), Text.translatable(tipKey).formatted(net.minecraft.util.Formatting.GRAY)));
	}
}
