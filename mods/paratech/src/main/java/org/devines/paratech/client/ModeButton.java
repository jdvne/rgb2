package org.devines.paratech.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.Text;

/** Says which of its ways a machine works in; a click changes to the next. */
final class ModeButton extends PressableWidget {
	private final Runnable next;

	ModeButton(int x, int y, int width, Runnable next) {
		super(x, y, width, 13, Text.empty());
		this.next = next;
	}

	@Override public void onPress() { next.run(); }

	@Override
	protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
		int x = getX(), y = getY();
		ctx.fill(x, y, x + width, y + height, isSelected() ? 0xFFFFFFFF : Gui.DARK);
		ctx.fill(x + 1, y + 1, x + width - 1, y + height - 1, isHovered() ? 0xFF7A7A86 : 0xFF62626C);
		var font = MinecraftClient.getInstance().textRenderer;
		ctx.drawText(font, getMessage(), x + (width + 1 - font.getWidth(getMessage())) / 2, y + 3, 0xFFFFFFFF, true);
	}

	@Override protected void appendClickableNarrations(NarrationMessageBuilder builder) { appendDefaultNarrations(builder); }
}
