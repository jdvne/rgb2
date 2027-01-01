package org.devines.gunner.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import org.devines.gunner.Gun;
import org.devines.gunner.ModSounds;
import org.devines.gunner.Tuning;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.net.Net;
import org.devines.gunner.shoot.Trigger;

/** Rounds left beside the hotbar; under the crosshair, how far a reload or a charge is; over it, the mark of a hit. */
final class GunHud {
	private static final int WHITE = 0xFFFFFFFF, RED = 0xFFFF4040, GRAY = 0xFFA0A0A0, EMPTY = 0xFFFF6060, FULL = 0xFFFFC040;
	private static final float MARK_TICKS = 6;
	private static Net.Hit hit;
	private static float hitAge;

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Net.Hit.ID, (h, context) -> {
			hit = h;
			hitAge = 0;
			if (h.headshot()) context.player().playSound(ModSounds.HEADSHOT.value(), 1, 1);
			else context.player().playSound(ModSounds.HIT.value(), 0.8f, Tuning.hitPitch(h.damage()));
		});
		HudRenderCallback.EVENT.register(GunHud::render);
	}

	private static void render(DrawContext draw, RenderTickCounter counter) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		if (player == null || client.options.hudHidden || player.isSpectator()) return;
		int cx = draw.getScaledWindowWidth() / 2, cy = draw.getScaledWindowHeight() / 2;
		if (hit != null) {
			hitAge += counter.getLastFrameDuration();
			if (hitAge >= MARK_TICKS) hit = null;
			else mark(draw, cx, cy);
		}
		ItemStack main = player.getMainHandStack(), off = player.getOffHandStack();
		Gun gun = Gun.of(main);
		if (gun == null) return;
		if (GunControl.reloadLeft > 0) bar(draw, cx, cy + 12, 1 - (GunControl.reloadLeft - counter.getTickDelta(false)) / GunControl.reloadTotal, WHITE);
		else if (Scope.isUp()) bar(draw, cx, cy + 12, GunControl.charge(), GunControl.charge() >= 1 ? FULL : WHITE);

		int y = draw.getScaledWindowHeight() - 20;
		int x = cx + 99 + (player.getMainArm() == Arm.LEFT && !off.isEmpty() ? 29 : 0); // past the slot of the other hand, if it is on this side
		if (GunItem.isAkimbo(main, off)) {
			// as they are on the screen: the left hand's on the left
			boolean mirrored = player.getMainArm() == Arm.LEFT;
			x = rounds(draw, client, mirrored ? main : off, player, x, y);
			x = draw.drawTextWithShadow(client.textRenderer, " | ", x, y, GRAY);
			x = rounds(draw, client, mirrored ? off : main, player, x, y);
		} else x = rounds(draw, client, main, player, x, y);
		if (!player.isInCreativeMode()) draw.drawTextWithShadow(client.textRenderer, " / " + Trigger.spare(player, gun), x, y, GRAY);
	}

	private static int rounds(DrawContext draw, MinecraftClient client, ItemStack stack, ClientPlayerEntity player, int x, int y) {
		int rounds = GunItem.rounds(stack);
		return draw.drawTextWithShadow(client.textRenderer, GunItem.isBottomless(stack) ? "\u221e" : String.valueOf(rounds), x, y, Trigger.hasRound(player, stack) ? WHITE : EMPTY);
	}

	private static void bar(DrawContext draw, int cx, int y, float share, int color) {
		draw.fill(cx - 13, y, cx + 13, y + 3, 0x80000000);
		draw.fill(cx - 12, y + 1, cx - 12 + Math.round(24 * Math.clamp(share, 0, 1)), y + 2, color);
	}

	private static void mark(DrawContext draw, int cx, int cy) {
		int alpha = Math.round(255 * (1 - hitAge / MARK_TICKS)) << 24, color = (hit.headshot() || hit.killed() ? RED : WHITE) & 0xFFFFFF | alpha;
		for (int i = 4; i < (hit.killed() ? 10 : 8); i++) {
			draw.fill(cx - i - 1, cy - i - 1, cx - i, cy - i, color);
			draw.fill(cx + i, cy - i - 1, cx + i + 1, cy - i, color);
			draw.fill(cx - i - 1, cy + i, cx - i, cy + i + 1, color);
			draw.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, color);
		}
	}

	private GunHud() {}
}
