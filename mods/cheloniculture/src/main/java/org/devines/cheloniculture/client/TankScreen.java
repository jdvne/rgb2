package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.devines.cheloniculture.ModPotions;
import org.devines.cheloniculture.automation.MachineScreenHandler;
import org.devines.cheloniculture.automation.StoredTurtle;
import org.devines.cheloniculture.automation.TankBlockEntity;
import org.devines.cheloniculture.automation.TankPair;

import java.util.List;

/** The tank: every turtle slot (scroll for big tanks), click two turtles to match them, each pair with its own bar. */
public class TankScreen extends MachineScreen {
	private static final int COLS = 8, ROWS = 3, CW = 27, CH = 27;
	/** Pair colors, so partners can be told apart. */
	private static final int[] COLORS = {0xFF7FE0A0, 0xFFFFC266, 0xFFFF8FB0, 0xFF8FB8FF, 0xFFD59CFF, 0xFFFFF07A, 0xFF7FE8E8, 0xFFFF9A6A};
	private int scroll;
	/** The turtle waiting for a partner, or -1. */
	private int selected = -1;

	public TankScreen(MachineScreenHandler handler, PlayerInventory inventory, Text title) { super(handler, inventory, title); }

	private int maxScroll() { return Math.max(0, (handler.data.get(2) + COLS - 1) / COLS - ROWS); }

	private int gridLeft() { return x + (backgroundWidth - COLS * CW) / 2; }

	private TankBlockEntity tank() { return client.world.getBlockEntity(handler.pos) instanceof TankBlockEntity t ? t : null; }

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(vertical)));
		return true;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		TankBlockEntity tank = tank();
		int col = (int) Math.floor((mouseX - gridLeft()) / CW), row = (int) Math.floor((mouseY - (y + 26)) / CH);
		if (tank == null || button != 0 || col < 0 || col >= COLS || row < 0 || row >= ROWS) return super.mouseClicked(mouseX, mouseY, button);
		int turtle = (scroll + row) * COLS + col;
		if (turtle >= tank.turtles().size()) { selected = -1; return true; }
		if (tank.pairOf(turtle) != null) { send(turtle, turtle); selected = -1; }
		else if (selected < 0) selected = turtle;
		else { if (selected != turtle) send(selected, turtle); selected = -1; }
		return true;
	}

	private void send(int a, int b) { client.interactionManager.clickButton(handler.syncId, MachineScreenHandler.pairButton(a, b)); }

	@Override
	void drawMachine(DrawContext ctx, int mouseX, int mouseY) {
		TankBlockEntity tank = tank();
		if (tank == null) return;
		List<StoredTurtle> turtles = tank.turtles();
		int capacity = handler.data.get(2), left = gridLeft(), state = handler.data.get(0);
		scroll = Math.min(scroll, maxScroll());
		Text count = Text.translatable("gui.cheloniculture.tank.count", turtles.size(), capacity);
		ctx.drawText(textRenderer, count, x + backgroundWidth - 8 - textRenderer.getWidth(count), y + 5, MUTED, false);

		var realm = tank.shape() != null ? tank.shape().realm() : org.devines.cheloniculture.automation.NurseryRealm.OVERWORLD;
		drawRealm(ctx, realm, mouseX, mouseY, "gui.cheloniculture.tank.realm", "gui.cheloniculture.tank.realm.tip", x + backgroundWidth - 8 - textRenderer.getWidth(count));
		// the water (lava, end stone) behind the turtle slots
		box(ctx, left - 3, y + 23, COLS * CW + 6, ROWS * CH + 6, switch (realm) { case OVERWORLD -> 0xFF0B4A63; case NETHER -> 0xFF5A2410; case END -> 0xFF3A3450; });
		for (int i = 0; i < ROWS * COLS; i++) {
			int slot = scroll * COLS + i, cx = left + (i % COLS) * CW, cy = y + 26 + (i / COLS) * CH;
			if (slot >= Math.max(capacity, turtles.size())) continue;
			if (slot == selected) box(ctx, cx - 1, cy - 1, CW + 1, CH + 1, TEXT);
			boolean over = mouseX >= cx && mouseX < cx + CW - 1 && mouseY >= cy && mouseY < cy + CH - 1;
			card(ctx, cx, cy, CW - 1, CH - 1, slot < turtles.size() ? turtles.get(slot) : null, mouseX, mouseY);
			if (slot >= turtles.size()) continue;
			TankPair pair = tank.pairOf(slot);
			if (pair != null) {
				int n = tank.pairs().indexOf(pair), color = COLORS[n % COLORS.length];
				ctx.getMatrices().push();
				ctx.getMatrices().translate(0, 0, 200); // above the turtle model
				String label = Integer.toString(n + 1);
				ctx.drawText(textRenderer, label, cx + CW - 3 - textRenderer.getWidth(label), cy + 2, color, true);
				bar(ctx, cx + 1, cy + CH - 6, CW - 3, 5, Math.min(1000, pair.progress() * 1000 / tank.breedTicks(pair)), color);
				ctx.getMatrices().pop();
			}
			if (over && hover != null) {
				if (pair == null) hover.add(Text.translatable("gui.cheloniculture.tank.pair_click").formatted(Formatting.YELLOW));
				else {
					int seconds = Math.max(0, tank.breedTicks(pair) - pair.progress()) / 20;
					hover.add(Text.translatable("gui.cheloniculture.tank.pair_info", tank.pairs().indexOf(pair) + 1,
						String.format("%d:%02d", seconds / 60, seconds % 60)).formatted(Formatting.GREEN));
					hover.add(Text.translatable("gui.cheloniculture.tank.unpair_click").formatted(Formatting.YELLOW));
				}
			}
		}
		if (maxScroll() > 0) {
			int track = ROWS * CH, knob = Math.max(8, track * ROWS / (maxScroll() + ROWS));
			box(ctx, left + COLS * CW + 4, y + 26 + (track - knob) * scroll / maxScroll(), 3, knob, BRASS);
		}

		Text status = Text.translatable(selected >= 0 ? "gui.cheloniculture.tank.pick_partner" : "gui.cheloniculture.tank.state_" + state);
		centered(ctx, status, x + backgroundWidth / 2, y + 113, selected < 0 && state == 0 ? GOOD : WARN, backgroundWidth - 16);
		silhouette(ctx, TankBlockEntity.SLOT_FOOD, "seagrass");
		silhouette(ctx, TankBlockEntity.SLOT_MODIFIER, "potion");
		// right of the two slots (x 14..50): food and waiting clutches on one line, what the potion does on the next
		centered(ctx, Text.translatable("gui.cheloniculture.tank.food", TankBlockEntity.FOOD_PER_BREED), x + 107, y + 126, MUTED, 100);
		centered(ctx, Text.translatable("gui.cheloniculture.tank.clutches", handler.data.get(1), TankBlockEntity.MAX_PENDING), x + 195, y + 126, TEXT, 66);
		Slot potion = handler.slots.get(TankBlockEntity.SLOT_MODIFIER);
		var modifier = ModPotions.inheritance(potion.getStack());
		centered(ctx, Text.translatable(modifier.langKey()), x + 142, y + 137, IncubatorScreen.modifierColor(modifier, MUTED), 172);
		if (!potion.hasStack() && isPointWithinBounds(potion.x, potion.y, 16, 16, mouseX, mouseY))
			hover = List.of(Text.translatable("gui.cheloniculture.tank.tip_modifier.1"), Text.translatable("gui.cheloniculture.tank.tip_modifier.2").formatted(Formatting.GRAY));
	}
}
