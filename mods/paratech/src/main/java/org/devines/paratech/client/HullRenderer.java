package org.devines.paratech.client;

import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;
import org.devines.paratech.machine.ProcessingExperiment2Block;
import org.devines.paratech.machine.ProcessingExperiment2Block.Stage;
import org.devines.paratech.machine.ProcessingExperiment2BlockEntity;

/**
 * The finished look of the structure round a Processing Experiment 2: a hull three blocks square on each side, drawn just outside the blocks, which are still there.
 * It is open where the trapdoor is and where power comes in from below. Charged, light runs over it. Textures from tools/gen_paratech_textures.py.
 */
final class HullRenderer implements BlockEntityRenderer<ProcessingExperiment2BlockEntity> {
	private static final Identifier SHUT = texture("processing_hull"), OPEN = texture("processing_hull_open"), SHUT_GLOW = texture("processing_hull_glow"), OPEN_GLOW = texture("processing_hull_open_glow");
	/** As in the generator. */
	private static final int FRAMES = 12, FRAME_TICKS = 2;
	/** How far outside the blocks it is, and the light outside that. */
	private static final float OFF = 1 / 64f, GLOW_OFF = 1.5f / 64;

	private static Identifier texture(String name) { return Paratech.id("textures/entity/" + name + ".png"); }

	static void register() { BlockEntityRendererFactories.register(ModBlocks.PROCESSING_EXPERIMENT_2_BE, context -> new HullRenderer()); }

	@Override public boolean rendersOutsideBoundingBox(ProcessingExperiment2BlockEntity be) { return be.formed(); }
	@Override public int getRenderDistance() { return 256; }

	@Override
	public void render(ProcessingExperiment2BlockEntity be, float delta, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		World world = be.getWorld();
		if (world == null || !be.formed()) return;
		boolean charged = be.getCachedState().get(ProcessingExperiment2Block.STAGE) == Stage.CHARGED;
		Direction door = be.getCachedState().get(ProcessingExperiment2Block.DOOR);
		int frame = (int) (world.getTime() / FRAME_TICKS % FRAMES);
		for (Direction side : Direction.values()) {
			boolean open = side == door || side == Direction.DOWN;
			face(world, be.getPos().up(), side, open, matrices.peek(), consumers.getBuffer(RenderLayer.getEntityCutout(open ? OPEN : SHUT)), OFF, 0, 1, -1);
			if (charged) face(world, be.getPos().up(), side, open, matrices.peek(), consumers.getBuffer(RenderLayer.getEntityTranslucentEmissive(open ? OPEN_GLOW : SHUT_GLOW)), GLOW_OFF, frame, FRAMES, LightmapTextureManager.MAX_LIGHT_COORDINATE);
		}
	}

	/** One side, in nine parts, so that each is lit by what is in front of it; those behind another block are left out. */
	private static void face(World world, BlockPos middle, Direction side, boolean open, MatrixStack.Entry at, VertexConsumer to, float off, int frame, int frames, int glow) {
		Direction right = side.getAxis().isHorizontal() ? side.rotateYCounterclockwise() : Direction.EAST, up = side.getAxis().isHorizontal() ? Direction.UP : side == Direction.UP ? Direction.NORTH : Direction.SOUTH;
		int[] lights = new int[9];
		for (int i = 0; i < 9; i++) {
			BlockPos front = middle.offset(side, 2).offset(right, i % 3 - 1).offset(up, 1 - i / 3);
			lights[i] = world.getBlockState(front).isOpaqueFullCube() ? -1 : WorldRenderer.getLightmapCoordinates(world, front);
		}
		for (int i = 0; i < 9; i++) {
			if (lights[i] == -1 || open && i == 4) continue;
			int col = i % 3, row = i / 3;
			for (int[] c : new int[][]{{0, 0}, {0, 1}, {1, 1}, {1, 0}}) {
				int a = col + c[0], b = row + c[1];
				float s = (1.5f + off) / 1.5f, x = (a - 1.5f) * s, y = (1.5f - b) * s, z = 1.5f + off;
				to.vertex(at, 0.5f + right.getOffsetX() * x + up.getOffsetX() * y + side.getOffsetX() * z, 1.5f + right.getOffsetY() * x + up.getOffsetY() * y + side.getOffsetY() * z, 0.5f + right.getOffsetZ() * x + up.getOffsetZ() * y + side.getOffsetZ() * z)
					.color(255, 255, 255, 255).texture(a / 3f, (frame + b / 3f) / frames).overlay(OverlayTexture.DEFAULT_UV).light(glow == -1 ? light(lights, a, b) : glow).normal(at, side.getOffsetX(), side.getOffsetY(), side.getOffsetZ());
			}
		}
	}

	/** The light at a corner: the average of the up to four places that meet there. */
	private static int light(int[] lights, int a, int b) {
		int block = 0, sky = 0, n = 0;
		for (int row = Math.max(0, b - 1); row <= Math.min(2, b); row++) for (int col = Math.max(0, a - 1); col <= Math.min(2, a); col++) {
			int l = lights[3 * row + col];
			if (l == -1) continue;
			block += l & 0xFFFF;
			sky += l >> 16 & 0xFFFF;
			n++;
		}
		return n == 0 ? 0 : block / n | sky / n << 16;
	}
}
