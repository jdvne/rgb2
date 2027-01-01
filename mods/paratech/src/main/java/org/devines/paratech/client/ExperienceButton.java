package org.devines.paratech.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.Text;

/** How much experience a machine holds; a click takes it. */
final class ExperienceButton extends PressableWidget {
	private final Runnable take;

	ExperienceButton(int x, int y, int width, Runnable take) {
		super(x, y, width, 13, Text.empty());
		this.take = take;
		setTooltip(Tooltip.of(Text.translatable("gui.paratech.damage.take")));
		show(0);
	}

	void show(int points) {
		active = points > 0;
		setMessage(Text.translatable("gui.paratech.damage.experience", points));
	}

	@Override public void onPress() { take.run(); }

	@Override
	protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
		int x = getX(), y = getY();
		ctx.fill(x, y, x + width, y + height, active && isSelected() ? 0xFFFFFFFF : 0xFF373737);
		ctx.fill(x + 1, y + 1, x + width - 1, y + height - 1, !active ? 0xFF8B8B8B : isHovered() ? 0xFF4F7A2A : 0xFF3A5A20);
		var font = MinecraftClient.getInstance().textRenderer;
		ctx.drawText(font, getMessage(), x + (width + 1 - font.getWidth(getMessage())) / 2, y + 3, active ? 0xFF80FF20 : 0xFF5A5A5A, active);
	}

	@Override protected void appendClickableNarrations(NarrationMessageBuilder builder) { appendDefaultNarrations(builder); }
}
