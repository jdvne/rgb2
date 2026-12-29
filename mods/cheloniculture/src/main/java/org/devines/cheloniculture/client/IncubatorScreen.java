package org.devines.cheloniculture.client;

import org.devines.cheloniculture.automation.NurseryRealm;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.DyeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.block.IncubatorBlockEntity;
import org.devines.cheloniculture.climate.Climate;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.cheloniculture.screen.IncubatorScreenHandler;

import java.util.List;
import java.util.Optional;

/**
 * The incubator GUI. Top: a header, then three clutch cells (egg count, parent types, hatch progress, time left).
 * Middle: the machine slots with ghost icons showing what belongs where, a fuel gauge, and short status lines.
 * Every piece of text is drawn through {@link #text}, which shrinks or trims it to its box, so nothing can overrun.
 */
public class IncubatorScreen extends HandledScreen<IncubatorScreenHandler> {
	private static final int W = 176, H = 232, PAD = 8, CONTENT = W - 2 * PAD; // 160px of usable width
	private static final int EDGE = 0xFF0B0704, BRASS = 0xFFB9692F, PANEL = 0xFF2E1F15, CELL = 0xFF1A110B, SLOT_IN = 0xFF4A3322;
	private static final int CLUTCH_TOP = 20, CLUTCH_STEP = 21, CLUTCH_H = 19, STATUS_TOP = 122;
	private static final ItemStack EGG = new ItemStack(Items.TURTLE_EGG);
	/** Flat silhouettes shown in empty machine slots (tools/gen_slot_icons.py): by inventory slot: tags, (unused), fuel, biome sample, dye. */
	private static final Identifier[] SILHOUETTES = {
		Identifier.of(Cheloniculture.MOD_ID, "textures/gui/slot_name_tag.png"),
		null,
		Identifier.of(Cheloniculture.MOD_ID, "textures/gui/slot_fuel.png"),
		Identifier.of(Cheloniculture.MOD_ID, "textures/gui/slot_biome.png"),
		Identifier.of(Cheloniculture.MOD_ID, "textures/gui/slot_dye.png")};

	private enum Align { LEFT, CENTER, RIGHT }

	public IncubatorScreen(IncubatorScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		this.backgroundWidth = W;
		this.backgroundHeight = H + (handler.climate ? IncubatorScreenHandler.CLIMATE_EXTRA : 0);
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

	/** Draw text inside [x, x+maxW]: shrink up to 40% if too wide, then trim. Returns the width actually used. */
	private int text(DrawContext ctx, String s, int x, int y, int color, int maxW, Align align, boolean shadow) {
		int w = textRenderer.getWidth(s);
		float scale = w > maxW ? Math.max(0.6f, (float) maxW / w) : 1f;
		if (w * scale > maxW) { s = textRenderer.trimToWidth(s, (int) (maxW / scale)); w = textRenderer.getWidth(s); }
		int drawW = Math.round(w * scale);
		int dx = align == Align.LEFT ? x : align == Align.CENTER ? x + (maxW - drawW) / 2 : x + maxW - drawW;
		ctx.getMatrices().push();
		ctx.getMatrices().translate(dx, y + (8 - 8 * scale) / 2f, 0);
		ctx.getMatrices().scale(scale, scale, 1f);
		ctx.drawText(textRenderer, s, 0, 0, color, shadow);
		ctx.getMatrices().pop();
		return drawW;
	}

	@Override
	protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
		int x = this.x, y = this.y, H = backgroundHeight;
		ctx.fill(x - 1, y - 1, x + W + 1, y + H + 1, EDGE);
		ctx.fill(x, y, x + W, y + H, BRASS);
		ctx.fill(x + 2, y + 2, x + W - 2, y + H - 2, PANEL);

		for (Slot s : handler.slots) {                                           // frames for every slot (machine + player inventory)
			ctx.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, EDGE);
			ctx.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, SLOT_IN);
		}
		for (int i = 0; i < handler.machineSlots(); i++) silhouette(ctx, i);
		if (handler.climate) drawClimate(ctx);

		boolean heated = handler.data.get(0) > 0;
		int nClutches = 0;
		for (int i = 0; i < IncubatorBlockEntity.MAX_CLUTCHES; i++) if (handler.data.get(2 + i * 4) > 0) nClutches++;

		// header: title on the left, clutch count on the right (one line, no collisions)
		text(ctx, Text.translatable(handler.climate ? "block.cheloniculture.climate_incubator" : "gui.cheloniculture.incubator.title").getString(), x + PAD, y + 7, 0xFFFFFFFF, 80, Align.LEFT, true);
		text(ctx, Text.translatable("gui.cheloniculture.incubator.clutches", nClutches, IncubatorBlockEntity.MAX_CLUTCHES).getString(),
			x + PAD + 84, y + 7, 0xFFE0C9A8, CONTENT - 84, Align.RIGHT, false);

		here = ClimateBadge.machine(null, handler.inventory.getStack(IncubatorBlockEntity.SLOT_BIOME), handler.climate);
		badgeTip = null;
		for (int i = 0; i < IncubatorBlockEntity.MAX_CLUTCHES; i++) drawClutch(ctx, x + PAD, y + CLUTCH_TOP + i * CLUTCH_STEP, i, heated, mouseX, mouseY);

		// fuel gauge: a framed bar just above the fuel slot (clear of the clutch cells)
		int burn = handler.data.get(0), total = Math.max(1, handler.data.get(1));
		int gx = x + IncubatorScreenHandler.SLOT_X[1] - 1, gy = y + IncubatorScreenHandler.SLOT_Y - 7;
		ctx.fill(gx, gy, gx + 18, gy + 4, EDGE);
		ctx.fill(gx + 1, gy + 1, gx + 17, gy + 3, SLOT_IN);
		if (burn > 0) ctx.fill(gx + 1, gy + 1, gx + 1 + Math.max(1, 16 * burn / total), gy + 3, 0xFFFFA64A);

		String[] labels = {"gui.cheloniculture.incubator.slot_tags", "gui.cheloniculture.incubator.slot_fuel"};
		for (int i = 0; i < labels.length; i++) {
			int cx = x + IncubatorScreenHandler.SLOT_X[i] + 8;
			text(ctx, Text.translatable(labels[i]).getString(), cx - 27, y + IncubatorScreenHandler.SLOT_Y + 19, 0xFFE0C9A8, 54, Align.CENTER, false);
		}

		// plain-language status, each line fitted to the panel
		int ly = y + STATUS_TOP;
		statusLine(ctx, x, ly, heated ? Text.translatable("gui.cheloniculture.incubator.heated", burn / 20) : Text.translatable("gui.cheloniculture.incubator.cold"), heated ? 0xFFFFA64A : 0xFF9A8672);
		int tags = handler.inventory.getStack(IncubatorBlockEntity.SLOT_TAGS).getCount();
		statusLine(ctx, x, ly + 10, tags > 0 ? Text.translatable("gui.cheloniculture.incubator.tagging", tags) : Text.translatable("gui.cheloniculture.incubator.no_tags"), tags > 0 ? 0xFF7FE07A : 0xFF9A8672);
	}

	private void statusLine(DrawContext ctx, int x, int y, Text t, int color) { text(ctx, t.getString(), x + PAD, y, color, CONTENT, Align.LEFT, false); }

	/** An empty machine slot shows a flat silhouette of what belongs there (not a real item texture). */
	private void silhouette(DrawContext ctx, int machineSlot) {
		Slot s = handler.slots.get(machineSlot);
		if (s.hasStack()) return;
		ctx.drawTexture(RenderLayer::getGuiTextured, SILHOUETTES[s.getIndex()], x + s.x, y + s.y, 0f, 0f, 16, 16, 16, 16);
	}

	/** The climate row: what is in the sample slot and the lamp slot. */
	private void drawClimate(DrawContext ctx) {
		int ty = y + IncubatorScreenHandler.CLIMATE_Y + 4;
		Identifier biome = Climate.biomeOf(handler.inventory.getStack(IncubatorBlockEntity.SLOT_BIOME));
		Text biomeText = biome != null ? Climate.biomeName(biome) : Text.translatable("gui.cheloniculture.climate.no_sample");
		text(ctx, biomeText.getString(), x + IncubatorScreenHandler.CLIMATE_X[0] + 20, ty, biome != null ? 0xFF7FD6D0 : 0xFF9A8672, 62, Align.LEFT, false);
		ItemStack dye = handler.inventory.getStack(IncubatorBlockEntity.SLOT_LAMP);
		int color = 0xFF000000 | Climate.color(Climate.lightOf(dye));
		Text lamp = dye.getItem() instanceof DyeItem d ? Text.translatable("color.minecraft." + d.getColor().getName()) : Text.translatable("gui.cheloniculture.climate.warm_white");
		text(ctx, lamp.getString(), x + IncubatorScreenHandler.CLIMATE_X[1] + 20, ty, color, 62, Align.LEFT, false);
	}

	private org.devines.cheloniculture.climate.Conditions here;
	private List<Text> badgeTip;

	private void drawClutch(DrawContext ctx, int cx, int cy, int i, boolean heated, int mouseX, int mouseY) {
		int eggs = handler.data.get(2 + i * 4), progress = handler.data.get(3 + i * 4);
		ctx.fill(cx, cy, cx + CONTENT, cy + CLUTCH_H, EDGE);
		ctx.fill(cx + 1, cy + 1, cx + CONTENT - 1, cy + CLUTCH_H - 1, CELL);
		if (eggs <= 0) {
			text(ctx, Text.translatable("gui.cheloniculture.incubator.empty", IncubatorBlockEntity.ABSORB_RADIUS).getString(), cx + 4, cy + 6, 0xFF7A6753, CONTENT - 8, Align.CENTER, false);
			return;
		}
		ctx.drawItem(EGG, cx + 1, cy + 1);
		// eggs bred with a tank potion: the count takes its color, and hovering the eggs says what it does
		Genetics.Inheritance bred = Genetics.Inheritance.values()[Math.floorMod(handler.data.get(IncubatorBlockEntity.DATA_INHERITANCE + i), Genetics.Inheritance.values().length)];
		text(ctx, "x" + eggs, cx + 18, cy + 6, modifierColor(bred, 0xFFFFFFFF), 14, Align.LEFT, true);
		if (bred != Genetics.Inheritance.NORMAL && mouseX >= cx && mouseX < cx + 33 && mouseY >= cy && mouseY < cy + CLUTCH_H)
			badgeTip = List.of(Text.translatable("gui.cheloniculture.incubator.bred_with"), Text.translatable(bred.langKey()).withColor(modifierColor(bred, 0xFFFFFFFF)));

		// parents: [swatch] Name x [swatch] Name, kept inside x+34 .. x+120 (the time sits to the right)
		int left = cx + 34, right = cx + 122;
		int px = parent(ctx, left, cy + 2, handler.data.get(4 + i * 4), (right - left) / 2 - 5, mouseX, mouseY);
		text(ctx, "×", px + 2, cy + 2, 0xFF9A8672, 8, Align.LEFT, false);
		parent(ctx, px + 12, cy + 2, handler.data.get(5 + i * 4), right - (px + 12), mouseX, mouseY);
		double factor = clutchFactor(i);

		int base = Math.max(1, handler.data.get(IncubatorBlockEntity.DATA_HATCH_TICKS + i));
		int bx = cx + 34, bw = 88, by = cy + 12;
		ctx.fill(bx, by, bx + bw, by + 5, EDGE);
		ctx.fill(bx + 1, by + 1, bx + 1 + Math.max(0, Math.min(bw - 2, (bw - 2) * progress / base)), by + 4, heated ? 0xFFFFA64A : 0xFF7FD66B);
		NurseryRealm home = clutchHome(i), realm = NurseryRealm.of(here.family());
		double away = home == null ? 1 : realm.growth(home);
		int tx = cx + 124, tw = CONTENT - 128;
		if (away <= 0) text(ctx, "✕", tx, cy + 6, ClimateBadge.FROZEN, tw, Align.RIGHT, true);
		else {
			int leftTicks = (int) ((base - progress) / ((heated ? 2 : 1) * factor));
			text(ctx, String.format("%d:%02d", leftTicks / 1200, (leftTicks / 20) % 60), tx, cy + 6, away < 1 ? ClimateBadge.DISLIKED : 0xFFE0C9A8, tw, Align.RIGHT, false);
		}
		if (away < 1 && mouseX >= tx && mouseX < tx + tw && mouseY >= cy + 4 && mouseY < cy + 16)
			badgeTip = List.of(Text.translatable(away <= 0 ? "gui.cheloniculture.incubator.realm.frozen" : "gui.cheloniculture.incubator.realm.stunted",
				Text.translatable(home.langKey()), Text.translatable(realm.langKey())));
	}

	/** Orange for the Gene Catalyst, blue for the Genetic Stabilizer, like the potions. */
	static int modifierColor(Genetics.Inheritance i, int normal) {
		return switch (i) { case CATALYZED -> 0xFFFFA64A; case STABILIZED -> 0xFF7FB0FF; case NORMAL -> normal; };
	}

	/** The dimension the clutch's eggs come from (the stranger parent's), or null if unknown (nest eggs). */
	private NurseryRealm clutchHome(int i) {
		List<TurtleType> all = TurtleTypes.all();
		int a = handler.data.get(4 + i * 4), b = handler.data.get(5 + i * 4);
		if (a < 0 || a >= all.size() || b < 0 || b >= all.size()) return null;
		return NurseryRealm.home(all.get(a), all.get(b));
	}

	/** The clutch's hatch speed here: both parents' climate factors averaged (as the incubator does). */
	private double clutchFactor(int i) {
		List<TurtleType> all = TurtleTypes.all();
		int a = handler.data.get(4 + i * 4), b = handler.data.get(5 + i * 4);
		if (a < 0 || a >= all.size() || b < 0 || b >= all.size()) return 1;
		return (here.factor(all.get(a)) + here.factor(all.get(b))) / 2 * NurseryRealm.of(here.family()).growth(NurseryRealm.home(all.get(a), all.get(b)));
	}

	/** A parent type: its climate mark, color swatch + short name, fitted to maxW. Returns the x after it. */
	private int parent(DrawContext ctx, int px, int py, int typeIndex, int maxW, int mouseX, int mouseY) {
		List<TurtleType> all = TurtleTypes.all();
		if (typeIndex == IncubatorBlockEntity.MYSTERY) { // nest / ruin eggs: nobody knows who laid them
			ctx.fill(px, py + 1, px + 5, py + 6, 0xFF6E6258);
			return px + 7 + text(ctx, "???", px + 7, py, 0xFFE8C46A, Math.max(8, maxW - 7), Align.LEFT, false);
		}
		if (typeIndex < 0 || typeIndex >= all.size()) return px;
		TurtleType t = all.get(typeIndex);
		if (ClimateBadge.draw(ctx, textRenderer, here.factor(t), px, py, mouseX, mouseY)) badgeTip = ClimateBadge.tooltip(t, here);
		px += 8;
		maxW -= 8;
		ctx.fill(px, py + 1, px + 5, py + 6, 0xFF000000 | t.tint());
		String name = Text.translatable(t.langKey()).getString().replace(" Turtle", "");
		int used = text(ctx, name, px + 7, py, 0xFFEADBC6, Math.max(8, maxW - 7), Align.LEFT, false);
		return px + 7 + used;
	}

	@Override
	protected void drawForeground(DrawContext ctx, int mouseX, int mouseY) {} // title/labels are drawn in drawBackground

	@Override
	protected void drawMouseoverTooltip(DrawContext ctx, int mouseX, int mouseY) {
		if (badgeTip != null) { ctx.drawTooltip(textRenderer, badgeTip, Optional.empty(), mouseX, mouseY); return; }
		int idx = focusedSlot == null ? -1 : handler.slots.indexOf(focusedSlot);
		if (idx >= 0 && idx < handler.machineSlots() && !focusedSlot.hasStack() && handler.getCursorStack().isEmpty()) {
			String[] keys = {"tags", "", "fuel", "biome", "lamp"}; // by inventory slot
			String key = "gui.cheloniculture.incubator.tip_" + keys[focusedSlot.getIndex()];
			ctx.drawTooltip(textRenderer, List.of(Text.translatable(key + ".1"), Text.translatable(key + ".2")), Optional.empty(), mouseX, mouseY);
			return;
		}
		super.drawMouseoverTooltip(ctx, mouseX, mouseY);
	}
}
