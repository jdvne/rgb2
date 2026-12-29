package org.devines.cheloniculture.client;

import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.TurtleEntityModel;
import net.minecraft.client.render.entity.state.TurtleEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.Cheloniculture;

/**
 * Draws the yellow ear tag on the turtle's left or right front flipper.
 *
 * <p>Geometry is in the flipper's local space (left flipper spans x 0..13, right flipper x -13..0; +y is down), so the tag
 * follows the flipper's swimming animation and shrinks with the baby model automatically.
 */
public class TurtleTagFeature extends FeatureRenderer<TurtleEntityRenderState, TurtleEntityModel> {
	private static final Identifier TEXTURE = Identifier.of(Cheloniculture.MOD_ID, "textures/entity/turtle/tag.png");
	private static final ModelPart LEFT_TAG = bake(9f);
	private static final ModelPart RIGHT_TAG = bake(-11f);

	public TurtleTagFeature(FeatureRendererContext<TurtleEntityRenderState, TurtleEntityModel> context) { super(context); }

	/** A small parchment tab clipped through the trailing edge of the flipper, near the tip, with a silver loop on top (like the name tag). */
	private static ModelPart bake(float x) {
		ModelData data = new ModelData();
		data.getRoot().addChild("tag", ModelPartBuilder.create()
			.uv(0, 0).cuboid(x, -0.6f, 1.6f, 2f, 2.2f, 3f)
			.uv(0, 8).cuboid(x + 0.5f, -1.1f, 1.1f, 1f, 0.5f, 1f), ModelTransform.NONE);
		return TexturedModelData.of(data, 16, 16).createModel().getChild("tag");
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, TurtleEntityRenderState state, float limbAngle, float limbDistance) {
		int side = ((TypeHolder) state).chelo$getTagSide();
		if (side == 0) return;
		TurtleEntityModel model = getContextModel();
		ModelPart flipper = model.getRootPart().getChild(side == 1 ? "left_front_leg" : "right_front_leg");
		matrices.push();
		model.getRootPart().rotate(matrices); // root transform (egg-carrying lift, baby scale), then the flipper's posed transform
		if (SpiderLegs.has(((TypeHolder) state).chelo$getType())) SpiderLegs.toTag(matrices, state, side == 1);
		else flipper.rotate(matrices);
		(side == 1 ? LEFT_TAG : RIGHT_TAG).render(matrices, vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE)), light, OverlayTexture.DEFAULT_UV);
		matrices.pop();
	}
}
