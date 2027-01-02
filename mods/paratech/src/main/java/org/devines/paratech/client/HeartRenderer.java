package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.client.render.entity.EmptyEntityRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;
import org.devines.paratech.client.HullMesh.Side;
import org.devines.paratech.heart.HeartThings;
import org.devines.paratech.heart.IronHeartCoreBlockEntity;
import org.devines.paratech.heart.IronSheetFrameBlock;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A running Iron Heart, drawn over its blocks as {@link HullRenderer} does for Processing Experiment 2, with the same {@link HullMesh}: on each side a great gear that drives four
 * small ones, over a glow that beats; on the two sides with a hollow a ring of teeth round the beating heart itself. What lies over a rusted frame is rusty.
 */
final class HeartRenderer implements BlockEntityRenderer<IronHeartCoreBlockEntity> {
	private static final Identifier SHUT = hull("shut"), OPEN = hull("open"), GEAR = hull("gear"), RING = hull("ring"), PINION = hull("pinion"), HEART = hull("beating");
	private static final int BLOCKS = 5, RUST = 0xFFC4703C;
	/** In blocks: from here on only what faces outward. */
	private static final double FAR = 80;
	/** Where the small gears are, in pixels from the middle along a side: 8 teeth that fit into the 20 of the big one. */
	private static final float PINIONS = 19.8f;
	/** Ticks from one beat to the next. The angle below comes out even after this many, so nothing jumps. */
	private static final int BEAT = 40, ROUND = 6000;
	private static final HullMesh NOTHING = new HullMesh(List.of(), BLOCKS);

	private static final class View {
		final int[][] light = new int[6][], tints = new int[6][];
		long lit = -100;
	}

	private final Map<IronHeartCoreBlockEntity, View> views = new WeakHashMap<>();
	private final Map<BakedModel, HullMesh> meshes = new HashMap<>();

	private static Identifier hull(String name) { return Paratech.id("block/hull/heart_" + name); }

	static void register() {
		ModelLoadingPlugin.register(plugin -> plugin.addModels(SHUT, OPEN, GEAR, RING, PINION, HEART));
		BlockEntityRendererFactories.register(ModBlocks.IRON_HEART_CORE_BE, context -> new HeartRenderer());
		EntityRendererRegistry.register(HeartThings.THE_HEART, EmptyEntityRenderer::new);
	}

	@Override public boolean rendersOutsideBoundingBox(IronHeartCoreBlockEntity be) { return be.active(); }
	@Override public int getRenderDistance() { return 256; }

	@Override
	public void render(IronHeartCoreBlockEntity be, float delta, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		World world = be.getWorld();
		if (world == null || !be.active()) return;
		BlockPos middle = be.getPos();
		Vec3d camera = MinecraftClient.getInstance().gameRenderer.getCamera().getPos().subtract(middle.toCenterPos());
		float[] eye = {(float) camera.x, (float) camera.y, (float) camera.z};
		boolean far = camera.length() > FAR;
		View view = views.computeIfAbsent(be, b -> new View());
		long now = world.getTime();
		if (now < view.lit || now - view.lit >= 5) {
			view.lit = now;
			for (Direction d : Direction.values()) {
				view.light[d.ordinal()] = HullRenderer.light(world, middle, d, BLOCKS);
				view.tints[d.ordinal()] = tints(world, middle, d);
			}
		}

		float time = now % ROUND + delta, hit = Math.clamp(1 - (now - be.struck() + delta) / 12f, 0, 1), beat = beat(time % BEAT);
		// It turns in surges, with the beat: always onward, and the same for everyone.
		float turn = (1.2f * time - 6.5f * MathHelper.cos(time % BEAT / BEAT * MathHelper.TAU)) * MathHelper.RADIANS_PER_DEGREE;
		float glow = Math.min(1, (be.calls() ? 0.45f : 0.2f) + (be.calls() ? 0.55f : 0.4f) * beat + hit);
		int[] lamps = new int[HullMesh.LAMPS], flesh = new int[HullMesh.LAMPS];
		Arrays.fill(lamps, HullSparks.mix(0xFF2A0705, hit > 0 ? HullSparks.mix(0xFFFF4A1E, 0xFFFFE2B0, hit) : 0xFFFF4A1E, glow));
		Arrays.fill(flesh, HullSparks.mix(0xFF8A6A6A, 0xFFFFFFFF, glow));
		float size = 0.9f + 0.1f * beat - 0.12f * hit;

		matrices.push();
		matrices.translate(0.5, 0.5, 0.5);
		MatrixStack.Entry at = matrices.peek();
		VertexConsumer blocks = consumers.getBuffer(far ? RenderLayer.getEntityCutoutNoCullZOffset(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE) : RenderLayer.getEntityCutoutNoCull(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE));
		HullMesh.Out out = (x, y, z, color, u, v, l, nx, ny, nz) -> blocks.vertex(at, x, y, z).color(color).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(l).normal(at, nx, ny, nz);
		for (Direction d : Direction.values()) {
			boolean open = d.getAxis() == be.axis();
			Side side = HullRenderer.SIDES[d.ordinal()];
			int[] lit = view.light[d.ordinal()], tint = view.tints[d.ordinal()];
			int full = LightmapTextureManager.MAX_LIGHT_COORDINATE;
			mesh(open ? OPEN : SHUT).draw(side, eye, 0, 0, 0, lit, tint, lamps, full, far, out);
			mesh(open ? RING : GEAR).draw(side, eye, turn, lit, lamps, full, far, out);
			for (int i = 0; i < 4; i++) mesh(PINION).draw(side, eye, -2.5f * turn, i % 2 == 0 ? -PINIONS : PINIONS, i < 2 ? -PINIONS : PINIONS, lit, null, lamps, full, far, out);
			if (!open) continue;
			float[] c = side.at(40, 40, 40, -7);
			mesh(HEART).draw(side, eye, 0, lit, flesh, full, far, (x, y, z, color, u, v, l, nx, ny, nz) -> out.vertex(c[0] + (x - c[0]) * size, c[1] + (y - c[1]) * size, c[2] + (z - c[2]) * size, color, u, v, l, nx, ny, nz));
		}
		matrices.pop();
	}

	/** 0 to 1: a strong beat, a weaker one right after it, and a rest. */
	static float beat(float t) { return Math.min(1, pulse(t) + 0.6f * pulse(t - 9)); }
	private static float pulse(float t) { return t < 0 ? 0 : t < 2 ? t / 2 : (float) Math.exp((2 - t) / 4); }

	/** Rust for each place on a side with a rusted frame behind it, and for what stands out past it. */
	private static int[] tints(World world, BlockPos middle, Direction side) {
		int n = BLOCKS + 2;
		int[] out = new int[n * n];
		BlockPos.Mutable at = new BlockPos.Mutable();
		for (int i = 0; i < out.length; i++) {
			at.set(middle).move(side, 2).move(HullRenderer.right(side), Math.clamp(i % n - 3, -2, 2)).move(HullRenderer.up(side), Math.clamp(3 - i / n, -2, 2));
			BlockState state = world.getBlockState(at);
			out[i] = state.isOf(ModBlocks.IRON_SHEET_FRAME) && state.get(IronSheetFrameBlock.RUSTED) ? RUST : -1;
		}
		return out;
	}

	private HullMesh mesh(Identifier id) {
		BakedModel model = MinecraftClient.getInstance().getBakedModelManager().getModel(id);
		if (model == null) return NOTHING; // a resource pack broke it
		HullMesh mesh = meshes.get(model);
		if (mesh != null) return mesh;
		if (meshes.size() >= 12) meshes.clear(); // those of before a reload
		meshes.put(model, mesh = HullRenderer.bake(model, BLOCKS));
		return mesh;
	}
}
