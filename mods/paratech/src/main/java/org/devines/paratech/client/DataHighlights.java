package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.devines.packcore.PackCore;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.thaumaturgy.OrangeMote;
import org.devines.paratech.world.GatewayResidue;
import org.devines.paratech.world.ObeliskBlock;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** While a data tool is in hand, outlines the data sources around the player: green if it lacks their data, gray if it has it. */
final class DataHighlights {
	private static final int RANGE = 12, HEIGHT = 7, MAX = 160;

	private record Source(BlockPos pos, AnomalyData data) {}

	private static List<Source> sources = List.of();
	private static ItemStack tool = ItemStack.EMPTY;

	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(DataHighlights::tick);
		WorldRenderEvents.AFTER_ENTITIES.register(DataHighlights::render);
	}

	private static void tick(MinecraftClient client) {
		tool = client.player == null ? ItemStack.EMPTY
			: client.player.getMainHandStack().getItem() instanceof DataToolItem ? client.player.getMainHandStack()
			: client.player.getOffHandStack().getItem() instanceof DataToolItem ? client.player.getOffHandStack() : ItemStack.EMPTY;
		if (tool.isEmpty()) { sources = List.of(); return; }
		if (client.world == null || client.player.age % 10 != 0) return;
		List<Source> found = new ArrayList<>();
		BlockPos at = client.player.getBlockPos();
		for (BlockPos p : BlockPos.iterate(at.add(-RANGE, -HEIGHT, -RANGE), at.add(RANGE, HEIGHT, RANGE))) {
			AnomalyData d = AnomalyData.of(client.world.getBlockState(p));
			if (d != null && !(ObeliskBlock.unnoticed && ObeliskBlock.is(client.world.getBlockState(p)))) found.add(new Source(p.toImmutable(), d));
		}
		found.sort(Comparator.comparingDouble(s -> s.pos.getSquaredDistance(at)));
		sources = found.size() > MAX ? List.copyOf(found.subList(0, MAX)) : found;
		if (!sources.isEmpty()) PackCore.signal("paratech:highlighted");
	}

	/** Monsters only once they can be recorded; what a gateway or a blast left is found like any other anomaly, from further off. */
	private static boolean shown(Entity e) {
		ClientPlayerEntity player = MinecraftClient.getInstance().player;
		return player != null && (e instanceof GatewayResidue || e instanceof OrangeMote ? player.getBoundingBox().expand(RANGE, HEIGHT, RANGE).intersects(e.getBoundingBox()) : DataToolItem.inRange(player, e));
	}

	private static void outline(MatrixStack matrices, VertexConsumer lines, Box box, AnomalyData data) {
		boolean have = DataToolItem.has(tool, data);
		VertexRendering.drawBox(matrices, lines, box, have ? 0.6f : 0.2f, have ? 0.6f : 1f, have ? 0.6f : 0.35f, 1f);
	}

	private static void render(WorldRenderContext context) {
		MatrixStack matrices = context.matrixStack();
		if (tool.isEmpty() || matrices == null || context.consumers() == null) return;
		Vec3d eye = context.camera().getPos();
		VertexConsumer lines = context.consumers().getBuffer(RenderLayer.getLines());
		matrices.push();
		matrices.translate(-eye.x, -eye.y, -eye.z);
		for (Source s : sources) outline(matrices, lines, new Box(s.pos).expand(0.004), s.data);
		float delta = context.tickCounter().getTickDelta(false);
		for (Entity e : context.world().getEntities()) {
			AnomalyData d = shown(e) ? AnomalyData.of(e) : null;
			if (d != null) outline(matrices, lines, e.getBoundingBox().offset(e.getLerpedPos(delta).subtract(e.getPos())), d);
		}
		matrices.pop();
	}
}
