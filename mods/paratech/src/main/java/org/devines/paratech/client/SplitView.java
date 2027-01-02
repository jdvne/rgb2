package org.devines.paratech.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.util.ObjectAllocator;
import net.minecraft.util.Identifier;
import org.devines.paratech.Paratech;
import org.devines.paratech.memetic.Cognitohazard;
import org.devines.paratech.memetic.Cognitohazards;
import org.devines.paratech.memetic.SplitVision;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;

/**
 * Draws the Split Vision cognitohazard; the geometry is {@link SplitVision}. The world is drawn once a frame, as always, only with a wider projection,
 * and before the hand and the HUD come on top, a post effect bends that picture into what each eye sees. With an Iris shader pack on, or if the effect
 * can't be loaded, the view stays as it is but for a dark strip down the middle: a shader pack draws the hand into the picture, and some can't take a view this wide.
 */
public final class SplitView {
	private static final Identifier EFFECT = Paratech.id("split_vision");
	/** The strip's half width, as a share of the screen's. */
	private static final float STRIP = 0.04f;
	/** The sine of the furthest the head tilts: 10 degrees. */
	private static final double TILT = 0.174;
	private static final BooleanSupplier SHADER_PACK = shaderPack();

	/** Ticks the eyes have been turning, 0 to {@link SplitVision#EASE}, now and a tick ago. */
	private static int turned, lastTurned;
	private static long ticks;
	/** What this frame is drawn with; null for an ordinary one. */
	@Nullable private static SplitVision.View view;
	@Nullable private static PostEffectProcessor effect;
	/** How dark the strip is in this frame, 0 to 1: only where there is no view. */
	private static float strip;
	private static boolean wasWide;

	static void register() { ClientTickEvents.END_CLIENT_TICK.register(SplitView::tick); }

	private static void tick(MinecraftClient client) {
		if (client.player == null) { turned = lastTurned = 0; return; }
		if (client.isPaused()) return;
		boolean has = Cognitohazards.has(client.player, Cognitohazard.SPLIT_VISION);
		if (turned == 0) ticks = 0;
		ticks++;
		lastTurned = turned;
		turned = Math.clamp(turned + (has ? 1 : -1), 0, SplitVision.EASE);
		if (motion(client) == 0) turned = lastTurned = has ? SplitVision.EASE : 0; // nothing moves, so there is no turning to see either
	}

	private static double motion(MinecraftClient client) { return client.options.getDistortionEffectScale().getValue(); }

	// ---- the world: called from GameRendererMixin -----------------------------------------------------------------------

	/** The projection for this frame, which everything until the next one goes by. */
	public static Matrix4f begin(MinecraftClient client, Matrix4f ordinary, float fov, float delta) {
		view = null;
		strip = 0;
		// not for a panorama, nor for a part of a picture, whose middle isn't the view's
		if (client.player != null && turned + lastTurned > 0 && client.getCameraEntity() == client.player && client.options.getPerspective().isFirstPerson() && !client.gameRenderer.isRenderingPanorama() && ordinary.m20() == 0 && ordinary.m21() == 0) {
			double split = SplitVision.smooth((lastTurned + (turned - lastTurned) * delta) / SplitVision.EASE) * SplitVision.twoEyes(fov / client.options.getFov().getValue());
			effect = split > 0 && !SHADER_PACK.getAsBoolean() ? client.getShaderLoader().loadPostEffect(EFFECT, DefaultFramebufferSet.MAIN_ONLY) : null;
			if (effect != null) view = look(client, ordinary, split, delta); else strip = (float) split;
		}
		if (wasWide != (view != null)) {
			wasWide = !wasWide;
			client.worldRenderer.scheduleTerrainUpdate(); // vanilla picks the chunks to draw again only once the camera moves
		}
		return view == null ? ordinary : widened(ordinary, view.wide(), view.high());
	}

	private static SplitVision.View look(MinecraftClient client, Matrix4f ordinary, double split, float delta) {
		return SplitVision.view(1 / ordinary.m00(), 1 / ordinary.m11(), split, motion(client), (ticks - 1 + delta) / 20, client.player.getUuid().getLeastSignificantBits());
	}

	/** The projection for choosing what is in view: as wide as it gets, from the first frame on, and with room for a head that tilts (walking, or Gunner's leaning), which this one isn't told of. */
	public static Matrix4f frustum(MinecraftClient client, Matrix4f ordinary) {
		if (view == null) return ordinary;
		SplitVision.View widest = look(client, ordinary, 1, 0);
		double wide = Math.max(1 / ordinary.m00(), Math.max(view.wide(), widest.wide())), high = Math.max(1 / ordinary.m11(), Math.max(view.high(), widest.high()));
		return widened(ordinary, wide + high * TILT, high + wide * TILT);
	}

	private static Matrix4f widened(Matrix4f projection, double wide, double high) { return new Matrix4f(projection).m00((float) (1 / wide)).m11((float) (1 / high)); }

	/** The world is drawn and the hand isn't yet. */
	public static void bend(MinecraftClient client, ObjectAllocator pool) {
		if (view == null || effect == null) return;
		client.worldRenderer.drawEntityOutlinesFramebuffer(); // glowing outlines belong to the world
		effect.setUniforms("Inner", (float) view.inner());
		effect.setUniforms("Outer", (float) view.outer());
		effect.setUniforms("Rise", (float) view.rise());
		effect.setUniforms("Wide", (float) view.wide());
		effect.setUniforms("High", (float) view.high());
		effect.setUniforms("LeftYaw", (float) view.left().yaw());
		effect.setUniforms("LeftPitch", (float) view.left().pitch());
		effect.setUniforms("RightYaw", (float) view.right().yaw());
		effect.setUniforms("RightPitch", (float) view.right().pitch());
		effect.setUniforms("Split", (float) view.split());
		RenderSystem.disableBlend();
		RenderSystem.disableDepthTest();
		RenderSystem.resetTextureMatrix();
		effect.render(client.getFramebuffer(), pool);
		client.getFramebuffer().beginWrite(true);
		RenderSystem.enableDepthTest();
	}

	/** Whether the glowing outlines are in the picture already. */
	public static boolean outlined() { return view != null; }

	// ---- the HUD: called from InGameHudMixin ------------------------------------------------------------------------------

	/** In place of the two eyes: a dark strip between them, under the HUD. */
	public static void strip(DrawContext ctx) {
		if (strip <= 0) return;
		int width = ctx.getScaledWindowWidth(), half = Math.max(2, Math.round(width * STRIP));
		for (int x = -half; x < half; x++) {
			float dark = strip * (float) SplitVision.smooth(1.5 * (1 - Math.abs(x + 0.5) / half));
			ctx.fill(width / 2 + x, 0, width / 2 + x + 1, ctx.getScaledWindowHeight(), Math.round(255 * dark) << 24);
		}
	}

	/** A crosshair for each eye, where it sees what you truly look at, and none for one that doesn't. */
	public static void crosshairs(DrawContext ctx, Runnable crosshair) {
		if (view == null) { crosshair.run(); return; }
		int width = ctx.getScaledWindowWidth(), height = ctx.getScaledWindowHeight();
		for (boolean right : new boolean[]{false, true}) {
			double[] at = view.aim(right);
			if (at == null) continue;
			ctx.enableScissor(right ? width / 2 : 0, 0, right ? width : width / 2, height);
			ctx.getMatrices().push();
			ctx.getMatrices().translate(at[0] * width / 2, -at[1] * height / 2, 0);
			crosshair.run();
			ctx.getMatrices().pop();
			ctx.disableScissor();
		}
	}

	/** Asks Iris, if it is there, whether a shader pack is on. If it can't be asked, better to think so. */
	private static BooleanSupplier shaderPack() {
		if (!FabricLoader.getInstance().isModLoaded("iris")) return () -> false;
		try {
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			Object iris = api.getMethod("getInstance").invoke(null);
			Method inUse = api.getMethod("isShaderPackInUse");
			return () -> {
				try { return (boolean) inUse.invoke(iris); } catch (ReflectiveOperationException e) { return true; }
			};
		} catch (ReflectiveOperationException | LinkageError e) {
			Paratech.LOGGER.warn("Can't ask Iris about shader packs: Split Vision is drawn plainly", e);
			return () -> true;
		}
	}

	private SplitView() {}
}
