package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModComponents;
import org.devines.paratech.bridge.BridgeKind;
import org.devines.paratech.bridge.BridgeTrails;
import org.devines.paratech.bridge.LinkingToolItem;
import org.joml.Matrix4f;

import java.util.List;

/**
 * While a Linking Tool is in hand, a glowing ribbon runs between linked bridges, with beads gliding both ways along it: blue for items,
 * orange for power. From a bridge clicked but not linked yet, a fainter one runs to the player. Only the part near the player is drawn.
 */
final class BridgeTrailView {
	private static final int ITEM = 0x55C8FF, POWER = 0xFFA030;
	/** Blocks: the longest straight piece, between beads, a bead's half length, and how far a bead goes in a tick. */
	private static final double PIECE = 4, BEADS = 5, BEAD = 0.3, SPEED = 0.15;

	private static List<BridgeTrails.Trail> trails = List.of();
	private static ClientWorld world;

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(BridgeTrails.Trails.ID, (sent, context) -> {
			world = context.client().world;
			trails = sent.trails();
			if (!trails.isEmpty()) PackCore.signal("paratech:bridge_trail");
		});
		WorldRenderEvents.AFTER_ENTITIES.register(BridgeTrailView::render);
	}

	private static void render(WorldRenderContext context) {
		ClientPlayerEntity player = MinecraftClient.getInstance().player;
		MatrixStack matrices = context.matrixStack();
		if (player == null || matrices == null || context.consumers() == null || !BridgeTrails.holdsTool(player)) return;
		Vec3d eye = context.camera().getPos();
		float delta = context.tickCounter().getTickDelta(false);
		double time = context.world().getTime() % 24_000 + delta;
		VertexConsumer quads = context.consumers().getBuffer(RenderLayer.getDebugQuads());
		Matrix4f at = matrices.peek().getPositionMatrix();
		if (context.world() == world) for (BridgeTrails.Trail t : trails) trail(quads, at, eye, t.a().toCenterPos(), t.b().toCenterPos(), t.kind(), 150, time);
		for (var stack : new net.minecraft.item.ItemStack[]{player.getMainHandStack(), player.getOffHandStack()}) {
			LinkingToolItem.First first = stack.get(ModComponents.LINK);
			if (first != null && first.at().dimension() == context.world().getRegistryKey()) trail(quads, at, eye, first.at().pos().toCenterPos(), player.getLerpedPos(delta).add(0, 0.9, 0), first.kind(), 70, time);
		}
	}

	private static void trail(VertexConsumer quads, Matrix4f at, Vec3d eye, Vec3d a, Vec3d b, BridgeKind kind, int alpha, double time) {
		double[] part = BridgeTrails.clip(a, b, eye, BridgeTrails.RANGE);
		if (part == null) return;
		int color = kind == BridgeKind.ITEM ? ITEM : POWER;
		double length = a.distanceTo(b), from = part[0] * length, to = part[1] * length;
		Vec3d way = b.subtract(a).multiply(1 / length);
		for (double d = from; d < to; d += PIECE) ribbon(quads, at, eye, a, way, d, Math.min(to, d + PIECE), 0.03, color, alpha);
		double moved = time * SPEED % BEADS;
		for (double d = Math.ceil((from - moved) / BEADS) * BEADS + moved; d < to; d += BEADS) ribbon(quads, at, eye, a, way, Math.max(from, d - BEAD), Math.min(to, d + BEAD), 0.07, color, 255);
		for (double d = Math.ceil((from + moved) / BEADS) * BEADS - moved; d < to; d += BEADS) ribbon(quads, at, eye, a, way, Math.max(from, d - BEAD), Math.min(to, d + BEAD), 0.07, color, 255);
	}

	/** A strip that faces the camera, wider the farther off it is, so that it never gets thinner than a pixel or two. */
	private static void ribbon(VertexConsumer quads, Matrix4f at, Vec3d eye, Vec3d start, Vec3d way, double from, double to, double half, int color, int alpha) {
		double nearer = alpha == 255 ? 0.997 : 1; // the beads just in front of the ribbon
		Vec3d p = start.add(way.multiply(from)).subtract(eye).multiply(nearer), q = start.add(way.multiply(to)).subtract(eye).multiply(nearer);
		Vec3d s = side(p, way, half), t = side(q, way, half);
		point(quads, at, p.add(s), color, alpha);
		point(quads, at, p.subtract(s), color, alpha);
		point(quads, at, q.subtract(t), color, alpha);
		point(quads, at, q.add(t), color, alpha);
	}

	private static Vec3d side(Vec3d p, Vec3d way, double half) { return way.crossProduct(p).normalize().multiply(half * Math.max(1, p.length() / 12)); }

	private static void point(VertexConsumer quads, Matrix4f at, Vec3d p, int color, int alpha) {
		quads.vertex(at, (float) p.x, (float) p.y, (float) p.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha);
	}

	private BridgeTrailView() {}
}
