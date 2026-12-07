package org.devines.cheloniculture.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.devines.cheloniculture.behavior.Farmer;
import org.devines.cheloniculture.behavior.FarmerTask;
import org.devines.cheloniculture.behavior.Miner;
import org.devines.cheloniculture.behavior.MinerTask;
import org.devines.cheloniculture.screen.MinerScreenHandler;
import org.devines.packcore.PackCore;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Movement buttons, Start and the on/off switch on the left, the chosen task's settings on the right, and one tab per
 * {@link MinerTask} (or {@link FarmerTask}, for a farmer turtle) down the left edge of the window (click to switch while it
 * is idle, hover for what the task does).
 */
public class MinerScreen extends HandledScreen<MinerScreenHandler> {
	private static final Identifier SLOT = Identifier.ofVanilla("container/slot");
	/** Flat kelp outline in the empty fuel slot (from {@code tools/gen_slot_icons.py}). */
	private static final Identifier KELP_SLOT = Identifier.of(org.devines.cheloniculture.Cheloniculture.MOD_ID, "textures/gui/slot_kelp.png");
	private static final String[] SIZES = {"width", "length", "depth"}, TUNNEL_SIZES = {"width", "height", "length"};
	/** Task tabs: TAB_W wide, sticking out TAB_OUT past the left edge, one every TAB_STEP from TAB_Y down. */
	private static final int TAB_W = 28, TAB_OUT = 25, TAB_H = 24, TAB_STEP = 26, TAB_Y = 4;
	private static final int BORDER = 0xFF000000, FACE = 0xFFC6C6C6, DIM = 0xFF9A9A9A;
	/** A farmer's field settings: width, length, height and the wait between passes, in tighter rows than the miner's three. */
	private static final String[] FIELD_SIZES = {"width", "length", "height"};
	private static final int FIELD_Y = 25, FIELD_STEP = 12;
	private ButtonWidget start, toggle, relative;
	private final List<ButtonWidget> sizeButtons = new ArrayList<>(), moveButtons = new ArrayList<>();
	private final boolean farmer;
	private final TextFieldWidget[] coords = new TextFieldWidget[3];
	/** The relative flag the coordinate fields were last filled for; -1 before the first fill. */
	private int filledFor = -1;

	public MinerScreen(MinerScreenHandler handler, PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		farmer = handler.farmer;
		backgroundHeight = MinerScreenHandler.PLAYER_Y + 82;
		playerInventoryTitleY = MinerScreenHandler.PLAYER_Y - 11;
		if (farmer) PackCore.signal("cheloniculture:farmer_screen");
		else PackCore.signal("cheloniculture:miner_screen");
	}

	@Override
	protected void init() {
		super.init();
		sizeButtons.clear();
		moveButtons.clear();
		moveButtons.add(button("turn_left", Miner.LEFT, 8, 18, 24));
		moveButtons.add(button("forward", Miner.FORWARD, 34, 18, 24));
		moveButtons.add(button("turn_right", Miner.RIGHT, 60, 18, 24));
		moveButtons.add(button("back", Miner.BACK, 34, 38, 24));
		moveButtons.add(button("up", Miner.UP, 8, 38, 24));
		moveButtons.add(button("down", Miner.DOWN, 60, 38, 24));
		if (farmer) {
			for (int i = 0; i < 4; i++) {
				int less = i < 3 ? Miner.WIDTH_DOWN + i * 2 : Farmer.DELAY_DOWN, more = i < 3 ? less + 1 : Farmer.DELAY_UP;
				for (ButtonWidget b : List.of(button("less", less, 92, FIELD_Y + i * FIELD_STEP, 15), button("more", more, 153, FIELD_Y + i * FIELD_STEP, 15))) {
					b.setHeight(FIELD_STEP);
					sizeButtons.add(b);
				}
			}
		} else {
			for (int i = 0; i < 3; i++) {
				sizeButtons.add(button("less", Miner.WIDTH_DOWN + i * 2, 92, 26 + i * 15, 15));
				sizeButtons.add(button("more", Miner.WIDTH_DOWN + i * 2 + 1, 153, 26 + i * 15, 15));
			}
		}
		start = addDrawableChild(ButtonWidget.builder(Text.translatable("miner.cheloniculture.start"), b -> pressStart()).dimensions(x + 8, y + 62, 50, 18).build());
		toggle = button("on", Miner.TOGGLE, 60, 62, 24);
		relative = button("relative", Miner.RELATIVE, 148, 26, 15);
		relative.setWidth(22);
		for (int i = 0; i < 3; i++) {
			TextFieldWidget field = new TextFieldWidget(textRenderer, x + 101, y + 26 + i * 15, 44, 13, Text.translatable("miner.cheloniculture.coord." + i));
			field.setMaxLength(9);
			field.setTextPredicate(s -> s.matches("-?\\d{0,8}"));
			coords[i] = addDrawableChild(field);
		}
		filledFor = -1;
	}

	private ButtonWidget button(String label, int id, int dx, int dy, int w) {
		return addDrawableChild(ButtonWidget.builder(Text.translatable("miner.cheloniculture." + label), b -> client.interactionManager.clickButton(handler.syncId, id))
			.dimensions(x + dx, y + dy, w, w < 20 ? 14 : 18).build());
	}

	/** Start (or Stop) the chosen task; for a move, send where to. */
	private void pressStart() {
		if (task() == MinerTask.MOVE && !running()) {
			int[] v = new int[3];
			for (int i = 0; i < 3; i++) {
				try { v[i] = coords[i].getText().isEmpty() || coords[i].getText().equals("-") ? 0 : Integer.parseInt(coords[i].getText()); }
				catch (NumberFormatException e) { v[i] = 0; }
			}
			ClientPlayNetworking.send(new MinerScreenHandler.Go(handler.syncId, v[0], v[1], v[2], isRelative()));
		} else {
			client.interactionManager.clickButton(handler.syncId, Miner.START);
		}
	}

	/** Fill the coordinate fields: offsets 0 0 0, or where the turtle stands. */
	private void fill() {
		Entity turtle = client.world == null ? null : client.world.getEntityById(handler.turtleId);
		BlockPos at = turtle == null ? BlockPos.ORIGIN : turtle.getBlockPos();
		int[] v = isRelative() ? new int[3] : new int[] {at.getX(), at.getY(), at.getZ()};
		for (int i = 0; i < 3; i++) coords[i].setText(Integer.toString(v[i]));
	}

	private MinerTask task() { return farmer ? MinerTask.QUARRY : MinerTask.of(handler.number(MinerScreenHandler.TASK)); }

	private FarmerTask farmerTask() { return FarmerTask.of(handler.number(MinerScreenHandler.TASK)); }

	/** The chosen tab, for either kind of turtle. */
	private int chosenTab() { return farmer ? farmerTask().ordinal() : task().ordinal(); }

	private int tabs() { return farmer ? FarmerTask.values().length : MinerTask.values().length; }

	private Item tabIcon(int i) { return farmer ? FarmerTask.values()[i].icon : MinerTask.values()[i].icon; }

	/** Lang key of tab {@code i}: its name, or {@code part} (".info", ".start", ".short"). */
	private String tabKey(int i, String part) {
		return farmer ? "farmer.cheloniculture.task." + FarmerTask.values()[i].key + part : key(MinerTask.values()[i], part);
	}

	private boolean field() { return farmer && farmerTask() == FarmerTask.FIELD; }

	private boolean running() { return handler.number(MinerScreenHandler.RUNNING) == 1; }

	private boolean on() { return handler.number(MinerScreenHandler.ON) == 1; }

	private boolean isRelative() { return handler.number(MinerScreenHandler.RELATIVE) == 1; }

	private static String key(MinerTask task, String part) { return "miner.cheloniculture.task." + task.key + part; }

	/** The tab under the mouse, or -1. */
	private int tabAt(double mouseX, double mouseY) {
		for (int i = 0; i < tabs(); i++) {
			int tx = x - TAB_OUT, ty = y + TAB_Y + i * TAB_STEP;
			if (mouseX >= tx && mouseX < tx + TAB_W - 3 && mouseY >= ty && mouseY < ty + TAB_H) return i;
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		int tab = tabAt(mouseX, mouseY);
		if (tab >= 0 && button == 0) {
			if (tab != chosenTab() && !running()) {
				client.interactionManager.clickButton(handler.syncId, Miner.TASK + tab);
				client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1f));
			}
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		// typing in a coordinate field must not close the screen (E) or drop items (Q)
		if (getFocused() instanceof TextFieldWidget field && field.isVisible() && keyCode != GLFW.GLFW_KEY_ESCAPE) {
			if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) { pressStart(); return true; }
			field.keyPressed(keyCode, scanCode, modifiers);
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	protected boolean isClickOutsideBounds(double mouseX, double mouseY, int left, int top, int button) {
		return tabAt(mouseX, mouseY) < 0 && super.isClickOutsideBounds(mouseX, mouseY, left, top, button);
	}

	@Override
	protected void drawBackground(DrawContext ctx, float delta, int mouseX, int mouseY) {
		int chosen = chosenTab();
		for (int i = 0; i < tabs(); i++) if (i != chosen) drawTab(ctx, i, false);
		ctx.fill(x, y, x + backgroundWidth, y + backgroundHeight, BORDER);
		ctx.fill(x + 1, y + 1, x + backgroundWidth - 1, y + backgroundHeight - 1, FACE);
		drawTab(ctx, chosen, true); // the chosen tab joins the window
		for (Slot s : handler.slots) {
			if (!s.isEnabled()) continue;
			ctx.drawGuiTexture(RenderLayer::getGuiTextured, SLOT, x + s.x - 1, y + s.y - 1, 18, 18);
			if (s.id == org.devines.cheloniculture.behavior.MinerState.FUEL_SLOT && !s.hasStack())
				ctx.drawTexture(RenderLayer::getGuiTextured, KELP_SLOT, x + s.x, y + s.y, 0f, 0f, 16, 16, 16, 16);
		}
	}

	private void drawTab(DrawContext ctx, int tab, boolean chosen) {
		int tx = x - TAB_OUT + (chosen ? 0 : 3), ty = y + TAB_Y + tab * TAB_STEP;
		int right = x + (chosen ? 1 : 0);
		ctx.fill(tx, ty, right, ty + TAB_H, BORDER);
		ctx.fill(tx + 1, ty + 1, right, ty + TAB_H - 1, chosen ? FACE : DIM);
		ctx.drawItem(new ItemStack(tabIcon(tab)), tx + (chosen ? 6 : 4), ty + 4);
	}

	@Override
	protected void drawForeground(DrawContext ctx, int mouseX, int mouseY) {
		super.drawForeground(ctx, mouseX, mouseY);
		MinerTask task = task();
		ctx.drawText(textRenderer, Text.translatable(tabKey(chosenTab(), "")), 92, farmer ? 15 : 16, 0x1C4C9C, false);
		if (field()) {
			for (int i = 0; i < 4; i++) {
				Text size = i < 3 ? Text.translatable("miner.cheloniculture." + FIELD_SIZES[i], handler.number(i))
					: Text.translatable("farmer.cheloniculture.delay", handler.number(MinerScreenHandler.DELAY));
				ctx.drawText(textRenderer, size, 130 - textRenderer.getWidth(size) / 2, FIELD_Y + 2 + i * FIELD_STEP, 0x404040, false);
			}
		} else if (farmer) {
			List<OrderedText> lines = textRenderer.wrapLines(Text.translatable(tabKey(chosenTab(), ".short")), 78);
			for (int i = 0; i < Math.min(4, lines.size()); i++) ctx.drawText(textRenderer, lines.get(i), 92, 27 + i * 9, 0x404040, false);
		} else if (task == MinerTask.QUARRY || task == MinerTask.TUNNEL) {
			String[] names = task == MinerTask.TUNNEL ? TUNNEL_SIZES : SIZES;
			for (int i = 0; i < 3; i++) {
				Text size = task == MinerTask.QUARRY && i == 2 && handler.number(i) == 0 ? Text.translatable("miner.cheloniculture.depth", "~")
					: Text.translatable("miner.cheloniculture." + names[i], handler.number(i));
				ctx.drawText(textRenderer, size, 130 - textRenderer.getWidth(size) / 2, 29 + i * 15, 0x404040, false);
			}
		} else if (task == MinerTask.MOVE) {
			for (int i = 0; i < 3; i++) ctx.drawText(textRenderer, Text.translatable("miner.cheloniculture.coord." + i), 93, 29 + i * 15, 0x404040, false);
		} else {
			List<OrderedText> lines = textRenderer.wrapLines(Text.translatable(key(task, ".short")), 78);
			for (int i = 0; i < Math.min(4, lines.size()); i++) ctx.drawText(textRenderer, lines.get(i), 92, 27 + i * 9, 0x404040, false);
		}
		// burn bar right of the fuel slot, like a furnace's flame: how much of the current kelp is left
		int bx = MinerScreenHandler.FUEL_X + 20, by = MinerScreenHandler.TOOL_Y + 5, bw = 36;
		int fuel = handler.number(MinerScreenHandler.FUEL), max = Math.max(1, handler.number(MinerScreenHandler.FUEL_MAX));
		ctx.fill(bx, by, bx + bw, by + 6, 0xFF373737);
		ctx.fill(bx + 1, by + 1, bx + bw - 1, by + 5, 0xFF8B8B8B);
		int filled = fuel <= 0 ? 0 : Math.max(1, (bw - 2) * Math.min(fuel, max) / max);
		ctx.fill(bx + 1, by + 1, bx + 1 + filled, by + 5, 0xFFF0A020);
		Text facing = Text.translatable("miner.cheloniculture.facing." + Math.floorMod(handler.number(MinerScreenHandler.HEADING), 4));
		ctx.drawText(textRenderer, facing, backgroundWidth - 8 - textRenderer.getWidth(facing), titleY, 0x1C4C9C, false);
		int status = handler.number(MinerScreenHandler.STATUS), left = handler.number(MinerScreenHandler.LEFT);
		Text line = !on() ? Text.translatable("miner.cheloniculture.switched_off")
			: farmer && status == Farmer.WAITING ? Text.translatable("farmer.cheloniculture.status." + status, String.format("%d:%02d", left / 60, left % 60))
			: farmer ? Text.translatable("farmer.cheloniculture.status." + status)
			: status == Miner.TRAVELING ? Text.translatable("miner.cheloniculture.status.12", left)
			: Text.translatable("miner.cheloniculture.status." + status);
		int room = backgroundWidth - 8 - 92; // never past the panel's right edge
		OrderedText shown = textRenderer.getWidth(line) <= room ? line.asOrderedText()
			: net.minecraft.util.Language.getInstance().reorder(net.minecraft.text.StringVisitable.concat(
				textRenderer.trimToWidth(line, room - textRenderer.getWidth("…")), Text.literal("…")));
		boolean rows = sizeButtons.stream().anyMatch(b -> b.visible); // under the -/+ rows it is centered on them, like their numbers
		int sx = rows ? 130 - textRenderer.getWidth(shown) / 2 : 92;
		ctx.drawText(textRenderer, shown, sx, field() ? FIELD_Y + 4 * FIELD_STEP + 1 : 72, 0x404040, false);
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		MinerTask task = task();
		boolean on = on(), idle = !running();
		start.setMessage(running() ? Text.translatable("miner.cheloniculture.stop") : Text.translatable(tabKey(chosenTab(), ".start")));
		start.active = on;
		toggle.setMessage(Text.translatable(on ? "miner.cheloniculture.on" : "miner.cheloniculture.off").formatted(on ? Formatting.DARK_GREEN : Formatting.DARK_RED));
		toggle.setTooltip(Tooltip.of(Text.translatable(on ? "miner.cheloniculture.on.tip" : "miner.cheloniculture.off.tip")));
		for (ButtonWidget b : moveButtons) b.active = on && idle;
		for (int i = 0; i < sizeButtons.size(); i++) {
			ButtonWidget b = sizeButtons.get(i);
			b.visible = farmer ? field() : task == MinerTask.QUARRY || task == MinerTask.TUNNEL;
			b.active = on && (idle || farmer && i >= 6); // a farmer's wait can be changed while it runs
		}
		boolean move = !farmer && task == MinerTask.MOVE;
		relative.visible = move;
		relative.setMessage(Text.translatable(isRelative() ? "miner.cheloniculture.relative" : "miner.cheloniculture.absolute"));
		relative.setTooltip(Tooltip.of(Text.translatable(isRelative() ? "miner.cheloniculture.relative.tip" : "miner.cheloniculture.absolute.tip")));
		for (TextFieldWidget field : coords) {
			field.setVisible(move);
			field.setEditable(idle);
		}
		int rel = isRelative() ? 1 : 0;
		if (rel != filledFor) {
			filledFor = rel;
			fill();
		}
		super.render(ctx, mouseX, mouseY, delta);
		int tab = tabAt(mouseX, mouseY);
		if (tab >= 0) {
			List<Text> tip = new ArrayList<>(List.of(Text.translatable(tabKey(tab, "")), Text.translatable(tabKey(tab, ".info")).formatted(Formatting.GRAY)));
			if (running() && tab != chosenTab()) tip.add(Text.translatable("miner.cheloniculture.task.busy").formatted(Formatting.RED));
			ctx.drawOrderedTooltip(textRenderer, tip.stream().flatMap(t -> textRenderer.wrapLines(t, 180).stream()).toList(), mouseX, mouseY);
		} else if (focusedSlot != null && focusedSlot.id == org.devines.cheloniculture.behavior.MinerState.FUEL_SLOT && !focusedSlot.hasStack()) {
			ctx.drawTooltip(textRenderer, List.of(Text.translatable("miner.cheloniculture.fuel"),
				Text.translatable(farmer ? "farmer.cheloniculture.fuel.tip" : "miner.cheloniculture.fuel.tip", handler.number(MinerScreenHandler.FUEL)).formatted(Formatting.GRAY)), mouseX, mouseY);
		} else {
			drawMouseoverTooltip(ctx, mouseX, mouseY);
		}
	}
}
