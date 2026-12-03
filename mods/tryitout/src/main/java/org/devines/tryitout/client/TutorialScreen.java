package org.devines.tryitout.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.devines.tryitout.TryItOut;
import org.devines.tryitout.Tutorial;

import java.util.ArrayList;
import java.util.List;

/**
 * The tutorial menu: tutorials grouped by mod on the left, the chosen one's explanation and steps on the right. A scene
 * step's button builds it in your sandbox plot; an action step's button works once that scene is up.
 */
public class TutorialScreen extends Screen {
	/** Steps are indented past their check box; the list's box sits at its right edge. */
	private static final int CHECK = 10, CHECK_INDENT = 14;
	private static final int LIST_W = 160, PAD = 8, TOP = 28, ROW = 20, HEADER = 16, LINE = 10, BUTTON_W = 70;
	private static Identifier selected;
	private static double listScroll, detailScroll;

	private record Row(String header, Tutorial tutorial) {}

	/** One piece of the right panel, laid out at a y relative to the panel's top (before scrolling). */
	private record Block(int y, List<OrderedText> lines, int color, int stepIndex, int height) {}

	private final List<Row> rows = new ArrayList<>();
	private final List<Block> blocks = new ArrayList<>();
	private int detailHeight;

	public TutorialScreen() { super(Text.translatable("tryitout.menu.title")); }

	@Override
	protected void init() {
		org.devines.packcore.PackCore.signal("tryitout:menu");
		rows.clear();
		String group = null;
		for (Tutorial t : TryItOut.all()) {
			String g = groupName(t);
			if (!g.equals(group)) { rows.add(new Row(g, null)); group = g; }
			rows.add(new Row(null, t));
		}
		if (selected == null || TryItOut.get(selected) == null) {
			Tutorial active = TryItOutClient.active();
			selected = active != null ? active.id() : rows.stream().filter(r -> r.tutorial() != null).map(r -> r.tutorial().id()).findFirst().orElse(null);
		}
		rebuild();
	}

	private static String groupName(Tutorial t) {
		return String.join(" + ", t.mods().stream().map(id -> FabricLoader.getInstance().getModContainer(id)
			.map(m -> m.getMetadata().getName()).orElse(id)).toList());
	}

	private int bottom() { return height - 34; }

	private int detailX() { return PAD + LIST_W + PAD; }

	private int detailW() { return width - detailX() - PAD; }

	/** Re-lay the right panel and re-place every button (they move with scrolling). */
	private void rebuild() {
		clearChildren();
		blocks.clear();
		Tutorial t = selected == null ? null : TryItOut.get(selected);
		int textW = detailW() - 12;
		int y = 6;
		if (t != null) {
			y = add(y, textRenderer.wrapLines(t.title().copy().formatted(Formatting.BOLD), textW - 22), 0xFFFFC857, -1, 4) + 2;
			y = add(y, textRenderer.wrapLines(t.summary(), textW), 0xFFDDDDDD, -1, 8);
			for (int i = 0; i < t.steps().size(); i++) {
				Tutorial.Kind kind = t.steps().get(i).kind();
				int stepTextW = (kind == Tutorial.Kind.TEXT ? textW - 6 : textW - BUTTON_W - 10) - CHECK_INDENT;
				List<OrderedText> lines = new ArrayList<>(textRenderer.wrapLines(Text.literal((i + 1) + ". ").append(t.stepTitle(i)).formatted(Formatting.YELLOW), stepTextW));
				lines.addAll(textRenderer.wrapLines(t.stepText(i), stepTextW));
				int h = Math.max(lines.size() * LINE + 8, kind == Tutorial.Kind.TEXT ? 0 : 28);
				blocks.add(new Block(y, lines, 0xFFE6E6E6, i, h));
				y += h + 4;
			}
		}
		detailHeight = y;
		detailScroll = MathHelper.clamp(detailScroll, 0, Math.max(0, detailHeight - (bottom() - TOP)));
		listScroll = MathHelper.clamp(listScroll, 0, Math.max(0, listHeight() - (bottom() - TOP)));

		if (t != null) {
			boolean sceneUp = TryItOutClient.inSandbox(client) && t.id().equals(TryItOutClient.activeTutorial);
			for (Block b : blocks) {
				if (b.stepIndex() < 0) continue;
				Tutorial.Kind kind = t.steps().get(b.stepIndex()).kind();
				if (kind == Tutorial.Kind.TEXT) continue;
				int by = TOP + b.y() - (int) detailScroll + 4;
				if (by < TOP || by + 20 > bottom()) continue;
				int step = b.stepIndex();
				ButtonWidget button = ButtonWidget.builder(Text.translatable(kind == Tutorial.Kind.SCENE ? (sceneUp ? "tryitout.menu.rebuild" : "tryitout.menu.build") : "tryitout.menu.do"),
						x -> run(t, step)).dimensions(detailX() + detailW() - BUTTON_W - 6, by, BUTTON_W, 20).build();
				if (kind == Tutorial.Kind.ACTION && !sceneUp) {
					button.active = false;
					button.setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.translatable("tryitout.menu.needs_scene")));
				}
				addDrawableChild(button);
			}
		}
		int bw = 120, by = height - 26;
		ButtonWidget leave = ButtonWidget.builder(Text.translatable("tryitout.menu.leave"), b -> { ClientPlayNetworking.send(new TryItOut.LeavePayload()); close(); })
			.dimensions(width / 2 - bw - 4, by, bw, 20).build();
		leave.active = TryItOutClient.inSandbox(client);
		addDrawableChild(leave);
		addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> close()).dimensions(width / 2 + 4, by, bw, 20).build());
	}

	private int add(int y, List<OrderedText> lines, int color, int step, int gapAfter) {
		blocks.add(new Block(y, lines, color, step, lines.size() * LINE));
		return y + lines.size() * LINE + gapAfter;
	}

	private void run(Tutorial t, int step) {
		ClientPlayNetworking.send(new TryItOut.RunPayload(t.id(), step));
		close();
	}

	private int listHeight() { return rows.stream().mapToInt(r -> r.tutorial() == null ? HEADER : ROW).sum(); }

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx, mouseX, mouseY, delta);
		ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 10, 0xFFFFFFFF);
		int bottom = bottom();

		// left: the list
		ctx.fill(PAD, TOP, PAD + LIST_W, bottom, 0x90000000);
		ctx.enableScissor(PAD, TOP, PAD + LIST_W, bottom);
		int y = TOP - (int) listScroll;
		for (Row r : rows) {
			if (r.tutorial() == null) {
				ctx.drawText(textRenderer, Text.literal(r.header()).formatted(Formatting.GRAY, Formatting.UNDERLINE), PAD + 4, y + 5, 0xFFAAAAAA, false);
				y += HEADER;
				continue;
			}
			Tutorial t = r.tutorial();
			boolean sel = t.id().equals(selected), hover = mouseX >= PAD && mouseX < PAD + LIST_W && mouseY >= y && mouseY < y + ROW && mouseY >= TOP && mouseY < bottom;
			if (sel || hover) ctx.fill(PAD + 1, y, PAD + LIST_W - 1, y + ROW, sel ? 0x60FFC857 : 0x30FFFFFF);
			ctx.drawItem(t.icon().get(), PAD + 4, y + 2);
			ctx.drawText(textRenderer, textRenderer.trimToWidth(t.title(), LIST_W - 30 - CHECK_INDENT).getString(), PAD + 24, y + 6, sel ? 0xFFFFE08A : 0xFFFFFFFF, true);
			int done = Progress.count(t);
			checkBox(ctx, listCheckX(), y + 5, done == t.steps().size(), done > 0, mouseX, mouseY);
			y += ROW;
		}
		if (rows.isEmpty()) ctx.drawText(textRenderer, Text.translatable("tryitout.menu.empty"), PAD + 4, TOP + 6, 0xFFAAAAAA, false);
		ctx.disableScissor();

		// right: the chosen tutorial
		int dx = detailX(), dw = detailW();
		ctx.fill(dx, TOP, dx + dw, bottom, 0x90000000);
		Tutorial t = selected == null ? null : TryItOut.get(selected);
		if (t == null) return;
		ctx.enableScissor(dx, TOP, dx + dw, bottom);
		int top = TOP - (int) detailScroll;
		boolean first = true;
		for (Block b : blocks) {
			int by = top + b.y();
			if (b.stepIndex() >= 0) {
				boolean current = t.id().equals(TryItOutClient.activeTutorial) && b.stepIndex() == TryItOutClient.activeStep && TryItOutClient.inSandbox(client);
				ctx.fill(dx + 4, by, dx + dw - 4, by + b.height(), current ? 0x50FFC857 : 0x30FFFFFF);
				if (t.steps().get(b.stepIndex()).kind() == Tutorial.Kind.TEXT) ctx.fill(dx + 4, by, dx + 6, by + b.height(), 0xFF6F86D6);
				else ctx.fill(dx + 4, by, dx + 6, by + b.height(), 0xFFFFC857);
			}
			int ly = by + (b.stepIndex() >= 0 ? 4 : 0);
			int lx = dx + (b.stepIndex() >= 0 ? 10 + CHECK_INDENT : 6) + (first ? 20 : 0);
			if (b.stepIndex() >= 0) checkBox(ctx, dx + 10, by + 3, Progress.done(t, b.stepIndex()), false, mouseX, mouseY);
			if (first) ctx.drawItem(t.icon().get(), dx + 6, by - 4);
			for (OrderedText line : b.lines()) {
				ctx.drawText(textRenderer, line, lx, ly, b.color(), first);
				ly += LINE;
			}
			first = false;
		}
		ctx.disableScissor();
		if (detailHeight > bottom - TOP) { // scroll bar
			int track = bottom - TOP, bar = Math.max(16, track * track / detailHeight);
			int barY = TOP + (int) ((track - bar) * (detailScroll / (detailHeight - track)));
			ctx.fill(dx + dw - 3, barY, dx + dw - 1, barY + bar, 0x80FFFFFF);
		}
	}

	private int listCheckX() { return PAD + LIST_W - CHECK - 5; }

	private static boolean in(double mx, double my, int x, int y) { return mx >= x - 1 && mx < x + CHECK + 1 && my >= y - 1 && my < y + CHECK + 1; }

	/** A check box: ticked, partly done (a dash), or empty. */
	private void checkBox(DrawContext ctx, int x, int y, boolean ticked, boolean partly, int mouseX, int mouseY) {
		boolean hover = in(mouseX, mouseY, x, y);
		ctx.fill(x, y, x + CHECK, y + CHECK, hover ? 0xFFDDDDDD : 0xFF8A8A8A);
		ctx.fill(x + 1, y + 1, x + CHECK - 1, y + CHECK - 1, ticked ? 0xFF3E8E41 : 0xFF202020);
		if (ticked) ctx.drawText(textRenderer, "\u2714", x + 2, y + 1, 0xFFFFFFFF, false);
		else if (partly) ctx.fill(x + 3, y + 4, x + CHECK - 3, y + 6, 0xFFB0B0B0);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (super.mouseClicked(mx, my, button)) return true;
		Tutorial shown = selected == null ? null : TryItOut.get(selected);
		if (shown != null && mx >= detailX() && my >= TOP && my < bottom()) {
			for (Block b : blocks) {
				if (b.stepIndex() >= 0 && in(mx, my, detailX() + 10, TOP - (int) detailScroll + b.y() + 3)) { Progress.toggle(shown, b.stepIndex()); return true; }
			}
		}
		if (mx >= PAD && mx < PAD + LIST_W && my >= TOP && my < bottom()) {
			int y = TOP - (int) listScroll;
			for (Row r : rows) {
				int h = r.tutorial() == null ? HEADER : ROW;
				if (r.tutorial() != null && in(mx, my, listCheckX(), y + 5)) { Progress.toggleAll(r.tutorial()); return true; }
				if (r.tutorial() != null && my >= y && my < y + h) {
					if (!r.tutorial().id().equals(selected)) { selected = r.tutorial().id(); detailScroll = 0; rebuild(); }
					return true;
				}
				y += h;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		if (mx < detailX()) listScroll -= v * ROW;
		else detailScroll -= v * LINE * 3;
		rebuild();
		return true;
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (client != null) {
			for (var k : client.options.allKeys) {
				if (k.getTranslationKey().equals("tryitout.key.open") && k.matchesKey(key, scan)) { close(); return true; }
			}
		}
		return super.keyPressed(key, scan, mods);
	}

	@Override
	public boolean shouldPause() { return false; }
}
