package org.devines.cheloniculture.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.devines.cheloniculture.ModPotions;
import org.devines.cheloniculture.block.IncubatorBlockEntity;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.cheloniculture.screen.IncubatorScreenHandler;

import java.util.List;
import java.util.Optional;

/**
 * The incubator GUI. Top: the three clutch cells (egg count, parent types, hatch progress bar and time left).
 * Middle: the three machine slots with ghost icons showing what belongs where, a fuel gauge, and plain-language status lines.
 * Everything is drawn from the synced data, so it updates live.
 */
public class IncubatorScreen extends HandledScreen<IncubatorScreenHandler> {
	private static final int W = 176, H = 238;
	// brass-and-clay palette matching the block
	private static final int EDGE = 0xFF0B0704, BRASS = 0xFFB9692F, PANEL = 0xFF2E1F15, CELL = 0xFF1A110B, SLOT_IN = 0xFF4A3322;
	private static final int[] SLOT_ICON_TAGS = {0};
	private static final ItemStack GHOST_TAG = new ItemStack(Items.NAME_TAG), GHOST_FUEL = new ItemStack(Items.COAL), EGG = new ItemStack(Items.TURTLE_EGG);
	private static final ItemStack GHOST_MOD = ModPotions.stack(ModPotions.MUTATION_CATALYST);

	public IncubatorScreen(IncubatorScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		this.backgroundWidth = W;
		this.backgroundHeight = H;
	}

	@Override
	protected void init() {
		super.init();
		this.playerInventoryTitleY = 10000; // we draw our own labels
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		drawMouseoverTooltip(ctx, mouseX, mouseY);
	}

	@Override
	protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
		int x = this.x, y = this.y;
		ctx.fill(x - 1, y - 1, x + W + 1, y + H + 1, EDGE);
		ctx.fill(x, y, x + W, y + H, BRASS);
		ctx.fill(x + 2, y + 2, x + W - 2, y + H - 2, PANEL);

		for (Slot s : handler.slots) {                                           // frames for every slot (machine + player inventory)
			ctx.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, EDGE);
			ctx.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, SLOT_IN);
		}
		ghost(ctx, 0, GHOST_TAG); ghost(ctx, 1, GHOST_MOD); ghost(ctx, 2, GHOST_FUEL);

		boolean heated = handler.data.get(0) > 0;
		int nClutches = 0;
		for (int i = 0; i < IncubatorBlockEntity.MAX_CLUTCHES; i++) if (handler.data.get(2 + i * 4) > 0) nClutches++;
		ctx.drawText(textRenderer, Text.translatable("gui.cheloniculture.incubator.title"), x + 8, y + 7, 0xFFFFFFFF, true);
		String eggsNote = Text.translatable("gui.cheloniculture.incubator.range", IncubatorBlockEntity.ABSORB_RADIUS).getString();
		ctx.drawText(textRenderer, eggsNote, x + W - 8 - textRenderer.getWidth(eggsNote), y + 7, 0xFF9A8672, false);
		ctx.drawText(textRenderer, Text.translatable("gui.cheloniculture.incubator.clutches", nClutches, IncubatorBlockEntity.MAX_CLUTCHES), x + 8, y + 18, 0xFFE0C9A8, false);

		for (int i = 0; i < IncubatorBlockEntity.MAX_CLUTCHES; i++) drawClutch(ctx, x + 8, y + 28 + i * 21, i, heated);

		// fuel gauge above the fuel slot
		int burn = handler.data.get(0), total = Math.max(1, handler.data.get(1));
		int gx = x + IncubatorScreenHandler.SLOT_X[2] - 1, gy = y + IncubatorScreenHandler.SLOT_Y - 8;
		ctx.fill(gx, gy, gx + 18, gy + 4, EDGE);
		if (burn > 0) ctx.fill(gx + 1, gy + 1, gx + 1 + Math.max(1, 16 * burn / total), gy + 3, 0xFFFFA64A);

		String[] labels = {"gui.cheloniculture.incubator.slot_tags", "gui.cheloniculture.incubator.slot_modifier", "gui.cheloniculture.incubator.slot_fuel"};
		for (int i = 0; i < 3; i++) {
			Text t = Text.translatable(labels[i]);
			ctx.drawText(textRenderer, t, x + IncubatorScreenHandler.SLOT_X[i] + 8 - textRenderer.getWidth(t) / 2, y + IncubatorScreenHandler.SLOT_Y + 19, 0xFFE0C9A8, false);
		}

		// plain-language status
		int ly = y + 126;
		line(ctx, x, ly, heated ? Text.translatable("gui.cheloniculture.incubator.heated", burn / 20) : Text.translatable("gui.cheloniculture.incubator.cold"), heated ? 0xFFFFA64A : 0xFF9A8672);
		ItemStack mod = handler.inventory.getStack(IncubatorBlockEntity.SLOT_MODIFIER);
		Text modText; int modColor;
		if (ModPotions.is(mod, ModPotions.MUTATION_CATALYST)) { modText = Text.translatable("gui.cheloniculture.incubator.catalyst"); modColor = 0xFFFFA64A; }
		else if (ModPotions.is(mod, ModPotions.GENETIC_STABILIZER)) { modText = Text.translatable("gui.cheloniculture.incubator.stabilizer"); modColor = 0xFF7FB0FF; }
		else { modText = Text.translatable("gui.cheloniculture.incubator.no_modifier"); modColor = 0xFF9A8672; }
		line(ctx, x, ly + 10, modText, modColor);
		int tags = handler.inventory.getStack(IncubatorBlockEntity.SLOT_TAGS).getCount();
		line(ctx, x, ly + 20, tags > 0 ? Text.translatable("gui.cheloniculture.incubator.tagging", tags) : Text.translatable("gui.cheloniculture.incubator.no_tags"), tags > 0 ? 0xFF7FE07A : 0xFF9A8672);
	}

	private void ghost(DrawContext ctx, int machineSlot, ItemStack icon) {
		Slot s = handler.slots.get(machineSlot);
		if (s.hasStack()) return;
		ctx.drawItem(icon, x + s.x, y + s.y);
		ctx.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xB04A3322); // dim it so it reads as a hint, not an item
	}

	private void line(DrawContext ctx, int x, int y, Text text, int color) { ctx.drawText(textRenderer, text, x + 8, y, color, false); }

	private void drawClutch(DrawContext ctx, int cx, int cy, int i, boolean heated) {
		int eggs = handler.data.get(2 + i * 4), progress = handler.data.get(3 + i * 4);
		ctx.fill(cx, cy, cx + 160, cy + 19, EDGE);
		ctx.fill(cx + 1, cy + 1, cx + 159, cy + 18, CELL);
		if (eggs <= 0) {
			Text t = Text.translatable("gui.cheloniculture.incubator.empty");
			ctx.drawText(textRenderer, t, cx + 80 - textRenderer.getWidth(t) / 2, cy + 6, 0xFF6B5A4A, false);
			return;
		}
		ctx.drawItem(EGG, cx + 1, cy + 1);
		ctx.drawText(textRenderer, "x" + eggs, cx + 18, cy + 6, 0xFFFFFFFF, true);

		int px = cx + 34;
		px = parent(ctx, px, cy + 2, handler.data.get(4 + i * 4));
		ctx.drawText(textRenderer, "×", px + 2, cy + 2, 0xFF9A8672, false);
		parent(ctx, px + 10, cy + 2, handler.data.get(5 + i * 4));

		int base = IncubatorBlockEntity.BASE_HATCH_TICKS;
		int bx = cx + 34, bw = 92, by = cy + 12;
		ctx.fill(bx, by, bx + bw, by + 5, EDGE);
		ctx.fill(bx + 1, by + 1, bx + 1 + Math.max(0, Math.min(bw - 2, (bw - 2) * progress / base)), by + 4, heated ? 0xFFFFA64A : 0xFF7FD66B);
		int left = (base - progress) / (heated ? 2 : 1);
		String time = String.format("%d:%02d", left / 1200, (left / 20) % 60);
		ctx.drawText(textRenderer, time, cx + 156 - textRenderer.getWidth(time), cy + 6, 0xFFE0C9A8, false);
	}

	/** A parent type: colour swatch + name. Returns the x after it. */
	private int parent(DrawContext ctx, int px, int py, int typeIndex) {
		List<TurtleType> all = TurtleTypes.all();
		if (typeIndex < 0 || typeIndex >= all.size()) return px;
		TurtleType t = all.get(typeIndex);
		ctx.fill(px, py + 1, px + 5, py + 6, 0xFF000000 | t.tint());
		Text name = Text.translatable(t.langKey());
		String shortName = name.getString().replace(" Turtle", "");
		ctx.drawText(textRenderer, shortName, px + 7, py, 0xFFEADBC6, false);
		return px + 7 + textRenderer.getWidth(shortName);
	}

	@Override
	protected void drawForeground(DrawContext ctx, int mouseX, int mouseY) {} // title/labels are drawn in drawBackground

	@Override
	protected void drawMouseoverTooltip(DrawContext ctx, int mouseX, int mouseY) {
		int idx = focusedSlot == null ? -1 : handler.slots.indexOf(focusedSlot);
		if (idx >= 0 && idx < IncubatorBlockEntity.SIZE && !focusedSlot.hasStack() && handler.getCursorStack().isEmpty()) {
			String[] keys = {"tags", "modifier", "fuel"};
			ctx.drawTooltip(textRenderer, List.of(Text.translatable("gui.cheloniculture.incubator.tip_" + keys[idx] + ".1"), Text.translatable("gui.cheloniculture.incubator.tip_" + keys[idx] + ".2")), Optional.empty(), mouseX, mouseY);
			return;
		}
		super.drawMouseoverTooltip(ctx, mouseX, mouseY);
	}
}
