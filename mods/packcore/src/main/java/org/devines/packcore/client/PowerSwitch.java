package org.devines.packcore.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.text.Text;
import org.devines.packcore.PackCore;
import org.devines.packcore.Power;
import org.devines.packcore.PowerSetting;

import java.nio.file.Path;
import java.util.Locale;

/**
 * The small button on a powered machine's screen: it says which unit this player reads power in, and a click changes it,
 * everywhere at once and for good. Its place is the free end of the "Inventory" line: {@link #above}.
 */
public final class PowerSwitch extends PressableWidget {
	private static final int W = 22, H = 9;

	private PowerSwitch(int x, int y) {
		super(x, y, W, H, Text.empty());
		label();
	}

	/** For a screen whose top left inventory slot has its item at (x, y): right above the last column. */
	public static PowerSwitch above(int x, int y) { return new PowerSwitch(x + 9 * 18 - 1 - W, y - 11); }

	static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("packcore-client.json"); }

	private static Power.Unit other() { return Power.shown() == Power.Unit.SPU ? Power.Unit.RF : Power.Unit.SPU; }

	private void label() {
		setMessage(Text.literal(Power.shown().name()));
		setTooltip(Tooltip.of(Text.translatable("gui.packcore.power_unit", Power.shown().name(), other().name()).append("\n")
			.append(Text.translatable("gui.packcore.power_rate", Power.RF_PER_SPU))));
	}

	@Override
	public void onPress() {
		Power.show(other());
		PowerSetting.save(file(), Power.shown());
		label();
		MinecraftClient.getInstance().inGameHud.getChatHud().reset(); // its lines are wrapped once, when they come in
		PackCore.signal("packcore:power_unit:" + Power.shown().name().toLowerCase(Locale.ROOT));
	}

	@Override
	protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
		int x = getX(), y = getY();
		ctx.fill(x, y, x + W, y + H, isSelected() ? 0xFFFFFFFF : 0xFF373737);
		ctx.fill(x + 1, y + 1, x + W - 1, y + H - 1, isHovered() ? 0xFF6E6E8E : 0xFF6E6E6E);
		var font = MinecraftClient.getInstance().textRenderer;
		ctx.drawText(font, getMessage(), x + (W + 1 - font.getWidth(getMessage())) / 2, y + 1, 0xFFFFFFFF, false);
	}

	@Override protected void appendClickableNarrations(NarrationMessageBuilder builder) { appendDefaultNarrations(builder); }
}
