package org.devines.paratech.client;

import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.devines.paratech.Paratech;
import org.devines.paratech.thaumaturgy.OrangeMote;

/** Two crossed sparks that face the viewer, bright in the dark, turning against each other and throbbing. */
public class OrangeMoteRenderer extends EntityRenderer<OrangeMote, EntityRenderState> {
	private static final RenderLayer LAYER = RenderLayer.getEyes(Paratech.id("textures/entity/orange_mote.png"));

	public OrangeMoteRenderer(EntityRendererFactory.Context context) { super(context); }

	@Override public EntityRenderState createRenderState() { return new EntityRenderState(); }

	@Override
	public void render(EntityRenderState state, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		matrices.push();
		matrices.translate(0, state.height / 2 + 0.08f * MathHelper.sin(state.age * 0.06f), 0);
		matrices.multiply(dispatcher.getRotation());
		VertexConsumer to = consumers.getBuffer(LAYER);
		spark(to, matrices, 1.5f + 0.15f * MathHelper.sin(state.age * 0.13f), state.age * 1.5f, 0, light);
		spark(to, matrices, 1 + 0.1f * MathHelper.sin(state.age * 0.21f), 45 - state.age * 2.5f, 0.02f, light);
		matrices.pop();
		super.render(state, matrices, consumers, light);
	}

	private static void spark(VertexConsumer to, MatrixStack matrices, float size, float turn, float nearer, int light) {
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(turn));
		MatrixStack.Entry at = matrices.peek();
		for (int[] c : new int[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}})
			to.vertex(at, (c[0] - 0.5f) * size, (c[1] - 0.5f) * size, nearer).color(0xFFFFFFFF).texture(c[0], 1 - c[1]).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(at, 0, 1, 0);
		matrices.pop();
	}
}
