package org.devines.cheloniculture.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import org.devines.cheloniculture.climate.Climate;
import org.devines.cheloniculture.climate.Conditions;
import org.devines.cheloniculture.climate.Habitat;
import org.devines.cheloniculture.genetics.TurtleType;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The little climate mark on a turtle or clutch in a machine GUI: ▲ green = its ideal climate (x1.5), ▼ red = one it
 * dislikes (x0.5), ● grey = neutral. Hovering it explains.
 */
final class ClimateBadge {
	static final int IDEAL = 0xFF6FE070, DISLIKED = 0xFFFF6B5E, NEUTRAL = 0xFF9AA0A0, FROZEN = 0xFF7FC8FF;

	/** The climate a machine at {@code pos} (or near the player) gives, from what is in its sample slot. */
	static Conditions machine(@Nullable BlockPos pos, ItemStack sample, boolean climateMachine) {
		MinecraftClient mc = MinecraftClient.getInstance();
		BlockPos at = pos != null ? pos : mc.player.getBlockPos();
		return Conditions.machine(mc.world, at, climateMachine ? Climate.biomeOf(sample) : null, ItemStack.EMPTY);
	}

	/** ▲ sped up, ▼ slowed, ✕ not growing at all (a turtle away from its own dimension in a nursery), ● normal. */
	static String symbol(double factor) { return factor <= 0 ? "✕" : factor > 1 ? "▲" : factor < 1 ? "▼" : "●"; }

	static int color(double factor) { return factor <= 0 ? FROZEN : factor > 1 ? IDEAL : factor < 1 ? DISLIKED : NEUTRAL; }

	/** Draws the mark with its top-left at (px, py); returns true if the mouse is on it (for the tooltip). */
	static boolean draw(DrawContext ctx, TextRenderer tr, double factor, int px, int py, int mouseX, int mouseY) {
		ctx.drawText(tr, symbol(factor), px, py, color(factor), true);
		return mouseX >= px - 1 && mouseX < px + 8 && mouseY >= py - 1 && mouseY < py + 9;
	}

	static List<Text> tooltip(TurtleType type, Conditions here) {
		double f = Habitat.factor(type, here.family());
		String key = f > 1 ? "screen.cheloniculture.here_ideal" : f < 1 ? "screen.cheloniculture.here_disliked" : "screen.cheloniculture.here_neutral";
		return List.of(Text.translatable(type.langKey()), Text.translatable(key, Text.translatable(here.family().langKey()),
			String.format("%.1f", f).replace(".0", "")));
	}

	private ClimateBadge() {}
}
