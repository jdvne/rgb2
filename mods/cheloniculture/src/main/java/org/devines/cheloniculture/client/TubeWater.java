package org.devines.cheloniculture.client;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.color.world.BiomeColors;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.automation.TubeBlock;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The water inside a filled tube, and a rim where a filled tube meets an unfilled one (the water stops there).
 * <p>
 * Drawn by the block entity renderer rather than the block model: block entities render before the translucent terrain,
 * so the water sits behind the tube's glass instead of being sorted quad by quad against it (which made it flicker).
 * Each joined side gets an arm whose side faces run on into the next tube's; closed sides get a cap. No face is ever
 * drawn between two water arms, so there are no seams.
 */
final class TubeWater {
	private static final Identifier WATER = Identifier.ofVanilla("block/water_still");
	private static final Identifier RIM = Identifier.of(Cheloniculture.MOD_ID, "block/tube_rim");

	static void render(World world, BlockPos pos, BlockState state, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		if (!(state.getBlock() instanceof TubeBlock tube) || !state.get(TubeBlock.FILLED)) return;
		float a = (tube.small ? 4 : 1) / 16f, b = 1 - a, w = 0.35f / 16f;
		float lo = a + w, hi = b - w;
		var atlas = MinecraftClient.getInstance().getSpriteAtlas(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
		Sprite water = atlas.apply(WATER), rim = atlas.apply(RIM);
		int color = 0xCC000000 | (BiomeColors.getWaterColor(world, pos) & 0xFFFFFF);
		VertexConsumer wv = consumers.getBuffer(RenderLayer.getItemEntityTranslucentCull(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE));
		VertexConsumer rv = consumers.getBuffer(RenderLayer.getEntityCutout(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE));
		for (Direction d : Direction.values()) {
			TubeBlock.Link link = state.get(TubeBlock.SIDES.get(d));
			BlockState next = world.getBlockState(pos.offset(d));
			boolean intoWater = link == TubeBlock.Link.FLANGE || link == TubeBlock.Link.TUBE && next.getBlock() instanceof TubeBlock && next.get(TubeBlock.FILLED);
			boolean intoDry = link == TubeBlock.Link.TUBE && !intoWater;
			matrices.push();
			toward(matrices, d);
			Matrix4f m = matrices.peek().getPositionMatrix();
			MatrixStack.Entry e = matrices.peek();
			if (link == TubeBlock.Link.NONE) {
				quad(wv, m, e, water, color, light, Direction.NORTH, lo, lo, lo, hi, hi, lo); // cap on the closed side
			} else {
				// the arm: side walls of water from the middle out to the block face
				quad(wv, m, e, water, color, light, Direction.WEST, lo, lo, 0, lo, hi, lo);
				quad(wv, m, e, water, color, light, Direction.EAST, hi, lo, 0, hi, hi, lo);
				quad(wv, m, e, water, color, light, Direction.DOWN, lo, lo, 0, hi, lo, lo);
				quad(wv, m, e, water, color, light, Direction.UP, lo, hi, 0, hi, hi, lo);
				if (intoDry) {
					quad(wv, m, e, water, color, light, Direction.NORTH, lo, lo, 0.002f, hi, hi, 0.002f); // the water's end
					// a collar standing proud of the tube where the water is held back
					float c0 = a - 0.75f / 16, c1 = b + 0.75f / 16, t = 0.5f / 16, z0 = 0.001f, z1 = 1 / 16f;
					box(rv, m, e, rim, light, c0, c0, z0, c1, a + t, z1);
					box(rv, m, e, rim, light, c0, b - t, z0, c1, c1, z1);
					box(rv, m, e, rim, light, c0, a + t, z0, a + t, b - t, z1);
					box(rv, m, e, rim, light, b - t, a + t, z0, c1, b - t, z1);
				}
			}
			matrices.pop();
		}
	}

	/** Turns the block so that its north side faces {@code d}. */
	private static void toward(MatrixStack matrices, Direction d) {
		matrices.translate(0.5, 0.5, 0.5);
		switch (d) {
			case SOUTH -> matrices.multiply(new org.joml.Quaternionf().rotationY((float) Math.PI));
			case EAST -> matrices.multiply(new org.joml.Quaternionf().rotationY((float) -Math.PI / 2));
			case WEST -> matrices.multiply(new org.joml.Quaternionf().rotationY((float) Math.PI / 2));
			case UP -> matrices.multiply(new org.joml.Quaternionf().rotationX((float) Math.PI / 2));
			case DOWN -> matrices.multiply(new org.joml.Quaternionf().rotationX((float) -Math.PI / 2));
			default -> {}
		}
		matrices.translate(-0.5, -0.5, -0.5);
	}

	private static void box(VertexConsumer v, Matrix4f m, MatrixStack.Entry e, Sprite s, int light, float x0, float y0, float z0, float x1, float y1, float z1) {
		for (Direction f : Direction.values()) {
			float fx0 = f == Direction.EAST ? x1 : x0, fx1 = f == Direction.WEST ? x0 : x1;
			float fy0 = f == Direction.UP ? y1 : y0, fy1 = f == Direction.DOWN ? y0 : y1;
			float fz0 = f == Direction.SOUTH ? z1 : z0, fz1 = f == Direction.NORTH ? z0 : z1;
			quad(v, m, e, s, 0xFFFFFFFF, light, f, fx0, fy0, fz0, fx1, fy1, fz1);
		}
	}

	/** One face of the axis-aligned rectangle (it is flat along {@code facing}'s axis), wound to face {@code facing}. */
	private static void quad(VertexConsumer v, Matrix4f m, MatrixStack.Entry e, Sprite s, int color, int light, Direction facing,
			float x0, float y0, float z0, float x1, float y1, float z1) {
		Vector3f[] c;
		switch (facing.getAxis()) {
			case X -> c = new Vector3f[] {new Vector3f(x0, y0, z0), new Vector3f(x0, y0, z1), new Vector3f(x0, y1, z1), new Vector3f(x0, y1, z0)};
			case Y -> c = new Vector3f[] {new Vector3f(x0, y0, z0), new Vector3f(x1, y0, z0), new Vector3f(x1, y0, z1), new Vector3f(x0, y0, z1)};
			default -> c = new Vector3f[] {new Vector3f(x0, y0, z0), new Vector3f(x1, y0, z0), new Vector3f(x1, y1, z0), new Vector3f(x0, y1, z0)};
		}
		Vector3f n = new Vector3f(facing.getOffsetX(), facing.getOffsetY(), facing.getOffsetZ());
		// counter-clockwise seen from outside, so face culling keeps the side that faces out
		Vector3f cross = new Vector3f(c[1]).sub(c[0]).cross(new Vector3f(c[2]).sub(c[0]));
		if (cross.dot(n) < 0) { Vector3f t = c[1]; c[1] = c[3]; c[3] = t; }
		float[][] uv = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
		for (int i = 0; i < 4; i++) {
			v.vertex(m, c[i].x, c[i].y, c[i].z).color(color).texture(s.getFrameU(uv[i][0]), s.getFrameV(uv[i][1]))
				.overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e, n.x, n.y, n.z);
		}
	}

	private TubeWater() {}
}
