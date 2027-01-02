package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;
import org.devines.paratech.Rf;
import org.devines.paratech.client.HullMesh.Side;
import org.devines.paratech.machine.ProcessingExperiment2Block;
import org.devines.paratech.machine.ProcessingExperiment2BlockEntity;
import org.devines.paratech.machine.ProcessingExperiment2BlockEntity.Result;
import org.devines.paratech.machine.ProcessingExperiment2BlockEntity.Shown;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The finished look of the structure round a Processing Experiment 2, drawn over its blocks, which are still there: coils, corners, gears that turn and a frame round the
 * opening ({@link HullMesh}, from the models in {@code models/block/hull}), and its light while it works ({@link HullSparks}). All it knows is {@link Shown}.
 */
final class HullRenderer implements BlockEntityRenderer<ProcessingExperiment2BlockEntity> {
	private static final Identifier SHUT = hull("shut"), OPEN = hull("open"), FEED = hull("feed"), GEARS = hull("gears");
	/** In blocks: from here on only what faces outward; and no arcs, which are thinner than a pixel by then. */
	private static final double FAR = 72, NO_ARCS = 64;

	private static final HullMesh NOTHING = new HullMesh(List.of());
	static final Side[] SIDES = new Side[6];
	static {
		for (Direction d : Direction.values()) SIDES[d.ordinal()] = new Side(vector(right(d)), vector(up(d)), vector(d)); // down and up, north and south, west and east: each next to the one behind it
	}

	/** What is kept for each one in sight. */
	private static final class View {
		final HullMotion motion = new HullMotion();
		final int[][] light = new int[6][];
		long lit = Long.MIN_VALUE;
	}

	private final Map<ProcessingExperiment2BlockEntity, View> views = new WeakHashMap<>();
	/** By the baked model, so that a resource reload makes new ones. */
	private final Map<BakedModel, HullMesh> meshes = new HashMap<>();

	private static Identifier hull(String name) { return Paratech.id("block/hull/" + name); }
	private static int[] vector(Direction d) { return new int[]{d.getOffsetX(), d.getOffsetY(), d.getOffsetZ()}; }
	static Direction right(Direction side) { return side.getAxis().isHorizontal() ? side.rotateYCounterclockwise() : Direction.EAST; }
	static Direction up(Direction side) { return side.getAxis().isHorizontal() ? Direction.UP : side == Direction.UP ? Direction.NORTH : Direction.SOUTH; }

	static void register() {
		ModelLoadingPlugin.register(plugin -> plugin.addModels(SHUT, OPEN, FEED, GEARS));
		BlockEntityRendererFactories.register(ModBlocks.PROCESSING_EXPERIMENT_2_BE, context -> new HullRenderer());
	}

	@Override public boolean rendersOutsideBoundingBox(ProcessingExperiment2BlockEntity be) { return be.formed(); }
	@Override public int getRenderDistance() { return 256; }

	@Override
	public void render(ProcessingExperiment2BlockEntity be, float delta, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		World world = be.getWorld();
		if (world == null || !be.formed()) return;
		BlockPos middle = be.getPos().up();
		Vec3d camera = MinecraftClient.getInstance().gameRenderer.getCamera().getPos().subtract(middle.toCenterPos());
		float[] eye = {(float) camera.x, (float) camera.y, (float) camera.z};
		double away = camera.length();
		boolean far = away > FAR;
		View view = views.computeIfAbsent(be, b -> new View());
		long now = world.getTime();
		if (view.lit != now) {
			view.lit = now;
			for (Direction d : Direction.values()) view.light[d.ordinal()] = light(world, middle, d, 3);
		}

		Shown shown = be.shown();
		float fill = shown.fill() / (float) ProcessingExperiment2BlockEntity.FILL_STEPS, work = shown.began() < 0 ? -1 : Math.clamp(now - shown.began() + delta, 0, Rf.PROCESSING_2_TICKS), after = Math.max(0, now - shown.finished() + delta);
		Result result = after < HullSparks.ticks(shown.result()) ? shown.result() : Result.NONE;
		float turn = view.motion.angle(now, delta, fill, work >= 0, result == Result.SCRAP) * MathHelper.RADIANS_PER_DEGREE, glow = HullSparks.glow(work, Rf.PROCESSING_2_TICKS, result, after);
		int[] lamps = HullSparks.lamps(now % 100_000 + delta, fill, work, result, after);
		Direction door = be.getCachedState().get(ProcessingExperiment2Block.DOOR);

		matrices.push();
		matrices.translate(0.5, 1.5, 0.5);
		MatrixStack.Entry at = matrices.peek();
		// Not the layer for blocks as entities: that one is kept back and would be drawn over the light below.
		VertexConsumer blocks = consumers.getBuffer(far ? RenderLayer.getEntityCutoutNoCullZOffset(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE) : RenderLayer.getEntityCutoutNoCull(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE));
		HullMesh.Out out = (x, y, z, color, u, v, l, nx, ny, nz) -> blocks.vertex(at, x, y, z).color(color).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(l).normal(at, nx, ny, nz);
		for (Direction d : Direction.values()) {
			boolean open = d == door, feed = d == Direction.DOWN;
			int[] lit = HullSparks.lit(view.light[d.ordinal()], open ? glow : glow * 0.5f);
			mesh(open ? OPEN : feed ? FEED : SHUT).draw(SIDES[d.ordinal()], eye, 0, lit, lamps, LightmapTextureManager.MAX_LIGHT_COORDINATE, far, out);
			if (!open && !feed) mesh(GEARS).draw(SIDES[d.ordinal()], eye, turn, lit, lamps, LightmapTextureManager.MAX_LIGHT_COORDINATE, far, out);
		}
		if (work >= 0 && away < NO_ARCS || result != Result.NONE) {
			VertexConsumer rays = consumers.getBuffer(RenderLayer.getDragonRays()); // adds to what is behind it and leaves the depth alone; in triangles
			float[] quad = new float[12];
			int[] colors = new int[4], n = {0};
			HullSparks sparks = new HullSparks((x, y, z, color) -> {
				quad[3 * n[0]] = x; quad[3 * n[0] + 1] = y; quad[3 * n[0] + 2] = z;
				colors[n[0]++] = color;
				if (n[0] < 4) return;
				n[0] = 0;
				for (int i : new int[]{0, 1, 2, 2, 3, 0}) rays.vertex(at, quad[3 * i], quad[3 * i + 1], quad[3 * i + 2]).color(colors[i]);
			}, eye, middle.hashCode());
			if (work >= 0) sparks.working(SIDES, SIDES[door.ordinal()], work, Rf.PROCESSING_2_TICKS);
			sparks.flash(SIDES, SIDES[door.ordinal()], result, after);
		}
		matrices.pop();
	}

	/** The light of the places in front of a side this many blocks square, as {@link HullMesh#draw} wants it. */
	static int[] light(World world, BlockPos middle, Direction side, int blocks) {
		int n = blocks + 2, reach = n / 2;
		int[] out = new int[n * n];
		BlockPos.Mutable at = new BlockPos.Mutable();
		for (int i = 0; i < out.length; i++) {
			at.set(middle).move(side, reach).move(right(side), i % n - reach).move(up(side), reach - i / n);
			out[i] = world.getBlockState(at).isOpaqueFullCube() ? -1 : WorldRenderer.getLightmapCoordinates(world, at);
		}
		return out;
	}

	private HullMesh mesh(Identifier id) {
		BakedModel model = MinecraftClient.getInstance().getBakedModelManager().getModel(id);
		if (model == null) return NOTHING; // a resource pack broke it
		HullMesh mesh = meshes.get(model);
		if (mesh != null) return mesh;
		if (meshes.size() >= 8) meshes.clear(); // those of before a reload
		meshes.put(model, mesh = bake(model, 3));
		return mesh;
	}

	static HullMesh bake(BakedModel model, int blocks) {
		List<HullMesh.Quad> quads = new ArrayList<>();
		for (BakedQuad q : model.getQuads(null, null, Random.create(0))) {
			int[] data = q.getVertexData();
			int size = data.length / 4;
			float[] at = new float[12], uv = new float[8];
			for (int i = 0; i < 4; i++) {
				for (int k = 0; k < 3; k++) at[3 * i + k] = Float.intBitsToFloat(data[size * i + k]);
				for (int k = 0; k < 2; k++) uv[2 * i + k] = Float.intBitsToFloat(data[size * i + 4 + k]);
			}
			quads.add(new HullMesh.Quad(at, uv, q.getLightEmission() > 0));
		}
		return new HullMesh(quads, blocks);
	}
}
