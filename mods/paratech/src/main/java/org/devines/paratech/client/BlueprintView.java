package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.machine.Blueprints;
import org.devines.paratech.machine.ProcessingExperiment2Block;
import org.devines.paratech.machine.ProcessingStructure;

/** Phantom blocks where the structure around a Processing Experiment 2 still lacks one, and a red outline round each block that doesn't belong. */
final class BlueprintView {
	private static final int ALPHA = 150;
	private static final float SIZE = 0.8f;
	private static final double RANGE = 48;

	private static Blueprints.Blueprint shown;
	private static RegistryKey<World> dimension;

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Blueprints.Blueprint.ID, (sent, context) -> {
			shown = sent.show() ? sent : null;
			dimension = context.client().world == null ? null : context.client().world.getRegistryKey();
			PackCore.signal(sent.show() ? "paratech:blueprint" : "paratech:blueprint_gone");
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> shown = null);
		WorldRenderEvents.AFTER_ENTITIES.register(BlueprintView::render);
	}

	private static void render(WorldRenderContext context) {
		MatrixStack matrices = context.matrixStack();
		if (shown == null || matrices == null || context.consumers() == null || context.world().getRegistryKey() != dimension) return;
		Vec3d eye = context.camera().getPos();
		BlockState heart = context.world().getBlockState(shown.pos());
		if (!shown.pos().isWithinDistance(eye, RANGE) || !heart.isOf(ModBlocks.PROCESSING_EXPERIMENT_2) || heart.get(ProcessingExperiment2Block.STAGE) != ProcessingExperiment2Block.Stage.LOOSE) return;
		var blocks = MinecraftClient.getInstance().getBlockRenderManager();
		for (ProcessingStructure.Spot spot : ProcessingStructure.spots(shown.door())) {
			BlockPos at = shown.pos().add(spot.offset());
			BlockState there = context.world().getBlockState(at);
			if (spot.part().fits(there)) continue;
			matrices.push();
			matrices.translate(at.getX() - eye.x, at.getY() - eye.y, at.getZ() - eye.z);
			if (there.isReplaceable()) {
				matrices.translate(0.5, 0.5, 0.5);
				matrices.scale(SIZE, SIZE, SIZE);
				matrices.translate(-0.5, -0.5, -0.5);
				VertexConsumer ghost = new Ghost(context.consumers().getBuffer(TexturedRenderLayers.getItemEntityTranslucentCull()));
				blocks.renderBlockAsEntity(ProcessingStructure.example(spot.part(), shown.door()), matrices, layer -> ghost, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
			} else VertexRendering.drawBox(matrices, context.consumers().getBuffer(RenderLayer.getLines()), new Box(0, 0, 0, 1, 1, 1).expand(0.005), 1f, 0.2f, 0.2f, 1f);
			matrices.pop();
		}
	}

	/** Makes whatever is drawn through it half see-through, and a little blue. */
	private record Ghost(VertexConsumer to) implements VertexConsumer {
		@Override public VertexConsumer vertex(float x, float y, float z) { to.vertex(x, y, z); return this; }
		@Override public VertexConsumer color(int r, int g, int b, int a) { to.color(r * 3 / 4, g * 9 / 10, b, a * ALPHA / 255); return this; }
		@Override public VertexConsumer texture(float u, float v) { to.texture(u, v); return this; }
		@Override public VertexConsumer overlay(int u, int v) { to.overlay(u, v); return this; }
		@Override public VertexConsumer light(int u, int v) { to.light(u, v); return this; }
		@Override public VertexConsumer normal(float x, float y, float z) { to.normal(x, y, z); return this; }
	}

	private BlueprintView() {}
}
