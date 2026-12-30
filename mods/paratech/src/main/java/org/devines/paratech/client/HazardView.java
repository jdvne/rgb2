package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.render.Fog;
import net.minecraft.client.render.FogShape;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.devines.paratech.memetic.Cognitohazard;
import org.devines.paratech.memetic.Cognitohazards;
import org.joml.Vector4f;

import java.util.Set;

/** What a player with cognitohazards sees: which ones, as icons at the top right under the status effects (with names in the inventory), the fog of Blindness, and the Blind Spot. */
public final class HazardView {
	private static final int BOX = 22, TOP = 54;
	/** Stands for a Cognitohazard Blocker at work, first in the row. */
	private static final Identifier BLOCKER = Paratech.id("textures/gui/cognitohazard_blocker.png");
	private static final Identifier SPOT = Paratech.id("textures/gui/blind_spot_overlay.png");

	static void register() {
		HudRenderCallback.EVENT.register((ctx, counter) -> {
			MinecraftClient client = MinecraftClient.getInstance();
			if (client.player != null && client.options.getPerspective().isFirstPerson() && Cognitohazards.has(client.player, Cognitohazard.BLIND_SPOT)) spot(ctx);
			if (client.player != null && !inventory(client.currentScreen)) icons(ctx, Cognitohazards.of(client.player), Cognitohazards.blocked(client.player));
		});
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (inventory(screen)) ScreenEvents.afterRender(screen).register((s, ctx, mouseX, mouseY, delta) -> { if (client.player != null) names(client, ctx, Cognitohazards.of(client.player), Cognitohazards.blocked(client.player)); });
		});
	}

	/** Over the middle of the screen, crosshair and all, and with the rest of the HUD hidden too. In first person only: from outside there is no eye to be blind. */
	private static void spot(DrawContext ctx) {
		int size = Math.round(2 * Tuning.HAZARD_SPOT * ctx.getScaledWindowHeight());
		ctx.getMatrices().push();
		ctx.getMatrices().translate(0, 0, 1_000); // the HUD's layers are 200 apart, the crosshair's among them
		ctx.drawTexture(RenderLayer::getGuiTextured, SPOT, (ctx.getScaledWindowWidth() - size) / 2, (ctx.getScaledWindowHeight() - size) / 2, 0, 0, size, size, size, size);
		ctx.getMatrices().pop();
	}

	private static boolean inventory(Object screen) { return screen instanceof InventoryScreen || screen instanceof CreativeInventoryScreen; }

	private static void icon(DrawContext ctx, Identifier picture, int x, int y) {
		ctx.fill(x, y, x + BOX, y + BOX, 0xFF8A8A8A);
		ctx.fill(x + 1, y + 1, x + BOX - 1, y + BOX - 1, 0xFF1C1C1E);
		ctx.drawTexture(RenderLayer::getGuiTextured, picture, x + 3, y + 3, 0, 0, 16, 16, 16, 16);
	}

	private static void icons(DrawContext ctx, Set<Cognitohazard> hazards, boolean blocked) {
		int x = ctx.getScaledWindowWidth() - 1;
		if (blocked) icon(ctx, BLOCKER, x -= BOX + 1, TOP);
		for (Cognitohazard h : hazards) icon(ctx, h.icon(), x -= BOX + 1, TOP);
	}

	/** Down the left edge, clear of the panel and of vanilla's list of effects on its right. */
	private static void names(MinecraftClient client, DrawContext ctx, Set<Cognitohazard> hazards, boolean blocked) {
		int y = 4;
		if (blocked) { name(client, ctx, BLOCKER, Text.translatable("item.paratech.cognitohazard_blocker"), y); y += BOX + 2; }
		for (Cognitohazard h : hazards) { name(client, ctx, h.icon(), h.text(), y); y += BOX + 2; }
	}

	private static void name(MinecraftClient client, DrawContext ctx, Identifier picture, MutableText text, int y) {
		icon(ctx, picture, 4, y);
		ctx.drawTextWithShadow(client.textRenderer, text.formatted(Formatting.GRAY), 4 + BOX + 4, y + 7, 0xFFFFFFFF);
	}

	// ---- blindness: called from the mixins ----------------------------------------------------------------------------

	public static boolean blind(Entity viewer) { return viewer instanceof LivingEntity living && Cognitohazards.has(living, Cognitohazard.BLINDNESS); }

	/** Vanilla's Blindness, but further out. Never thinner than the fog already there: lava, water, or the real effect. */
	public static Fog fog(Fog fog, boolean sky) {
		if (fog == Fog.DUMMY) return fog;
		float end = sky ? Tuning.HAZARD_SIGHT * 0.8f : Tuning.HAZARD_SIGHT;
		if (fog.end() <= end) return fog;
		return new Fog(sky ? 0 : Tuning.HAZARD_SIGHT * 0.25f, end, FogShape.SPHERE, fog.red(), fog.green(), fog.blue(), fog.alpha());
	}

	public static Vector4f color(Vector4f color) { return new Vector4f(color.x * Tuning.HAZARD_FOG_LIGHT, color.y * Tuning.HAZARD_FOG_LIGHT, color.z * Tuning.HAZARD_FOG_LIGHT, color.w); }

	private HazardView() {}
}
