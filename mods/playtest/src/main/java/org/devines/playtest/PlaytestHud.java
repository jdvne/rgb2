package org.devines.playtest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * The always-on checklist panel (top-left). Toggle with the \ key.
 * The build's name ({@link Build}) heads it in double-size letters, so it's clear whose work is being tested.
 * Only the current item is shown in full (wrapped, with its hint); other rows are shortened to one line.
 */
public final class PlaytestHud {
	private static final int W = 340, ROW = 11, WINDOW = 8, MAX_WRAP = 6, HEADER = 34;

	private record Line(OrderedText text, int color, boolean shadow, boolean highlight) {}

	public static void render(DrawContext ctx) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!Playtest.hudVisible || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;
		TextRenderer tr = mc.textRenderer;
		int textW = W - 10;
		List<Line> lines = new ArrayList<>();
		Checklist list = Playtest.current();

		if (list == null) {
			wrap(tr, lines, "Playtest: no checklists found (assets/<mod>/playtest/*.json)", textW, 0xFFFFAA55, true, false, "", MAX_WRAP);
		} else {
			int n = list.items().size();
			int pass = Playtest.count(list, Results.State.PASS), fail = Playtest.count(list, Results.State.FAIL), skip = Playtest.count(list, Results.State.SKIP);
			wrap(tr, lines, list.title() + "  " + (pass + skip) + "/" + n + (fail > 0 ? "  " + fail + " FAILED" : ""), textW,
				fail > 0 ? 0xFFFF7777 : 0xFFFFFFFF, true, false, "", 2);

			int start = Math.max(0, Math.min(Playtest.RESULTS.currentIndex - WINDOW / 2, Math.max(0, n - WINDOW)));
			int end = Math.min(n, start + WINDOW);
			for (int i = start; i < end; i++) {
				Checklist.Item it = list.items().get(i);
				Results.State st = Playtest.RESULTS.state(list.id(), it.id());
				Results.Entry en = Playtest.RESULTS.get(list.id(), it.id());
				String mark = switch (st) { case PASS -> "[x]"; case FAIL -> "[!]"; case SKIP -> "[-]"; default -> "[ ]"; };
				int color = switch (st) { case PASS -> 0xFF77DD77; case FAIL -> 0xFFFF6B6B; case SKIP -> 0xFF8A8A8A; default -> 0xFFFFFFFF; };
				boolean isCur = i == Playtest.RESULTS.currentIndex;
				String text = (isCur ? "> " : "  ") + mark + " " + it.text() + (it.auto() != null && st == Results.State.PENDING ? " (auto)" : "") + (en != null && !en.note().isEmpty() ? " *" : "");
				if (isCur) wrap(tr, lines, text, textW, color, false, true, "      ", MAX_WRAP);
				else lines.add(new Line(Text.literal(shorten(tr, text, textW)).asOrderedText(), color, false, false));
			}
			// the current item's details, each in its own block with a blank line before it
			Checklist.Item cur = Playtest.currentItem();
			if (cur != null && !cur.run().isEmpty()) {
				gap(lines);
				wrap(tr, lines, "setup (' key): " + (cur.setup().isEmpty() ? String.join(", ", cur.run()) : cur.setup()), textW, 0xFF8FE0FF, false, false, "", MAX_WRAP);
			}
			if (cur != null && !cur.hint().isEmpty()) { gap(lines); wrap(tr, lines, cur.hint(), textW, 0xFFB8C7FF, false, false, "", MAX_WRAP); }
			Results.Entry curEntry = cur == null ? null : Playtest.RESULTS.get(list.id(), cur.id());
			if (curEntry != null && !curEntry.note().isEmpty()) { gap(lines); wrap(tr, lines, "note: " + curEntry.note(), textW, 0xFFE8D27A, false, false, "", 3); }
			if (Playtest.flashUntil > System.currentTimeMillis()) { gap(lines); wrap(tr, lines, Playtest.flash, textW, 0xFF77DD77, true, false, "", 2); }
		}
		gap(lines);
		wrap(tr, lines, "Y pass   N fail   , skip   [ ] move   ' run commands   ; note   U lists   \\ hide", textW, 0xFF8A8A8A, false, false, "", 3);

		int x = 6, y = 6;
		int header = Build.CURRENT.named() ? HEADER : 0;
		ctx.fill(x, y, x + W, y + header + 8 + lines.size() * ROW, 0xB0000000);
		if (header > 0) {
			ctx.fill(x, y, x + W, y + header, 0xD0204A6B);
			ctx.getMatrices().push();
			ctx.getMatrices().translate(x + 5, y + 4, 0);
			ctx.getMatrices().scale(2, 2, 1);
			ctx.drawText(tr, shorten(tr, Build.CURRENT.name(), textW / 2), 0, 0, 0xFFFFE27A, true);
			ctx.getMatrices().pop();
			ctx.drawText(tr, shorten(tr, Build.CURRENT.detail(), textW), x + 5, y + 23, 0xFFC8D8E4, false);
		}
		int ry = y + header + 4;
		for (Line l : lines) {
			if (l.highlight()) ctx.fill(x + 1, ry - 1, x + W - 1, ry + ROW - 2, 0x40FFFFFF);
			ctx.drawText(tr, l.text(), x + 5, ry, l.color(), l.shadow());
			ry += ROW;
		}
	}

	private static void gap(List<Line> out) { out.add(new Line(OrderedText.EMPTY, 0, false, false)); }

	/** Word-wrap text into lines (continuation lines indented), capped at maxLines with an ellipsis on the last. */
	private static void wrap(TextRenderer tr, List<Line> out, String text, int width, int color, boolean shadow, boolean highlight, String indent, int maxLines) {
		List<OrderedText> wrapped = tr.wrapLines(Text.literal(text), width);
		for (int i = 0; i < wrapped.size() && i < maxLines; i++) {
			boolean last = i == maxLines - 1 && wrapped.size() > maxLines;
			OrderedText t = wrapped.get(i);
			if (last) t = OrderedText.concat(t, Text.literal("...").asOrderedText());
			out.add(new Line(i == 0 || indent.isEmpty() ? t : OrderedText.concat(Text.literal(indent).asOrderedText(), t), color, shadow, highlight));
		}
	}

	private static String shorten(TextRenderer tr, String s, int width) {
		return tr.getWidth(s) <= width ? s : tr.trimToWidth(s, width - tr.getWidth("...")) + "...";
	}

	private PlaytestHud() {}
}
