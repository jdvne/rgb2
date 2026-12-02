package org.devines.playtest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** The always-on checklist panel (top-left). Toggle with the \ key. */
public final class PlaytestHud {
	private static final int W = 270, ROW = 11, WINDOW = 8;

	public static void render(DrawContext ctx) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!Playtest.hudVisible || mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud()) return;
		TextRenderer tr = mc.textRenderer;
		Checklist list = Playtest.current();
		int x = 6, y = 6;
		if (list == null) {
			ctx.fill(x, y, x + W, y + 24, 0xB0000000);
			ctx.drawText(tr, "Playtest: no checklists found (assets/<mod>/playtest/*.json)", x + 4, y + 8, 0xFFFFAA55, true);
			return;
		}
		int n = list.items().size();
		int start = Math.max(0, Math.min(Playtest.RESULTS.currentIndex - WINDOW / 2, Math.max(0, n - WINDOW)));
		int end = Math.min(n, start + WINDOW);
		Checklist.Item cur = Playtest.currentItem();
		int height = 14 + (end - start) * ROW + 24 + (Playtest.flashUntil > System.currentTimeMillis() ? ROW : 0);
		ctx.fill(x, y, x + W, y + height, 0xB0000000);

		int pass = Playtest.count(list, Results.State.PASS), fail = Playtest.count(list, Results.State.FAIL), skip = Playtest.count(list, Results.State.SKIP);
		String head = list.title() + "  " + (pass + skip) + "/" + n + (fail > 0 ? "  " + fail + " FAILED" : "");
		ctx.drawText(tr, tr.trimToWidth(head, W - 8), x + 4, y + 3, fail > 0 ? 0xFFFF7777 : 0xFFFFFFFF, true);
		int ry = y + 14;
		for (int i = start; i < end; i++) {
			Checklist.Item it = list.items().get(i);
			Results.State st = Playtest.RESULTS.state(list.id(), it.id());
			Results.Entry en = Playtest.RESULTS.get(list.id(), it.id());
			String mark = switch (st) { case PASS -> "[x]"; case FAIL -> "[!]"; case SKIP -> "[-]"; default -> "[ ]"; };
			int color = switch (st) { case PASS -> 0xFF77DD77; case FAIL -> 0xFFFF6B6B; case SKIP -> 0xFF8A8A8A; default -> 0xFFFFFFFF; };
			boolean isCur = i == Playtest.RESULTS.currentIndex;
			if (isCur) ctx.fill(x + 1, ry - 1, x + W - 1, ry + ROW - 2, 0x60FFFFFF);
			String text = (isCur ? "> " : "  ") + mark + " " + it.text() + (it.auto() != null && st == Results.State.PENDING ? " (auto)" : "") + (en != null && !en.note().isEmpty() ? " *" : "");
			ctx.drawText(tr, tr.trimToWidth(text, W - 8), x + 4, ry, color, false);
			ry += ROW;
		}
		if (cur != null && !cur.hint().isEmpty()) {
			ctx.drawText(tr, tr.trimToWidth(cur.hint(), W - 8), x + 4, ry + 2, 0xFFB8C7FF, false);
		}
		ry += 12;
		if (Playtest.flashUntil > System.currentTimeMillis()) { ctx.drawText(tr, tr.trimToWidth(Playtest.flash, W - 8), x + 4, ry, 0xFF77DD77, true); ry += ROW; }
		ctx.drawText(tr, "Y pass  N fail  , skip  [ ] move  ' run  ; note  U lists  \\ hide", x + 4, ry, 0xFF8A8A8A, false);
	}

	private PlaytestHud() {}
}
