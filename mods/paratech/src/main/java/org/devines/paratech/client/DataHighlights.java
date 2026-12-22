package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.devines.packcore.PackCore;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.data.DataToolItem;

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
			if (d != null) found.add(new Source(p.toImmutable(), d));
		}
		found.sort(Comparator.comparingDouble(s -> s.pos.getSquaredDistance(at)));
		sources = found.size() > MAX ? List.copyOf(found.subList(0, MAX)) : found;
		if (!sources.isEmpty()) PackCore.signal("paratech:highlighted");
	}

	private static void render(WorldRenderContext context) {
		MatrixStack matrices = context.matrixStack();
		if (sources.isEmpty() || matrices == null || context.consumers() == null) return;
		Vec3d eye = context.camera().getPos();
		VertexConsumer lines = context.consumers().getBuffer(RenderLayer.getLines());
		matrices.push();
		matrices.translate(-eye.x, -eye.y, -eye.z);
		for (Source s : sources) {
			boolean have = DataToolItem.has(tool, s.data);
			VertexRendering.drawBox(matrices, lines, new Box(s.pos).expand(0.004), have ? 0.6f : 0.2f, have ? 0.6f : 1f, have ? 0.6f : 0.35f, 1f);
		}
		matrices.pop();
	}
}
