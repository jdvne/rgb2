package org.devines.cheloniculture.client;

import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.TurtleEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.devines.cheloniculture.Cheloniculture;

/**
 * The arthropod turtle's eight legs, in place of its four flippers (which {@code TurtleEntityModelMixin} hides). Each comes out
 * of the side of the shell, up to a knee and down to the ground, and they are skinned with the hide of the flippers they
 * replace. Model space as in {@link TurtleGearFeature}: the ground is at y 24, the shell's sides at x 9.5 and -9.5.
 */
public final class SpiderLegs {
	private static final Identifier TEXTURE = Identifier.of(Cheloniculture.MOD_ID, "textures/entity/turtle/arthropod.png");
	/** From the front pair to the back one: where along the shell it starts, and how far it points forward (radians). */
	private static final float[] Z = {-4f, 1f, 6f, 10f}, SPREAD = {0.8f, 0.28f, -0.28f, -0.8f};
	private static final float HIP_X = 8f, HIP_Y = 18.7f, THIGH = 8f, SHIN = 11f;
	/** How far the thigh rises above level, and how far the shin turns down from the thigh. */
	private static final float RISE = 0.65f, KNEE = 1.65f;
	private static final ModelPart[] LEFT = new ModelPart[4], RIGHT = new ModelPart[4];

	static {
		for (int i = 0; i < 4; i++) {
			LEFT[i] = bake(1);
			RIGHT[i] = bake(-1);
		}
	}

	public static boolean has(String type) { return type.equals("arthropod"); }

	private static ModelPart bake(int side) {
		ModelData data = new ModelData();
		ModelPartData thigh = data.getRoot().addChild("thigh", ModelPartBuilder.create().uv(32, 30).cuboid(side > 0 ? 0 : -THIGH, -1f, -1f, THIGH, 2f, 2f), ModelTransform.NONE);
		thigh.addChild("shin", ModelPartBuilder.create().uv(32, 24).cuboid(side > 0 ? 0 : -SHIN, -0.9f, -0.9f, SHIN, 2f, 2f), ModelTransform.pivot(side * (THIGH - 0.5f), 0, 0));
		return TexturedModelData.of(data, 128, 64).createModel();
	}

	/** Neighbors and opposite legs step in turn, as a spider's do. */
	private static ModelPart pose(int i, boolean left, TurtleEntityRenderState state) {
		int side = left ? 1 : -1;
		// a turtle crawls so slowly that its own numbers would hardly move a leg
		float reach = Math.min(1f, state.limbAmplitudeMultiplier * 3f);
		float phase = state.limbFrequency * 2.2f + (i % 2 == 0 == left ? 0 : MathHelper.PI);
		ModelPart leg = left ? LEFT[i] : RIGHT[i], thigh = leg.getChild("thigh");
		leg.setPivot(side * HIP_X, HIP_Y, Z[i]);
		leg.yaw = side * (SPREAD[i] + MathHelper.cos(phase) * 0.35f * reach);
		thigh.roll = -side * (RISE + Math.max(0f, -MathHelper.sin(phase)) * 0.35f * reach); // lifted on the way forward
		thigh.getChild("shin").roll = side * KNEE;
		return leg;
	}

	/** Call with the root's transform (and a baby's, see {@link TurtleGearFeature#fit}) applied. */
	static void render(MatrixStack matrices, VertexConsumerProvider vertices, int light, TurtleEntityRenderState state) {
		VertexConsumer out = vertices.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
		int overlay = LivingEntityRenderer.getOverlay(state, 0); // they flash red with the rest of it
		for (int i = 0; i < 4; i++) {
			pose(i, true, state).render(matrices, out, light, overlay);
			pose(i, false, state).render(matrices, out, light, overlay);
		}
	}

	/** Moves to where a front leg's thigh would hold the ear tag, in the terms of the flipper the tag was made for. */
	static void toTag(MatrixStack matrices, TurtleEntityRenderState state, boolean left) {
		TurtleGearFeature.fit(matrices, state);
		ModelPart leg = pose(0, left, state);
		leg.rotate(matrices);
		leg.getChild("thigh").rotate(matrices);
		matrices.translate((left ? -5f : 5f) / 16f, 0, -1.2f / 16f);
	}

	private SpiderLegs() {}
}
