package org.devines.tryitout.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.devines.tryitout.Tutorial;

import java.util.ArrayList;
import java.util.List;

/** Top-right panel in the sandbox: the step you are on, its explanation, then the two keys and what each does now. */
final class GuideHud {
	private static final int W = 250, ROW = 10, MAX_TEXT = 14, GAP = 10, CONTROL_ROW = 12, CAP_SPACE = 26;

	private GuideHud() {}

	static void render(DrawContext ctx) {
		MinecraftClient mc = MinecraftClient.getInstance();
		Tutorial t = TryItOutClient.active();
		int i = TryItOutClient.activeStep;
		if (t == null || i < 0 || i >= t.steps().size() || !TryItOutClient.guideVisible || !TryItOutClient.inSandbox(mc)
			|| mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud() || mc.currentScreen != null) return;
		TextRenderer tr = mc.textRenderer;
		int textW = W - 10;
		List<OrderedText> lines = new ArrayList<>();
		List<Integer> colors = new ArrayList<>();
		add(tr, lines, colors, t.title().copy().formatted(Formatting.BOLD), textW, 0xFFFFC857, 1);
		add(tr, lines, colors, Text.literal((Progress.done(t, i) ? "\u2714 " : "") + (i + 1) + "/" + t.steps().size() + "  ").append(t.stepTitle(i)), textW, 0xFFFFF3B0, 2);
		add(tr, lines, colors, t.stepText(i), textW, 0xFFE6E6E6, MAX_TEXT);
		// controls: after a gap and a rule, one row per key, each key drawn as a key cap
		Text nextLabel = i + 1 < t.steps().size()
			? Text.translatable("tryitout.guide.next_" + switch (t.steps().get(i + 1).kind()) { case TEXT -> "read"; case SCENE -> "build"; case ACTION -> "do"; },
				t.stepTitle(i + 1))
			: Text.translatable("tryitout.guide.last");
		List<Control> controls = List.of(
			new Control(Text.keybind("tryitout.key.next"), tr.wrapLines(nextLabel, textW - CAP_SPACE), 0xFFBFD0FF),
			new Control(Text.keybind("tryitout.key.open"), tr.wrapLines(Text.translatable("tryitout.guide.menu"), textW - CAP_SPACE), 0xFFA8A8A8));
		int controlRows = controls.stream().mapToInt(c -> Math.min(2, c.lines().size())).sum();

		int x = ctx.getScaledWindowWidth() - W - 6, y = 6;
		int h = 8 + lines.size() * ROW + GAP + controlRows * CONTROL_ROW + (controls.size() - 1) * 2;
		ctx.fill(x, y, x + W, y + h, 0xB0000000);
		ctx.fill(x, y, x + 2, y + h, 0xFFFFC857);
		int ry = y + 4;
		for (int n = 0; n < lines.size(); n++) {
			ctx.drawText(tr, lines.get(n), x + 6, ry, colors.get(n), n < 2);
			ry += ROW;
		}
		ry += GAP / 2;
		ctx.fill(x + 6, ry - 2, x + W - 6, ry - 1, 0x50FFFFFF);
		ry += GAP / 2 - 2;
		for (Control c : controls) {
			int capW = Math.max(11, tr.getWidth(c.key()) + 6);
			ctx.fill(x + 6, ry, x + 6 + capW, ry + 11, 0xFFB0B0B0);
			ctx.fill(x + 7, ry + 1, x + 5 + capW, ry + 10, 0xFF303030);
			ctx.drawText(tr, c.key(), x + 6 + (capW - tr.getWidth(c.key())) / 2, ry + 2, 0xFFFFFFFF, false);
			for (int n = 0; n < Math.min(2, c.lines().size()); n++) {
				ctx.drawText(tr, c.lines().get(n), x + 6 + CAP_SPACE, ry + 2, c.color(), false);
				ry += CONTROL_ROW;
			}
			ry += 2;
		}
	}

	private record Control(Text key, List<OrderedText> lines, int color) {}

	private static void add(TextRenderer tr, List<OrderedText> out, List<Integer> colors, Text text, int width, int color, int max) {
		List<OrderedText> wrapped = tr.wrapLines(text, width);
		for (int n = 0; n < wrapped.size() && n < max; n++) {
			OrderedText line = wrapped.get(n);
			if (n == max - 1 && wrapped.size() > max) line = OrderedText.concat(line, Text.literal("...").asOrderedText());
			out.add(line);
			colors.add(color);
		}
	}
}
