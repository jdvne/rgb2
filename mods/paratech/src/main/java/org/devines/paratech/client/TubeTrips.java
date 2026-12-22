package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.tube.TubeShow;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.List;

/** Draws items gliding through see-through tubes. */
final class TubeTrips {
	/** Ticks an item takes from one block to the next. */
	private static final float TICKS_PER_BLOCK = 3;
	private static final int MAX = 512;
	private static final double RANGE = 48 * 48;

	private record Moving(ItemStack stack, List<BlockPos> path, long start) {}

	private static final ArrayDeque<Moving> MOVING = new ArrayDeque<>();
	private static ClientWorld world;

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(TubeShow.Trip.ID, (trip, context) -> {
			ClientWorld now = context.client().world;
			if (now == null) return;
			if (now != world) { MOVING.clear(); world = now; }
			if (MOVING.size() >= MAX) MOVING.removeFirst();
			MOVING.addLast(new Moving(trip.stack(), trip.path(), now.getTime() + trip.delay()));
			PackCore.signal("paratech:tube_trip");
		});
		WorldRenderEvents.AFTER_ENTITIES.register(TubeTrips::render);
	}

	private static void render(WorldRenderContext context) {
		MatrixStack matrices = context.matrixStack();
		if (MOVING.isEmpty() || matrices == null || context.consumers() == null) return;
		if (context.world() != world) { MOVING.clear(); return; }
		Vec3d eye = context.camera().getPos();
		float now = context.tickCounter().getTickDelta(false);
		for (Iterator<Moving> i = MOVING.iterator(); i.hasNext(); ) {
			Moving m = i.next();
			float ticks = world.getTime() - m.start + now, at = 0.5f + ticks / TICKS_PER_BLOCK; // from the first container's side
			if (at >= m.path.size() - 1.5f) { i.remove(); continue; }
			if (ticks < 0) continue;
			BlockPos in = m.path.get(Math.round(at));
			if (!world.getBlockState(in).isOf(ModBlocks.ITEM_TUBE)) continue; // hidden by an opaque tube, or the tube is gone
			int leg = (int) at;
			Vec3d p = Vec3d.ofCenter(m.path.get(leg)).lerp(Vec3d.ofCenter(m.path.get(leg + 1)), at - leg);
			if (p.squaredDistanceTo(eye) > RANGE) continue;
			matrices.push();
			matrices.translate(p.x - eye.x, p.y - eye.y, p.z - eye.z);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(ticks * 6 % 360));
			matrices.scale(0.3f, 0.3f, 0.3f);
			MinecraftClient.getInstance().getItemRenderer().renderItem(m.stack, ModelTransformationMode.FIXED, WorldRenderer.getLightmapCoordinates(world, in),
				OverlayTexture.DEFAULT_UV, matrices, context.consumers(), world, 0);
			matrices.pop();
		}
	}

	private TubeTrips() {}
}
