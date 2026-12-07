package org.devines.briars.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.color.world.BiomeColors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.biome.FoliageColors;
import org.devines.briars.Briars;
import org.devines.briars.KudzuBed;
import org.devines.packcore.PackCore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The kudzu bed, as you see it: while your eyes close, kudzu grows in over your face from every edge of the screen
 * (rustling closer, a heartbeat speeding up, the view and the kudzu darkening), then lunges over the last of your view and everything goes dark. The server
 * kills you a moment later. It is the kudzu you see in the world, up close: the cover ({@code block/kudzu}) and the
 * leaves ({@code block/kudzu_leaf}), tinted with the foliage color where you lie, each piece a third of the screen or
 * more. {@link #grow} lays the pieces out once per scare, each opening when the growth from the edges reaches it.
 */
public final class ConsumeOverlay {
	private ConsumeOverlay() {}

	private static final Identifier COVER = Identifier.of(Briars.MOD_ID, "textures/block/kudzu.png");
	private static final Identifier LEAF = Identifier.of(Briars.MOD_ID, "textures/block/kudzu_leaf.png");
	/** Fractions of the whole time: the creep until the lunge, the lunge until the dark, then black until you die. */
	private static final float LUNGE_AT = 0.82f, DARK_AT = 0.93f;
	/** How far in from the edges (0 at an edge, 1 in the middle) the kudzu has grown when it lunges. */
	private static final float FRONT_AT_LUNGE = 0.72f;
	/** How long a piece takes to spring open (fraction of the time). */
	private static final float OPENING = 0.06f;
	private static final int DARK = 0x060C04;
	/** Shades (multiplied into the foliage color): deeper pieces darker, as if further from the light. */
	private static final float[] SHADES = {1f, 0.86f, 0.74f, 0.62f};

	/** A piece: cover or leaf, where (fractions of the screen), turned how far, how big (fraction of the screen's height), when it opens. */
	private record Piece(boolean leaf, float x, float y, float angle, float size, float born, float shade) {}

	private static final List<Piece> PIECES = new ArrayList<>();
	private static int total, age = -1, tint = FoliageColors.DEFAULT;
	private static int nextRustle, nextBeat;
	private static final Random RANDOM = Random.create();

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(KudzuBed.Consume.ID, (payload, context) -> context.client().execute(() -> start(payload.ticks())));
		ClientTickEvents.END_CLIENT_TICK.register(ConsumeOverlay::tick);
		HudRenderCallback.EVENT.register((context, counter) -> render(context, counter.getTickDelta(false)));
	}

	private static void start(int ticks) {
		if (ticks <= 0) { age = -1; return; }
		MinecraftClient client = MinecraftClient.getInstance();
		tint = client.world != null && client.player != null ? BiomeColors.getFoliageColor(client.world, client.player.getBlockPos()) : FoliageColors.DEFAULT;
		total = ticks;
		age = 0;
		nextRustle = 0;
		nextBeat = 6;
		grow();
		PackCore.signal("briars:consumed");
	}

	/** When the growth from the edges reaches {@code reach} (0 at an edge, 1 in the middle): slow, then faster. */
	private static float bornAt(float reach, Random r) {
		return reach < FRONT_AT_LUNGE ? LUNGE_AT * (float) Math.pow(Math.max(0, reach) / FRONT_AT_LUNGE, 1 / 1.5)
			: LUNGE_AT + r.nextFloat() * (DARK_AT - LUNGE_AT) * 0.5f;
	}

	/** Lays out this scare's pieces: a layer of cover, leaves over it, and a few huge leaves for the lunge. */
	private static void grow() {
		PIECES.clear();
		Random r = Random.create();
		for (int i = 0; i < 110; i++) { // cover: the mat of vines itself, big tiles of it
			float x = r.nextFloat() * 1.1f - 0.05f, y = r.nextFloat() * 1.1f - 0.05f;
			float reach = edgeDistance(x, y) + (float) r.nextGaussian() * 0.05f;
			PIECES.add(new Piece(false, x, y, r.nextInt(4) * MathHelper.HALF_PI + (r.nextFloat() - 0.5f) * 0.5f,
				0.42f + r.nextFloat() * 0.2f, bornAt(reach, r), SHADES[1 + r.nextInt(3)]));
		}
		for (int i = 0; i < 150; i++) { // leaves, stalks toward the edge they grew from, reaching in
			float x = r.nextFloat(), y = r.nextFloat();
			float reach = edgeDistance(x, y) + (float) r.nextGaussian() * 0.06f;
			float inward = (float) Math.atan2(0.5 - y, 0.5 - x) + MathHelper.HALF_PI; // the leaf's tip (texture up) toward the middle
			PIECES.add(new Piece(true, x, y, inward + (r.nextFloat() - 0.5f) * 1.4f, 0.34f + r.nextFloat() * 0.22f,
				bornAt(reach, r) + 0.01f, SHADES[r.nextInt(SHADES.length)]));
		}
		for (int i = 0; i < 6; i++) // the lunge: leaves bigger than your face slap over the middle
			PIECES.add(new Piece(true, 0.5f + (r.nextFloat() - 0.5f) * 0.4f, 0.5f + (r.nextFloat() - 0.5f) * 0.4f, r.nextFloat() * MathHelper.TAU,
				1.1f + r.nextFloat() * 0.4f, LUNGE_AT + 0.03f + i * 0.01f, SHADES[r.nextInt(2)]));
		PIECES.sort(Comparator.comparingDouble(Piece::born));
	}

	/** 0 at an edge of the screen, 1 in the middle. */
	private static float edgeDistance(float x, float y) {
		return MathHelper.clamp(Math.min(Math.min(x, 1 - x), Math.min(y, 1 - y)) * 2, 0, 1);
	}

	private static void tick(MinecraftClient client) {
		if (age < 0) return;
		if (client.player == null || age > total + 30 || client.player.isAlive() && !client.player.isSleeping() && age < total) { age = -1; return; }
		age++;
		float t = age / (float) total;
		if (t < LUNGE_AT) {
			if (age >= nextRustle) {
				float near = t / LUNGE_AT;
				play(RANDOM.nextBoolean() ? SoundEvents.BLOCK_VINE_STEP : SoundEvents.BLOCK_AZALEA_LEAVES_STEP, 0.55f + RANDOM.nextFloat() * 0.3f, 0.25f + near * 0.75f);
				if (RANDOM.nextInt(3) == 0) play(SoundEvents.BLOCK_ROOTS_PLACE, 0.5f + RANDOM.nextFloat() * 0.2f, 0.3f + near * 0.6f);
				nextRustle = age + Math.max(2, (int) (11 - near * 9)) + RANDOM.nextInt(3);
			}
			if (age >= nextBeat) {
				play(SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1f, 0.9f);
				nextBeat = age + Math.max(7, (int) (20 - t / LUNGE_AT * 13));
			}
		} else if (age == MathHelper.ceil(total * LUNGE_AT)) {
			play(SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, 0.6f, 1f);
			play(SoundEvents.BLOCK_BIG_DRIPLEAF_TILT_DOWN, 0.5f, 1f);
			play(SoundEvents.BLOCK_ROOTED_DIRT_BREAK, 0.5f, 1f);
		}
	}

	private static void play(SoundEvent sound, float pitch, float volume) {
		MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(sound, pitch, volume));
	}

	private static void render(DrawContext context, float delta) {
		if (age < 0) return;
		int w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight();
		float t = (age + delta) / total;
		// it all darkens as it closes in: the view behind it, and the kudzu itself
		float gloom = MathHelper.clamp(t / DARK_AT, 0, 1);
		context.fill(0, 0, w, h, (int) (gloom * gloom * 170) << 24 | DARK);
		float light = 1 - 0.72f * gloom * (2 - gloom);
		MatrixStack m = context.getMatrices();
		m.push();
		if (t >= LUNGE_AT && t < DARK_AT) { // it lunges: the view shakes
			float shake = 8 * (1 - (t - LUNGE_AT) / (DARK_AT - LUNGE_AT));
			m.translate((RANDOM.nextFloat() - 0.5f) * 2 * shake, (RANDOM.nextFloat() - 0.5f) * 2 * shake, 0);
		}
		for (Piece piece : PIECES) {
			if (piece.born > t) break;
			float open = Math.min(1, (t - piece.born) / OPENING);
			float scale = piece.size * h * (open < 1 ? easeOutBack(open) : 1) / 16f;
			m.push();
			m.translate(piece.x * w, piece.y * h, 0);
			m.multiply(RotationAxis.POSITIVE_Z.rotation(piece.angle + (1 - open) * 0.7f));
			m.scale(scale, scale, 1);
			context.drawTexture(RenderLayer::getGuiTextured, piece.leaf ? LEAF : COVER, -8, -8, 0, 0, 16, 16, 16, 16, shaded(piece.shade * light));
			m.pop();
		}
		m.pop();
		if (t >= DARK_AT) {
			int dark = (int) (Math.min(1, (t - DARK_AT) / 0.05f) * 255);
			context.fill(0, 0, w, h, dark << 24 | DARK);
		}
	}

	/** The foliage tint times a shade, opaque. */
	private static int shaded(float shade) {
		int r = (int) (((tint >> 16) & 255) * shade), g = (int) (((tint >> 8) & 255) * shade), b = (int) ((tint & 255) * shade);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	/** Overshoots a little before settling: pieces spring open. */
	private static float easeOutBack(float x) {
		float c = 1.7f;
		return 1 + (c + 1) * (float) Math.pow(x - 1, 3) + c * (float) Math.pow(x - 1, 2);
	}
}
