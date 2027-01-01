package org.devines.cheloniculture.client;

import net.minecraft.block.BarrelBlock;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.block.entity.model.ChestBlockModel;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.TurtleEntityModel;
import net.minecraft.client.render.entity.state.TurtleEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import org.devines.cheloniculture.Cheloniculture;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The 3D things turtles wear: saddle, hair, helmets, weapons, wings, collar and tie, a farmer's straw hat and overall straps.
 *
 * <p>Model space (y points down, -z is forward): the top of the shell is at y=15, spanning x -9.5..9.5 and z -7..13; the
 * head is a 6x5x6 box around its pivot (x -3..3, y -1..4, z -3..3 in head space).
 */
public class TurtleGearFeature extends FeatureRenderer<TurtleEntityRenderState, TurtleEntityModel> {
	private enum Bone { ROOT, HEAD, LEFT_ARM, RIGHT_ARM }

	private record Piece(Bone bone, String texture, ModelPart part) {}

	private static final Map<String, List<Piece>> GEAR = new HashMap<>();
	private static final Identifier SADDLE_TEXTURE = Identifier.ofVanilla("textures/entity/pig/pig_saddle.png");
	/** The pig's body box with the vanilla saddle texture's UVs, standing up the way the pig model poses it. */
	private static final ModelPart SADDLE = bakeSaddle();
	private static final ModelPart WING = bakeWing();
	private static final Identifier FIRE_TEXTURE = Identifier.ofVanilla("textures/block/fire_0.png");

	public TurtleGearFeature(FeatureRendererContext<TurtleEntityRenderState, TurtleEntityModel> context) { super(context); }

	private static ModelPart bakeSaddle() {
		ModelData data = new ModelData();
		data.getRoot().addChild("saddle", ModelPartBuilder.create().uv(28, 8).cuboid(-5f, -8f, -4f, 10f, 16f, 8f),
			ModelTransform.rotation(MathHelper.HALF_PI, 0, 0));
		return TexturedModelData.of(data, 64, 32).createModel();
	}

	/** One wing, hinged at the origin and reaching toward +x: a leading edge over three broad flat feather plates. */
	private static ModelPart bakeWing() {
		ModelPartBuilder b = ModelPartBuilder.create()
			.uv(0, 0).cuboid(0f, -0.8f, -5f, 18f, 0.8f, 2f)
			.uv(0, 8).cuboid(0f, -0.5f, -3f, 17f, 0.3f, 4f)
			.uv(0, 16).cuboid(3f, -0.45f, 1f, 16f, 0.3f, 3f)
			.uv(0, 24).cuboid(8f, -0.4f, 4f, 13f, 0.3f, 3f);
		ModelData data = new ModelData();
		data.getRoot().addChild("wing", b, ModelTransform.NONE);
		return TexturedModelData.of(data, 64, 64).createModel();
	}

	/** Collects boxes for one bone and texture. */
	private static final class Build {
		final ModelPartBuilder builder = ModelPartBuilder.create();

		Build box(float x, float y, float z, float w, float h, float d) {
			builder.uv(0, 0).cuboid(x, y, z, w, h, d);
			return this;
		}

		Piece done(Bone bone, String texture) { return done(bone, texture, ModelTransform.NONE); }

		Piece done(Bone bone, String texture, ModelTransform transform) {
			ModelData data = new ModelData();
			data.getRoot().addChild("piece", builder, transform);
			return new Piece(bone, texture, TexturedModelData.of(data, 64, 64).createModel());
		}
	}

	private static Build b() { return new Build(); }

	private static List<Piece> gear(String type) {
		return GEAR.computeIfAbsent(type, t -> {
			List<Piece> out = new ArrayList<>();
			switch (t) {
				case "barbarian" -> { hair(out); armBands(out); axe(out); }
				case "warrior" -> { helmet(out, "iron", false); sword(out); }
				case "knight", "winged_knight" -> { helmet(out, "steel", true); sword(out); shield(out); armBands(out); }
				case "ranger", "winged_ranger" -> { hood(out); quiver(out); }
				case "slung_bow" -> bow(out);
				case "employed" -> collarAndTie(out);
				case "hard_hat" -> hardHat(out);
				case "farmer" -> { strawHat(out); overalls(out); }
				case "drawn_bow" -> drawnBow(out);
				case "world" -> world(out);
				case "warehouse" -> warehouse(out);
				default -> {}
			}
			return out;
		});
	}

	private static void hair(List<Piece> out) {
		out.add(b().box(-3.5f, -2.4f, -2.5f, 7, 1.6f, 6.5f)      // crown
			.box(-4.2f, -1.6f, -1f, 1.2f, 5.5f, 4.5f).box(3f, -1.6f, -1f, 1.2f, 5.5f, 4.5f) // side locks
			.box(-3.5f, -1.8f, 3f, 7, 6.5f, 2f)                      // down the back of the neck
			.box(-3f, 0f, 5f, 6, 3f, 3f)                              // flowing over the shell
			.box(-1.5f, -3.2f, -1.5f, 3, 1f, 4)
			.done(Bone.HEAD, "gold"));
	}

	private static void armBands(List<Piece> out) {
		out.add(b().box(2.5f, -0.4f, -2.4f, 3, 1.8f, 5.8f).done(Bone.LEFT_ARM, "leather"));
		out.add(b().box(-5.5f, -0.4f, -2.4f, 3, 1.8f, 5.8f).done(Bone.RIGHT_ARM, "leather"));
	}

	/** A double-headed great axe strapped diagonally across the shell. */
	private static void axe(List<Piece> out) {
		ModelTransform at = ModelTransform.of(0, 13.8f, 3, 0, 0.6f, 0);
		out.add(b().box(-0.8f, -0.8f, -12f, 1.6f, 1.6f, 25f).done(Bone.ROOT, "wood", at));
		out.add(b().box(-7f, -0.5f, -11.5f, 6.2f, 1f, 4f).box(-8f, -0.5f, -13f, 1.2f, 1f, 7f)
			.box(0.8f, -0.5f, -11.5f, 6.2f, 1f, 4f).box(6.8f, -0.5f, -13f, 1.2f, 1f, 7f).done(Bone.ROOT, "steel", at));
		out.add(b().box(-1.1f, -1.1f, -11f, 2.2f, 2.2f, 3f).box(-1.1f, -1.1f, 11f, 2.2f, 2.2f, 2.4f).done(Bone.ROOT, "gold", at));
	}

	/** A yellow hard hat with a lamp: the one sign of its trade, besides what it holds. */
	private static void hardHat(List<Piece> out) {
		out.add(b().box(-3.4f, -2.8f, -2.6f, 6.8f, 1.8f, 5.6f).box(-2.4f, -3.6f, -1.8f, 4.8f, 0.8f, 4f)
			.box(-3.9f, -1.2f, -3.9f, 7.8f, 0.5f, 7f).done(Bone.HEAD, "gold"));
		out.add(b().box(-0.9f, -2.7f, -3.4f, 1.8f, 1.6f, 0.8f).done(Bone.HEAD, "white"));
	}

	/** A wide-brimmed straw hat with a red band, and a stalk of wheat in the corner of its mouth. */
	private static void strawHat(List<Piece> out) {
		out.add(b().box(-5.6f, -1.5f, -5.2f, 11.2f, 0.5f, 10.4f)   // brim
			.box(-3.2f, -3.9f, -2.8f, 6.4f, 2.4f, 5.6f)                  // crown
			.box(-2.6f, -4.4f, -2.2f, 5.2f, 0.5f, 4.4f)
			.done(Bone.HEAD, "straw"));
		out.add(b().box(-3.3f, -2.1f, -2.9f, 6.6f, 0.6f, 5.8f).done(Bone.HEAD, "red"));
		out.add(b().box(1.8f, 3f, -6.6f, 0.4f, 0.4f, 4f).done(Bone.HEAD, "straw"));
		out.add(b().box(1.7f, 2.9f, -7.4f, 0.6f, 0.6f, 0.9f).done(Bone.HEAD, "gold"));
	}

	/**
	 * Overalls on the hind end: the denim over the back half of the shell and the hind legs is its texture. Two straps run from
	 * the waistband (halfway along the shell) forward over the top and down over the front "shoulders" above the front flippers,
	 * fastened with brass buttons at the waistband.
	 */
	private static void overalls(List<Piece> out) {
		out.add(b().box(-5.6f, 14.55f, -7.5f, 1.6f, 0.55f, 11f).box(4f, 14.55f, -7.5f, 1.6f, 0.55f, 11f) // over the top
			.box(-5.6f, 15f, -7.5f, 1.6f, 3.5f, 0.5f).box(4f, 15f, -7.5f, 1.6f, 3.5f, 0.5f)                // down the front
			.done(Bone.ROOT, "denim"));
		out.add(b().box(-5.4f, 14.2f, 2.2f, 1.2f, 0.5f, 1.2f).box(4.2f, 14.2f, 2.2f, 1.2f, 0.5f, 1.2f).done(Bone.ROOT, "gold"));
	}

	private static void drawnBow(List<Piece> out) {
		out.add(b().box(-0.7f, 10f, -17f, 1.4f, 6f, 1.4f).box(-0.7f, 6f, -16f, 1.4f, 4f, 1.4f).box(-0.7f, 16f, -16f, 1.4f, 4f, 1.4f)
			.box(-0.7f, 4f, -14.6f, 1.4f, 2.4f, 1.4f).box(-0.7f, 19.6f, -14.6f, 1.4f, 2.4f, 1.4f).done(Bone.ROOT, "wood"));
		out.add(b().box(-0.15f, 4.5f, -13.5f, 0.3f, 0.3f, 3f).box(-0.15f, 5f, -10.8f, 0.3f, 8f, 0.3f).box(-0.15f, 13f, -10.8f, 0.3f, 8.5f, 0.3f)
			.done(Bone.ROOT, "white"));
		out.add(b().box(-0.3f, 12.7f, -20f, 0.6f, 0.6f, 10f).done(Bone.ROOT, "wood"));
		out.add(b().box(-0.7f, 12.3f, -21.5f, 1.4f, 1.4f, 1.6f).done(Bone.ROOT, "steel"));
	}

	/** The world turtle of legend: four elephants on the shell carrying a flat disc of land and sea, its oceans pouring off. */
	private static void world(List<Piece> out) {
		for (float x : new float[] {-6.5f, 6.5f}) for (float z : new float[] {-2f, 9f}) {
			float out_ = Math.signum(x);
			out.add(b().box(x - 2.5f, 8.6f, z - 2.5f, 5, 4f, 5)                          // body
				.box(x - 2.5f, 12.5f, z - 2.5f, 1.6f, 2.5f, 1.6f).box(x + 0.9f, 12.5f, z - 2.5f, 1.6f, 2.5f, 1.6f)
				.box(x - 2.5f, 12.5f, z + 0.9f, 1.6f, 2.5f, 1.6f).box(x + 0.9f, 12.5f, z + 0.9f, 1.6f, 2.5f, 1.6f)
				.box(x + out_ * 2f - 1.5f, 8.8f, z - 1.5f, 3, 3.2f, 3)                     // head
				.box(x + out_ * 3.4f - 0.6f, 10f, z - 0.6f, 1.2f, 5f, 1.2f)             // trunk
				.box(x + out_ * 1.6f - 0.4f, 8.6f, z - 3.2f, 0.8f, 3.4f, 2.2f).box(x + out_ * 1.6f - 0.4f, 8.6f, z + 1f, 0.8f, 3.4f, 2.2f) // ears
				.done(Bone.ROOT, "elephant"));
			out.add(b().box(x + out_ * 3.6f - 0.3f, 11f, z - 1.4f, 0.6f, 0.6f, 0.6f).box(x + out_ * 3.6f - 0.3f, 11f, z + 0.8f, 0.6f, 0.6f, 0.6f)
				.done(Bone.ROOT, "white"));
		}
		// a thin disc: three overlapping slabs make it round
		float cz = 3;
		out.add(b().box(-15f, 7f, cz - 8, 30, 1, 16).box(-12f, 7.01f, cz - 12, 24, 0.98f, 24).box(-8f, 7.02f, cz - 15, 16, 0.96f, 30).done(Bone.ROOT, "ocean"));
		out.add(b().box(-9f, 6.6f, cz - 7, 8, 0.4f, 9).box(-6f, 6.59f, cz + 2, 6, 0.4f, 7).box(2f, 6.6f, cz - 10, 8, 0.4f, 6)
			.box(4f, 6.59f, cz - 1, 7, 0.4f, 10).done(Bone.ROOT, "land"));
		out.add(b().box(-7f, 5.4f, cz - 5, 4, 1.2f, 4).box(-6f, 4.4f, cz - 4, 2, 1f, 2).box(6f, 5.6f, cz + 2, 3, 1f, 3).done(Bone.ROOT, "mountain"));
		out.add(b().box(-5.8f, 3.9f, cz - 3.8f, 1.6f, 0.5f, 1.6f).done(Bone.ROOT, "snow"));
		float[][] trees = {{3.5f, cz - 8}, {7.5f, cz - 6}, {-4f, cz + 4}, {6f, cz + 6}};
		Build trunks = b(), crowns = b();
		for (float[] tr : trees) {
			trunks.box(tr[0] + 0.6f, 5.4f, tr[1] + 0.6f, 0.6f, 1.2f, 0.6f);
			crowns.box(tr[0], 4f, tr[1], 1.8f, 1.4f, 1.8f);
		}
		out.add(trunks.done(Bone.ROOT, "trunk"));
		out.add(crowns.done(Bone.ROOT, "leaves"));
		out.add(b().box(-12f, 8f, cz - 9, 24, 0.6f, 18).box(-8f, 8.01f, cz - 12, 16, 0.6f, 24).done(Bone.ROOT, "mountain")); // the underside
		// waterfalls hanging from the rim
		Build falls = b();
		for (float[] f : new float[][] {{-15.4f, cz - 5, 5}, {-15.4f, cz + 3, 3.5f}, {14.8f, cz - 2, 6}, {14.8f, cz + 5, 3}}) falls.box(f[0], 7f, f[1], 0.6f, f[2], 3);
		for (float[] f : new float[][] {{-6, cz - 15.4f, 4}, {2, cz - 15.4f, 6}, {-2, cz + 14.8f, 5}, {4, cz + 14.8f, 3.5f}}) falls.box(f[0], 7f, f[1], 3, f[2], 0.6f);
		out.add(falls.done(Bone.ROOT, "ocean"));
	}

	/** A warehouse standing on the shell: steel walls, a stepped red gable, and crates stacked in the open door facing the head. */
	private static void warehouse(List<Piece> out) {
		out.add(b().box(-7.5f, 8f, -4f, 15, 7, 15).done(Bone.ROOT, "steel"));
		out.add(b().box(-8.5f, 7f, -5f, 17, 1, 17).box(-6.5f, 6f, -5f, 13, 1, 17).box(-4.5f, 5f, -5f, 9, 1, 17).box(-2.5f, 4f, -5f, 5, 1, 17)
			.done(Bone.ROOT, "red"));
		out.add(b().box(-5f, 9.5f, -4.2f, 10, 5.5f, 0.3f).done(Bone.ROOT, "black")); // the doorway
		out.add(b().box(-5f, 8.6f, -4.4f, 10, 0.9f, 0.6f).done(Bone.ROOT, "hazard"));
		out.add(b().box(-4.2f, 12.2f, -6.2f, 2.8f, 2.8f, 2.4f).box(-1.2f, 12.2f, -6.2f, 2.8f, 2.8f, 2.4f).box(1.8f, 12.2f, -6.2f, 2.8f, 2.8f, 2.4f)
			.box(-2.6f, 9.6f, -5.8f, 2.6f, 2.6f, 2f).done(Bone.ROOT, "wood"));
	}

	private static void helmet(List<Piece> out, String metal, boolean knight) {
		Build h = b().box(-3.6f, -2.6f, -3.6f, 7.2f, 2.2f, 7.2f)   // dome
			.box(-2.6f, -3.6f, -2.6f, 5.2f, 1f, 5.2f)
			.box(-4f, -0.6f, -4f, 8, 0.9f, 8)                             // brim
			.box(-3.7f, 0.3f, -0.5f, 0.8f, 3f, 4f).box(2.9f, 0.3f, -0.5f, 0.8f, 3f, 4f) // cheek guards
			.box(-3.5f, 0.3f, 2.9f, 7, 3f, 0.8f);
		if (knight) h.box(-3.3f, 2f, -3.9f, 6.6f, 2.2f, 0.9f).box(-0.5f, 0.3f, -3.9f, 1, 1.7f, 0.9f); // visor
		else h.box(-0.6f, 0.3f, -3.9f, 1.2f, 2.6f, 0.8f);          // nose guard
		out.add(h.done(Bone.HEAD, metal));
		if (knight) out.add(b().box(-0.6f, -6.4f, -1.5f, 1.2f, 3f, 4f).box(-0.6f, -5.4f, 2.5f, 1.2f, 3f, 2.5f).done(Bone.HEAD, "red"));
		else out.add(b().box(-0.5f, -4.4f, -3f, 1, 1f, 6).done(Bone.HEAD, "gold"));
	}

	private static void sword(List<Piece> out) {
		ModelTransform at = ModelTransform.of(1.5f, 14f, 3, 0, -0.55f, 0);
		out.add(b().box(-1.2f, -0.4f, -11f, 2.4f, 0.8f, 17f).box(-0.6f, -0.4f, -13f, 1.2f, 0.8f, 2f).done(Bone.ROOT, "steel", at));
		out.add(b().box(-4f, -0.9f, 6f, 8, 1.8f, 1.4f).box(-1f, -1f, 12f, 2, 2, 2).done(Bone.ROOT, "gold", at));
		out.add(b().box(-0.7f, -0.7f, 7.4f, 1.4f, 1.4f, 4.6f).done(Bone.ROOT, "leather", at));
	}

	private static void shield(List<Piece> out) {
		ModelTransform at = ModelTransform.pivot(-5.5f, 13.6f, 5);
		out.add(b().box(-3.5f, 0f, -4f, 7, 1.2f, 7).box(-2f, 0f, 3f, 4, 1.2f, 2.5f).done(Bone.ROOT, "iron", at));
		out.add(b().box(-0.8f, -0.5f, -3.5f, 1.6f, 0.6f, 8f).box(-3f, -0.5f, -1.5f, 6, 0.6f, 1.6f).done(Bone.ROOT, "red", at));
	}

	private static void hood(List<Piece> out) {
		out.add(b().box(-3.6f, -2.2f, -2.2f, 7.2f, 1.4f, 6.6f)
			.box(-3.8f, -1f, -1f, 0.9f, 4.6f, 5f).box(2.9f, -1f, -1f, 0.9f, 4.6f, 5f)
			.box(-3.6f, -1f, 3f, 7.2f, 5f, 1.4f).box(-1.5f, -1.6f, 4.4f, 3, 2.4f, 2.4f)
			.done(Bone.HEAD, "green"));
		out.add(b().box(2.2f, -5f, 0.5f, 0.6f, 3.4f, 1.6f).done(Bone.HEAD, "red")); // feather in the hood
	}

	private static void quiver(List<Piece> out) {
		ModelTransform at = ModelTransform.of(4.5f, 13f, 4, 0, -0.45f, 0);
		out.add(b().box(-2f, -2f, -4f, 4, 4, 11).done(Bone.ROOT, "leather", at));
		out.add(b().box(-1.4f, -1.2f, -9f, 0.5f, 0.5f, 5).box(0.4f, -0.4f, -8f, 0.5f, 0.5f, 4).box(-0.4f, 0.8f, -8.5f, 0.5f, 0.5f, 4.5f).done(Bone.ROOT, "wood", at));
		out.add(b().box(-2f, -1.2f, -10.5f, 1.7f, 0.4f, 2).box(-0.2f, -0.4f, -9.5f, 1.7f, 0.4f, 2).box(-1f, 0.8f, -10f, 1.7f, 0.4f, 2).done(Bone.ROOT, "feather", at));
	}

	private static void bow(List<Piece> out) {
		ModelTransform at = ModelTransform.of(-4.5f, 14f, 3, 0, 0.35f, 0);
		out.add(b().box(-2.5f, -0.6f, -3f, 1.2f, 1.2f, 6).box(-1.6f, -0.6f, -7f, 1.2f, 1.2f, 4).box(-1.6f, -0.6f, 3f, 1.2f, 1.2f, 4)
			.box(-0.6f, -0.6f, -10f, 1.2f, 1.2f, 3).box(-0.6f, -0.6f, 7f, 1.2f, 1.2f, 3).done(Bone.ROOT, "wood", at));
		out.add(b().box(0.4f, -0.2f, -10f, 0.3f, 0.3f, 20).done(Bone.ROOT, "white", at));
	}

	/** Collar around the back of the head (the turtle's neck), knot and tie hanging under the chin. */
	private static void collarAndTie(List<Piece> out) {
		out.add(b().box(-3.8f, -1.8f, 1.6f, 7.6f, 0.8f, 1.6f).box(-3.8f, -1f, 1.6f, 0.8f, 5.2f, 1.6f).box(3f, -1f, 1.6f, 0.8f, 5.2f, 1.6f)
			.box(-3.8f, 4f, 1.6f, 3.2f, 0.8f, 1.6f).box(0.6f, 4f, 1.6f, 3.2f, 0.8f, 1.6f)
			.box(-3f, 4f, 0.2f, 2, 0.6f, 1.4f).box(1f, 4f, 0.2f, 2, 0.6f, 1.4f) // collar points
			.done(Bone.HEAD, "white"));
		out.add(b().box(-0.8f, 4f, 0.8f, 1.6f, 1.2f, 1.6f).box(-0.9f, 4.4f, -2.2f, 1.8f, 0.5f, 3).box(-1.3f, 4.4f, -4.4f, 2.6f, 0.5f, 2.2f)
			.box(-0.7f, 4.4f, -5.4f, 1.4f, 0.5f, 1).done(Bone.HEAD, "red"));
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertices, int light, TurtleEntityRenderState state, float limbAngle, float limbDistance) {
		if (state.invisible) return;
		TypeHolder holder = (TypeHolder) state;
		String type = holder.chelo$getType();
		TypeHolder.Look look = holder.chelo$look();
		TurtleEntityModel model = getContextModel();
		matrices.push();
		model.getRootPart().rotate(matrices);

		List<Piece> pieces = new ArrayList<>(gear(type.equals("mining") ? "hard_hat" : type));
		if (type.endsWith("ranger")) pieces.addAll(gear(look.drawing() ? "drawn_bow" : "slung_bow"));
		for (Piece p : pieces) {
			matrices.push();
			String bone = switch (p.bone()) { case HEAD -> "head"; case LEFT_ARM -> "left_front_leg"; case RIGHT_ARM -> "right_front_leg"; default -> null; };
			// limbs and head are already shrunk on a baby by their own transform; loose pieces need the same treatment
			if (bone != null) model.getRootPart().getChild(bone).rotate(matrices);
			else fit(matrices, state);
			draw(matrices, vertices, light, p.part(), gearTexture(p.texture().equals("ocean") ? "ocean_f" + (int) (state.age / 3f) % 8 : p.texture()));
			matrices.pop();
		}

		matrices.push();
		fit(matrices, state);
		if (type.equals("mining") || type.equals("farmer")) minerHoldings(matrices, vertices, light, state, look, model.getRootPart().getChild("right_front_leg"));
		if (type.equals("fire")) flames(matrices, vertices, state.age);
		if (SpiderLegs.has(type)) SpiderLegs.render(matrices, vertices, light, state);
		if (look.chested()) packChest(matrices, vertices, light);
		if (isContainer(type)) container(type, matrices, vertices, light, holder.chelo$lid());
		if (look.saddled()) {
			matrices.push();
			matrices.translate(0, 17.2f / 16f, 3f / 16f);
			matrices.scale(1.98f, 0.62f, 1f); // the pig's 10 wide box over the turtle's 19 wide shell
			draw(matrices, vertices, light, SADDLE, SADDLE_TEXTURE);
			matrices.pop();
		}
		if ((type.equals("mining") || type.equals("farmer")) && look.flying()) {
			// mini wings, buzzing fast, to hold it up where there is nothing to stand on
			float flap = MathHelper.sin(state.age * 1.6f) * 0.45f;
			for (int side = 1; side >= -1; side -= 2) {
				matrices.push();
				matrices.translate(side * 6f / 16f, 15f / 16f, 1f / 16f);
				matrices.scale(side * 0.4f, 0.4f, 0.4f);
				WING.roll = -0.35f - flap;
				draw(matrices, vertices, light, WING, gearTexture("feather"));
				matrices.pop();
			}
		}
		if (type.equals("pegasus") || type.startsWith("winged_")) {
			// slow idle flutter, wide quick beats in the air
			float flap = look.flying() ? MathHelper.sin(state.age * 0.55f) * 0.75f : MathHelper.sin(state.age * 0.09f) * 0.12f - 0.12f;
			for (int side = 1; side >= -1; side -= 2) {
				matrices.push();
				matrices.translate(side * 7.5f / 16f, 15f / 16f, -1f / 16f);
				matrices.scale(side, 1, 1);
				WING.roll = -0.25f - flap;
				draw(matrices, vertices, light, WING, gearTexture("feather"));
				matrices.pop();
			}
		}
		matrices.pop();
		matrices.pop();
	}

	/** A baby's body is a sixth size; pieces placed in root space need the same. */
	static void fit(MatrixStack matrices, TurtleEntityRenderState state) {
		if (state.baby) {
			matrices.scale(1 / 6f, 1 / 6f, 1 / 6f);
			matrices.translate(0, 120 / 16f, 0);
		}
	}

	/** The actual pickaxe (or a farmer's hoe) in its flipper (swinging while it works). */
	private static void minerHoldings(MatrixStack matrices, VertexConsumerProvider vertices, int light, TurtleEntityRenderState state, TypeHolder.Look look, ModelPart flipper) {
		ItemRenderer items = MinecraftClient.getInstance().getItemRenderer();
		if (!look.tool().isEmpty()) {
			// gripped by the end of the handle in the right front flipper, so it moves with the fin
			matrices.push();
			if (state.baby) matrices.scale(6f, 6f, 6f); // the flipper's own transform already shrinks it
			if (state.baby) matrices.translate(0, -120 / 16f, 0);
			flipper.rotate(matrices);
			matrices.translate(-9f / 16f, 0, 0.5f / 16f);
			matrices.multiply(RotationAxis.POSITIVE_X.rotation(look.digging() ? MathHelper.sin(state.age * 0.9f) * 0.7f + 0.4f : 0));
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180)); // model space is upside down
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90));
			float size = 1.2f, grip = 0.5f * size * 0.36f; // the sprite's handle end sits low and back from its center
			matrices.translate(grip, grip, 0);
			matrices.scale(size, size, size);
			items.renderItem(look.tool(), ModelTransformationMode.FIXED, light, OverlayTexture.DEFAULT_UV, matrices, vertices, MinecraftClient.getInstance().world, 0);
			matrices.pop();
		}
	}

	/** A mount or mining turtle's chest: one little trunk sunk into the back end of the shell, latch facing out, clear of the saddle. */
	private static void packChest(MatrixStack matrices, VertexConsumerProvider vertices, int light) {
		matrices.push();
		// the shell ends at z 13 and its top is at y 15; the trunk is about 7 across, so well over half of it is inside
		matrices.translate(0, 16.8f / 16f, 11.6f / 16f);
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180));
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
		matrices.scale(0.9f, 0.9f, 0.9f);
		MinecraftClient.getInstance().getItemRenderer().renderItem(new ItemStack(Items.CHEST), ModelTransformationMode.FIXED, light,
			OverlayTexture.DEFAULT_UV, matrices, vertices, MinecraftClient.getInstance().world, 0);
		matrices.pop();
	}

	private static final ChestBlockModel CHEST = new ChestBlockModel(ChestBlockModel.getSingleTexturedModelData().createModel());
	private static final ChestBlockModel CHEST_LEFT = new ChestBlockModel(ChestBlockModel.getDoubleChestLeftTexturedBlockData().createModel());
	private static final ChestBlockModel CHEST_RIGHT = new ChestBlockModel(ChestBlockModel.getDoubleChestRightTexturedBlockData().createModel());

	/** Types whose shell is replaced by a container. The warehouse isn't one: its building stands on a shell. */
	public static boolean isContainer(String type) { return type.equals("storage") || type.equals("barrel") || type.equals("large_storage"); }

	/**
	 * A storage turtle's body: a vanilla chest (model and texture) the size of the shell it replaces (x -9.5..9.5, z -7..13,
	 * bottom at the shell's underside, y 21), latch toward the head, lid hinged at the tail and swinging up while it is open.
	 * The barrel turtle's is the vanilla barrel block, its lid on top; the large one's a double chest, wider than the shell.
	 */
	private static void container(String type, MatrixStack matrices, VertexConsumerProvider vertices, int light, float lid) {
		matrices.push();
		matrices.translate(0, 21f / 16f, 3f / 16f);
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180)); // model space is upside down; chests are built y-up
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180)); // latch (+z on a chest) toward the head (-z)
		if (type.equals("barrel")) {
			matrices.scale(19f / 16f, 0.8f, 20f / 16f);
			matrices.translate(-0.5f, 0, -0.5f);
			if (Grayscale.isOn()) Grayscale.dim(vertices, true); // a block's texture is in the block atlas: no gray copy
			MinecraftClient.getInstance().getBlockRenderManager().renderBlockAsEntity(Blocks.BARREL.getDefaultState()
				.with(BarrelBlock.FACING, Direction.UP).with(BarrelBlock.OPEN, lid > 0), matrices, vertices, light, OverlayTexture.DEFAULT_UV);
			if (Grayscale.isOn()) Grayscale.dim(vertices, false);
			matrices.pop();
			return;
		}
		if (type.equals("large_storage")) {
			matrices.scale(26f / 30f, 0.95f, 20f / 14f); // both halves together are 30 x 14
			matrices.translate(-1f, 0, -0.5f);
			CHEST_RIGHT.setLockAndLidPitch(lid);
			CHEST_RIGHT.render(matrices, chest(vertices, TexturedRenderLayers.NORMAL_RIGHT), light, OverlayTexture.DEFAULT_UV);
			matrices.translate(1f, 0, 0);
			CHEST_LEFT.setLockAndLidPitch(lid);
			CHEST_LEFT.render(matrices, chest(vertices, TexturedRenderLayers.NORMAL_LEFT), light, OverlayTexture.DEFAULT_UV);
			matrices.pop();
			return;
		}
		matrices.scale(19f / 14f, 0.9f, 20f / 14f); // the chest's 14 x 14 footprint stretched over the shell
		matrices.translate(-0.5f, 0, -0.5f);
		CHEST.setLockAndLidPitch(lid);
		CHEST.render(matrices, chest(vertices, TexturedRenderLayers.NORMAL), light, OverlayTexture.DEFAULT_UV);
		matrices.pop();
	}

	/** A chest's texture comes from the chest atlas; its gray copy is a texture of its own. */
	private static VertexConsumer chest(VertexConsumerProvider vertices, net.minecraft.client.util.SpriteIdentifier sprite) {
		if (!Grayscale.isOn()) return sprite.getVertexConsumer(vertices, RenderLayer::getEntityCutout);
		return vertices.getBuffer(RenderLayer.getEntityCutout(Grayscale.texture(sprite.getTextureId().withPath(p -> "textures/" + p + ".png"))));
	}

	/** Two crossed sheets of vanilla fire standing on the shell, stepping through the texture's 32 frames. */
	private static void flames(MatrixStack matrices, VertexConsumerProvider vertices, float age) {
		VertexConsumer out = vertices.getBuffer(RenderLayer.getEntityCutoutNoCull(Grayscale.texture(FIRE_TEXTURE)));
		float v0 = ((int) age % 32) / 32f, v1 = v0 + 1 / 32f, w = 7f / 16f, top = 6f / 16f, bottom = 15.5f / 16f;
		for (int sheet = 0; sheet < 2; sheet++) {
			matrices.push();
			matrices.translate(0, 0, 3f / 16f);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(45 + sheet * 90));
			MatrixStack.Entry e = matrices.peek();
			corner(out, e, -w, bottom, 0, v1);
			corner(out, e, w, bottom, 1, v1);
			corner(out, e, w, top, 1, v0);
			corner(out, e, -w, top, 0, v0);
			matrices.pop();
		}
	}

	private static void corner(VertexConsumer out, MatrixStack.Entry e, float x, float y, float u, float v) {
		out.vertex(e, x, y, 0).color(-1).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(e, 0, -1, 0);
	}

	private static Identifier gearTexture(String name) { return Identifier.of(Cheloniculture.MOD_ID, "textures/entity/gear/" + name + ".png"); }

	private static void draw(MatrixStack matrices, VertexConsumerProvider vertices, int light, ModelPart part, Identifier texture) {
		part.render(matrices, vertices.getBuffer(RenderLayer.getEntityCutoutNoCull(Grayscale.texture(texture))), light, OverlayTexture.DEFAULT_UV);
	}
}
